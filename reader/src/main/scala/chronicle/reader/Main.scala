package chronicle.reader

import cats.data.Kleisli
import cats.effect.*
import cats.syntax.all.*
import chronicle.core.db.XaUtils
import chronicle.core.service.Admin
import chronicle.reader.service.HttpService
import chronicle.core.db.database
import chronicle.reader.db.PGReaderImp
import com.comcast.ip4s.*
import com.typesafe.config.ConfigFactory
import doobie.Transactor
import io.chrisdavenport.epimetheus.*
import io.chrisdavenport.epimetheus.http4s.EpimetheusOps
import org.http4s.HttpRoutes
import org.http4s.ember.server.*
import org.http4s.implicits.*
import org.http4s.server.Router
import org.http4s.server.middleware.{GZip, Metrics}
import org.typelevel.log4cats.Logger
import org.typelevel.log4cats.slf4j.Slf4jLogger
import trace4cats.http4s.common.Http4sRequestFilter
import trace4cats.http4s.server.syntax.*
import trace4cats.log.LogSpanCompleter
import trace4cats.{EntryPoint, RateSpanSampler, Span, TraceProcess}

import scala.concurrent.duration.*

object Main extends IOApp {
  given Logger[IO] = Slf4jLogger.getLogger[IO]

  val config = ConfigFactory.load()

  def serviceRoutes(
    appName: Name,
    registry: CollectorRegistry[IO],
    entryPoint: EntryPoint[IO],
    xa: Transactor[IO]
  ): IO[HttpRoutes[IO]] = {
    val adminRoutes: HttpRoutes[IO] = Admin[IO](registry).routes

    val repository = new PGReaderImp[IO](xa)

    val mkAppRoutes: IO[HttpRoutes[IO]] = for {
      ops <- EpimetheusOps.register(registry, appName)
    } yield new HttpService[Kleisli[IO, Span[IO], *]](repository).namedRoutes.map {
      case (routeName, route) =>
        // Consider wrapping a span here to monitor execution time
        Metrics[IO](ops, emptyResponseHandler = None, classifierF = _ => Some(routeName))(
          route
        )
    }.reduceK

    mkAppRoutes.map(appRoutes => adminRoutes <+> appRoutes)
  }

  def run(args: List[String]): IO[ExitCode] = {
    val appConfig = config.app

    val appName = Name.impl(appConfig.appName).toTry.get

    CollectorRegistry.build[IO].flatMap { registry =>
      RateSpanSampler.create[IO](bucketSize = 10, tokenInterval = 1.seconds).use { sampler =>
        val process = TraceProcess(appConfig.appName)
        val entryPoint = EntryPoint[IO](sampler, LogSpanCompleter[IO](process))
        val databaseConfig = config.database
        XaUtils.makePoolResource[IO]("chronicle-reader", databaseConfig).use { xa =>
          serviceRoutes(appName, registry, entryPoint, xa).flatMap { routes =>
            EmberServerBuilder
              .default[IO]
              .withHost(ipv4"0.0.0.0")
              .withPort(port"8080")
              .withShutdownTimeout(1.minute)
              .withHttpApp(GZip(routes).orNotFound)
              .build
              .use(_ => IO.never) // Tomorrow never dies - https://http4s.org/v0.23/service/
              .as(ExitCode.Success)
          }
        }
      }
    }
  }
}
