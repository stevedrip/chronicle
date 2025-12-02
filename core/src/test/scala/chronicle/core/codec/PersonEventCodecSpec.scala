package chronicle.core.codec

import java.time.Instant
import java.time.temporal.ChronoUnit

import cats.Eq
import chronicle.core.struct.PersonEvent
import io.circe.Json
import io.circe.testing.{ArbitraryInstances, CodecTests}
import org.scalacheck.Arbitrary
import org.scalatest.funsuite.AnyFunSuite
import org.scalatestplus.scalacheck.Checkers
import org.typelevel.discipline.scalatest.{Discipline, FunSuiteDiscipline}

trait PersonEventTestInstances extends ArbitraryInstances {
  given Eq[PersonEvent] = Eq.fromUniversalEquals
  given Arbitrary[PersonEvent] = Arbitrary(
    for {
      personId <- Arbitrary.arbitrary[Long]
      tenantId <- Arbitrary.arbitrary[Int]
      action <- Arbitrary.arbitrary[String]
      normalizedAction <- Arbitrary.arbitrary[String]
      occurredAt <- Arbitrary
        .arbitrary[Long]
        .suchThat(n => n >= 0L)
        .map(nanos => Instant.EPOCH.plus(nanos, ChronoUnit.NANOS))
      source <- Arbitrary.arbitrary[String]
    } yield PersonEvent(
      personId,
      tenantId,
      action,
      normalizedAction,
      occurredAt,
      Some(source),
      Json.Null // TODO
    )
  )
}

class PersonEventCodecSpec
    extends AnyFunSuite
    with FunSuiteDiscipline
    with Checkers
    with PersonEventTestInstances {
  import CirceCodec.given
  checkAll("Codec[PersonEvent]", CodecTests[PersonEvent].codec)
}
