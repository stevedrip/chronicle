package chronicle.reader.service

import cats.data.NonEmptyList
import cats.effect.{IO, Sync}
import cats.syntax.all.*
import chronicle.core.struct.PersonEvent
import chronicle.reader.codec.Http4sCodec.given
import chronicle.reader.db.PGReaderImp
import io.circe.generic.auto._
import io.circe.syntax._
import io.circe.{Decoder, Encoder}
import org.http4s.{EntityEncoder, HttpRoutes}
import org.http4s.dsl.Http4sDsl
import org.http4s.headers.{`Content-Type`, Location}
import org.http4s.{HttpRoutes, MediaType, Uri}
import org.typelevel.log4cats.Logger
import trace4cats.Trace
import java.time.Instant

class HttpService[F[_]: Sync: Trace](repository: PGReaderImp[IO]) {
  object dsl extends Http4sDsl[IO]
  import dsl.*

  object ActionQueryParamMatcher extends OptionalQueryParamDecoderMatcher[String]("action")

  object AscendingQueryParamMatcher extends OptionalQueryParamDecoderMatcher[String]("ascending")

  object PageSizeQueryParamMatcher extends OptionalQueryParamDecoderMatcher[Int]("pageSize")

  // start and end are millisecond timestamps
  object StartQueryParamMatcher extends OptionalQueryParamDecoderMatcher[Long]("start")

  object EndQueryParamMatcher extends OptionalQueryParamDecoderMatcher[Long]("end")

  object UpperOccurredAtQueryParamMatcher
      extends OptionalQueryParamDecoderMatcher[Long]("upperBound")
  object LowerOccurredAtQueryParamMatcher
      extends OptionalQueryParamDecoderMatcher[Long]("lowerBound")

  object LimitQueryParamMatcher extends OptionalQueryParamDecoderMatcher[Int]("limit")

  val namedRoutes: NonEmptyList[(String, HttpRoutes[IO])] = NonEmptyList.of(
    "person_events" -> HttpRoutes.of[IO] {
      case GET -> Root / "tenant" / IntVar(tenant_id) / "person" / LongVar(
            person_id
          ) / "personEvents"
          :? ActionQueryParamMatcher(action)
          +& AscendingQueryParamMatcher(ascending)
          +& PageSizeQueryParamMatcher(pageSize)
          +& StartQueryParamMatcher(start)
          +& EndQueryParamMatcher(end) =>
        val inventory = repository.getPersonEvents(tenant_id, person_id)
        val json = inventory.map(_.asJson.noSpaces)
        Ok(json, `Content-Type`(MediaType.application.json))
    },
    "recent_activity" -> HttpRoutes.of[IO] {
      case GET -> Root / "tenant" / IntVar(
            tenant_id
          ) / "recentActivity"
          :? LimitQueryParamMatcher(limit)
          +& LowerOccurredAtQueryParamMatcher(start)
          +& UpperOccurredAtQueryParamMatcher(end) =>
        val activities = repository
          .getPersonRecentActivity(
            tenant_id,
            limit.getOrElse(1),
            Instant.ofEpochMilli(start.getOrElse(0)),
            Instant.ofEpochMilli(end.getOrElse(0))
          )
          .map(_.asJson.noSpaces)
        Ok(activities, `Content-Type`(MediaType.application.json))
    },
    "source_actions" -> HttpRoutes.of[IO] {
      case GET -> Root / "tenant" / IntVar(tenant_id) / "source_actions" =>
        val inventory = repository.getSourceActions(tenant_id)
        val json = inventory.map(_.asJson.noSpaces)
        Ok(json, `Content-Type`(MediaType.application.json))
    }
  )
}
