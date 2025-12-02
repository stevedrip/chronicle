package chronicle.core.codec

import java.time.Instant
import java.time.temporal.ChronoUnit

import cats.Eq
import chronicle.core.struct.TenantEvent
import io.circe.Json
import io.circe.testing.{ArbitraryInstances, CodecTests}
import org.scalacheck.Arbitrary
import org.scalatest.funsuite.AnyFunSuite
import org.scalatestplus.scalacheck.Checkers
import org.typelevel.discipline.scalatest.{Discipline, FunSuiteDiscipline}

trait TenantEventTestInstances extends ArbitraryInstances {
  given Eq[TenantEvent] = Eq.fromUniversalEquals
  given Arbitrary[TenantEvent] = Arbitrary(
    for {
      tenantId <- Arbitrary.arbitrary[Int]
      action <- Arbitrary.arbitrary[String]
      occurredAt <- Arbitrary
        .arbitrary[Long]
        .suchThat(n => n >= 0L)
        .map(nanos => Instant.EPOCH.plus(nanos, ChronoUnit.NANOS))
      category <- Arbitrary.arbitrary[String]
    } yield TenantEvent(
      tenantId,
      action,
      occurredAt,
      Some(category)
    )
  )
}

class TenantEventCodecSpec
    extends AnyFunSuite
    with FunSuiteDiscipline
    with Checkers
    with TenantEventTestInstances {
  import CirceCodec.given
  checkAll("Codec[TenantEvent]", CodecTests[TenantEvent].codec)
}
