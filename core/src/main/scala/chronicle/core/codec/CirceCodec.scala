package chronicle.core.codec

import java.time.Instant
import java.time.temporal.ChronoUnit

import cats.implicits.*
import chronicle.core.struct.*
import io.circe.HCursor
import io.circe.derivation.*
import io.circe.parser.decode
import io.circe.{Decoder, Encoder}

import scala.util.Try

case class KinesisRecord(data: List[Option[PersonEvent | TenantEvent]])

/**
  * This file exists primarily to support our snake case mapping
  */
object CirceCodec {
  val pattern = "^(.+)_events$".r

  given Configuration = Configuration.default.withSnakeCaseMemberNames

  given Decoder[Instant] = Decoder.decodeLong.emapTry { nanos =>
    Try(Instant.EPOCH.plus(nanos, ChronoUnit.NANOS))
  }
  given Encoder[Instant] = Encoder.encodeLong.contramap[Instant] { inst =>
    ChronoUnit.NANOS.between(Instant.EPOCH, inst)
  }

  given Decoder[PersonEvent] = ConfiguredDecoder.derived
  given Decoder[TenantEvent] = ConfiguredDecoder.derived

  given Encoder[PersonEvent] = ConfiguredEncoder.derived
  given Encoder[TenantEvent] = ConfiguredEncoder.derived

  // Consider failing hard if pattern matches but version does not
  given Decoder[Option[PersonEvent | TenantEvent]] = (c: HCursor) => {
    for {
      v <- c.downField("version").as[String]
      t <- c.downField("type").as[String]
      event <- (t, v) match {
        case (pattern("person"), "1.0") =>
          c.downField("payload")
            .as[PersonEvent]
            .map(Some.apply)
        case (pattern("tenant"), "1.0") =>
          c.downField("payload")
            .as[TenantEvent]
            .map(Some.apply)
        case _ =>
          Right(None)
      }
    } yield event
  }

  given Decoder[KinesisRecord] = ConfiguredDecoder.derived

  def toEither(v: (PersonEvent | TenantEvent)): Either[PersonEvent, TenantEvent] =
    v match {
      case se: PersonEvent => Left(se)
      case de: TenantEvent => Right(de)
    }

  def decodeEventStrs(
    recordStrs: Seq[String]
  ): Either[io.circe.Error, (List[PersonEvent], List[TenantEvent], Int)] = {
    val start: Either[io.circe.Error, (List[PersonEvent], List[TenantEvent], Int)] =
      Right((List.empty[PersonEvent], List.empty[TenantEvent], 0))

    recordStrs
      .map(s =>
        decode[KinesisRecord](s).map { kinesisRecord =>
          val recordCount = kinesisRecord.data.length
          val events = kinesisRecord.data.flatten

          val (personEvents, tenantEvents) = events.map(toEither).partitionEither(identity)

          (personEvents, tenantEvents, recordCount - events.length)
        }
      )
      .foldLeft(start)(_ |+| _)
  }
}
