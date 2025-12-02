package chronicle.writer

import cats.*
import cats.data.Kleisli
import cats.effect.*
import cats.implicits.*
import cats.syntax.*
import chronicle.core.codec.CirceCodec
import chronicle.core.db.{database, DatabaseConfig, XaUtils}
import chronicle.core.service.Admin
import chronicle.core.struct.*
import chronicle.writer.prometheus.*
import chronicle.writer.db.dao
import chronicle.writer.db.service
import com.comcast.ip4s.*
import com.typesafe.config.{Config, ConfigFactory}
import doobie.hikari.HikariTransactor
import doobie.implicits.*
import doobie.{ConnectionIO, Transactor}
import fs2.{Chunk, Stream}
import fs2.aws.kinesis.{CommittableRecord, Kinesis, KinesisConsumerSettings}
import io.chrisdavenport.epimetheus.CollectorRegistry
import io.circe.parser.decode
import io.chrisdavenport.epimetheus.*
import io.chrisdavenport.epimetheus.implicits.*
import io.laserdisc.pure.cloudwatch.tagless.Interpreter as CloudwatchInterpreter
import io.laserdisc.pure.dynamodb.tagless.Interpreter as DynamoDbInterpreter
import io.laserdisc.pure.kinesis.tagless.Interpreter as KinesisInterpreter
import io.laserdisc.pure.kinesis.tagless.KinesisAsyncClientOp
import org.http4s.*
import org.http4s.dsl.io.*
import org.http4s.ember.server.*
import org.http4s.implicits.*
import org.http4s.server.Router
import org.typelevel.log4cats.Logger
import org.typelevel.log4cats.slf4j.Slf4jLogger
import software.amazon.awssdk.services.cloudwatch.CloudWatchAsyncClientBuilder
import software.amazon.awssdk.services.dynamodb.DynamoDbAsyncClientBuilder
import software.amazon.awssdk.services.kinesis.KinesisAsyncClientBuilder
import software.amazon.awssdk.services.kinesis.model.{CreateStreamRequest, DeleteStreamRequest}
import trace4cats.fs2.TracedStream
import trace4cats.fs2.syntax.all.*
import trace4cats.log.LogSpanCompleter
import trace4cats.model.SpanKind
import trace4cats.{EntryPoint, RateSpanSampler, Span, Trace, TraceProcess}

import java.nio.charset.StandardCharsets

import scala.concurrent.duration.*

object Main extends IOApp {
  given logger: Logger[IO] = Slf4jLogger.getLogger[IO]
  given tracedLogger: Logger[Kleisli[IO, Span[IO], *]] = liftLogger(logger)

  def liftLogger[F[_]: Sync](logger: Logger[F]): Logger[Kleisli[F, Span[F], *]] =
    logger.mapK[Kleisli[F, Span[F], *]](Kleisli.liftK)

  def configResource[F[_]: Sync]: Resource[F, Config] =
    Resource.make(Sync[F].blocking(ConfigFactory.load))(_ => Sync[F].unit)

  def adminIO(registry: CollectorRegistry[IO]): IO[Unit] = {
    val routes = Admin[IO](registry).routes

    EmberServerBuilder
      .default[IO]
      .withHost(ipv4"0.0.0.0")
      .withPort(port"8080")
      .withShutdownTimeout(1.minute)
      .withHttpApp(Router("/" -> routes).orNotFound)
      .build
      .use(_ => IO.never)
  }

  def kinesisIO[F[_]: Async: Temporal: NonEmptyParallel: Logger](
    appConfig: AppConfig,
    appName: Name,
    xa: Transactor[F],
    registry: CollectorRegistry[F]
  ): F[Unit] =
    RateSpanSampler.create[F](bucketSize = 10, tokenInterval = 1.seconds).use { sampler =>
      val process = TraceProcess(appConfig.appIdentifier)
      val entryPoint = EntryPoint[F](sampler, LogSpanCompleter[F](process))

      kAlgebraResource[F](
        appConfig.kinesisSdkBuilder,
        appConfig.dynamoSdkBuilder,
        appConfig.cloudwatchSdkBuilder
      ).use(kinesis =>
        program[F](appName, kinesis, appConfig.consumerConfig, entryPoint, xa, registry)
      )
    }

