package chronicle.reader.db

import cats.effect.{Clock, IO, MonadCancelThrow}
import chronicle.reader.db.service
import fs2.Stream
import io.circe.Decoder
import io.circe.generic.auto.*
import io.circe.syntax.*
import io.circe.{Decoder, Encoder, HCursor, Json}
import doobie.Transactor
import doobie.*
import doobie.implicits.*
import doobie.postgres.*
import doobie.postgres.implicits.*
import chronicle.core.struct.{PersonEvent, PersonEventReader, PersonRecentActivity}
import java.time.Instant

trait PGReader[F[_]] {
  def getPersonEvents(tenantId: Int, personId: Long): Stream[IO, PersonEventReader]
  def getPersonRecentActivity(
    tenantId: Int,
    limit: Int,
    occurredAtLowerBound: Instant,
    occurredAtUpperBound: Instant
  ): Stream[IO, PersonRecentActivity]
  def getSourceActions(tenantId: Int): Stream[IO, String]
}
class PGReaderImp[F[_]: MonadCancelThrow: Clock](xa: Transactor[IO]) extends PGReader[F] {

  implicit val encodePersonEventReader: Encoder[PersonEventReader] =
    new Encoder[PersonEventReader] {
      final def apply(a: PersonEventReader): Json = Json.obj(
        ("action", Json.fromString(a.action)),
        ("tenant_id", Json.fromInt(a.tenantId)),
        ("person_id", Json.fromInt(a.personId))
      )
    }
  implicit val decodePersonEventReader: Decoder[PersonEventReader] =
    new Decoder[PersonEventReader] {
      final def apply(c: HCursor): Decoder.Result[PersonEventReader] =
        for {
          action <- c.downField("action").as[String]
          tenantId <- c.downField("tenant_id").as[Int]
          personId <- c.downField("person_id").as[Int]
        } yield {
          new PersonEventReader(action, tenantId, personId.toInt)
        }
    }

  def getPersonEvents(tenantId: Int, personId: Long): Stream[IO, PersonEventReader] = {
    val query =
      sql"SELECT action, tenant_id, person_id FROM recent_activities WHERE tenant_id = $tenantId AND person_id = ${personId.toInt}"
        .query[PersonEventReader]
    val stream: Stream[IO, PersonEventReader] =
      query.stream.transact(xa)

    stream
      .map(_.asJson.as[PersonEventReader])
      .map(a =>
        a match {
          case Left(_) => new PersonEventReader("nop", 0, 0)
          case Right(a) => a
        }
      )
  }

  override def getPersonRecentActivity(
    tenantId: Int,
    limit: Int,
    occurredAtLowerBound: Instant,
    occurredAtUpperBound: Instant
  ): Stream[IO, PersonRecentActivity] = {
    val query = sql"""select
    person_id,
    count(*),
    max(occurred_at)
    from recent_activities
      where tenant_id = $tenantId
    and occurred_at >= $occurredAtLowerBound
      and occurred_at < $occurredAtUpperBound
      group by person_id
    order by count(*) desc
      limit $limit""".query[PersonRecentActivity]

    val stream: Stream[IO, PersonRecentActivity] = query.stream.transact(xa)

    stream
      .map(_.asJson.as[PersonRecentActivity])
      .map(a =>
        a match {
          case Left(_) => PersonRecentActivity(0, 0, Instant.now())
          case Right(a) => a
        }
      )
  }

  val sourceAction = new service.SourceAction(xa)

  override def getSourceActions(tenantId: Int): Stream[IO, String] =
    sourceAction.getActions(tenantId)
}