  override def run(args: List[String]): IO[ExitCode] =
    configResource[IO].use { config =>
      val databaseConfig = config.database
      val appConfig = config.app
      val appName = Name.impl(s"${appConfig.appName}_writer").toTry.get

      CollectorRegistry.build[IO].flatMap { registry =>
        XaUtils.makePoolResource[IO]("chronicle-writer", databaseConfig).use { xa =>
          val aio = adminIO(registry)
          val kio = kinesisIO[IO](appConfig, appName, xa, registry)

          // Race will never end. If it does somehow, cancel the other IO.
          IO.race(aio.attempt, kio.attempt).flatMap { result =>
            result.flatten match {
              case Right(()) => IO.pure(ExitCode.Success)
              case Left(err) => IO.println(err).flatMap(_ => IO.pure(ExitCode.Error))
            }
          }
        }
      }
    }

  private def kAlgebraResource[F[_]: Async: Concurrent](
    kac: KinesisAsyncClientBuilder,
    dac: DynamoDbAsyncClientBuilder,
    cac: CloudWatchAsyncClientBuilder
  ) =
    for {
      k <- KinesisInterpreter[F].KinesisAsyncClientResource(kac)
      d <- DynamoDbInterpreter[F].DynamoDbAsyncClientResource(dac)
      c <- CloudwatchInterpreter[F].CloudWatchAsyncClientResource(cac)
    } yield Kinesis.create[F](k, d, c)

  def process[F[_]: Async: Trace: Clock: Logger](
    chunk: Chunk[CommittableRecord],
    personEventWriter: dao.PersonEvent[F],
    tenantEventWriter: dao.TenantEvent[F],
    metrics: MetricsCollection[F]
  ): F[Unit] =
    Trace[F].span("process", SpanKind.Internal) {
      val recordStrs =
        chunk.map(record => StandardCharsets.UTF_8.decode(record.record.data).toString).toList
      Trace[F]
        .put("record", recordStrs.mkString("\n"))
        .flatMap { _ =>
          metrics.decodes
            .timedSeconds(Sync[F].delay(CirceCodec.decodeEventStrs(recordStrs)))
            .flatMap {
              (decoded: Either[
                io.circe.Error,
                (List[PersonEvent], List[TenantEvent], Int)
              ]) =>
                decoded match {
                  case Right((personEvents, tenantEvents, ignoredCount)) =>
                    personEventWriter.insertBatch(personEvents) *>
                      tenantEventWriter.insertBatch(tenantEvents) *>
                      chunk.traverse_ { record =>
                        record.checkpoint[F].flatMap { _ =>
                          metrics.lag
                            .label(record.shardId)
                            .set(record.millisBehindLatest.toDouble)
                        }
                      } *>
                      metrics.events.label("ignored").incBy(ignoredCount.toDouble)
                  case Left(err) =>
                    Logger[F]
                      .warn(s"Decoding error: $err\n\n${recordStrs.mkString("\n")}")
                      .flatMap(_ => metrics.errors.label("decoding error").inc)
                }
            }
        }
    }

  def program[F[_]: Async: Concurrent: Temporal: NonEmptyParallel: MonadCancelThrow: Logger](
    appName: Name,
    kinesis: Kinesis[F],
    consumerSettings: KinesisConsumerSettings,
    entryPoint: EntryPoint[F],
    xa: Transactor[F],
    registry: CollectorRegistry[F]
  ): F[Unit] = {
    val tt = XaUtils.liftTraced(xa)

    MetricsCollection.build(registry, appName).flatMap { metrics =>
      val tracedMetrics = metrics.mapK[Kleisli[F, Span[F], *]](Kleisli.liftK)

      val sourceAction: dao.SourceAction[Kleisli[F, Span[F], *]] =
        new service.SourceAction[Kleisli[F, Span[F], *]](tt)
          .observed(tracedMetrics.events)
      val recentActivity: dao.RecentActivity[Kleisli[F, Span[F], *]] =
        new service.RecentActivity[Kleisli[F, Span[F], *]](tt)
          .observed(tracedMetrics.events)

      val personEventWriter =
        new service.PersonEvent[Kleisli[F, Span[F], *]](sourceAction, recentActivity, tt)
          .observed(tracedMetrics.events)
      val tenantEventWriter =
        new service.TenantEvent[Kleisli[F, Span[F], *]](tt)
          .observed(tracedMetrics.events)

      kinesis
        .readChunkedFromKinesisStream(consumerSettings)
        .inject(entryPoint, "program")
        .liftTrace[Kleisli[F, Span[F], *]]
        .evalMapChunk(chunk =>
          process[Kleisli[F, Span[F], *]](
            chunk,
            personEventWriter,
            tenantEventWriter,
            tracedMetrics
          )
        )
        .endTrace[F]
        .compile
        .drain
    }
  }
}
