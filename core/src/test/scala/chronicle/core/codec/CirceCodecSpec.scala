package chronicle.core.codec

import java.time.Instant
import java.time.temporal.ChronoUnit

import chronicle.core.struct.*
import io.circe.parser.*
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

class CirceCodecSpec extends AnyFunSpec with Matchers {
  import CirceCodec.given

  it("should decode person event") {
    val json = """
      {
        "person_id": 12345678,
        "tenant_id": 1234,
        "action": "Open",
        "normalized_action": "open",
        "occurred_at": 1619038951000000000,
        "properties": {
          "foo": "bar"
        },
        "source": "drip"
      }
    """

    val expected = PersonEvent(
      12345678L,
      1234,
      "Open",
      "open",
      Instant.EPOCH.plus(1619038951000000000L, ChronoUnit.NANOS),
      Some("drip"),
      parse(
        """
          {
            "foo": "bar"
          }
        """
      ).toTry.get
    )

    decode[PersonEvent](json) shouldBe Right(expected)
  }

  it("should decode tenant event") {
    val json = """
      {
        "person_id": 12345678,
        "tenant_id": 1234,
        "action": "open",
        "occurred_at": 1619038951000000000,
        "category": "broadcast"
      }
    """

    val expected = TenantEvent(
      1234,
      "open",
      Instant.EPOCH.plus(1619038951000000000L, ChronoUnit.NANOS),
      category = Some("broadcast"),
    )

    decode[TenantEvent](json) shouldBe Right(expected)
  }

  it("should decode a versioned payload") {
    // Consider deriving normalized_action if it does not exist, or even omit
    val json = """
      {
        "version": "1.0",
        "type": "person_events",
        "payload": {
          "person_id": 12345678,
          "tenant_id": 1234,
          "action": "Open",
          "properties": {
            "foo": "bar"
          },
          "normalized_action": "open",
          "occurred_at": 1619038951000000000,
          "source": ""
        }
      }
    """

    val expected = PersonEvent(
      12345678L,
      1234,
      "Open",
      "open",
      Instant.EPOCH.plus(1619038951000000000L, ChronoUnit.NANOS),
      Some(""),
      parse(
        """
          {
            "foo": "bar"
          }
        """
      ).toTry.get
    )

    decode[Option[PersonEvent | TenantEvent]](json) shouldBe Right(Some(expected))
  }

  it("should decode a kinesis data payload") {
    val json = """
      {
        "data": [
          {
            "version": "0.0",
            "type": "person_events"
          },
          {
            "version": "1.0",
            "type": "ignored"
          },
          {
            "version": "1.0",
            "type": "person_events",
            "payload": {
              "person_id": 12345678,
              "tenant_id": 1234,
              "action": "Open",
              "properties": {
                "foo": "bar"
              },
              "normalized_action": "open",
              "occurred_at": 1619038951000000000,
              "source": ""
            }
          }
        ]
      }
    """

    val expected = PersonEvent(
      12345678L,
      1234,
      "Open",
      "open",
      Instant.EPOCH.plus(1619038951000000000L, ChronoUnit.NANOS),
      Some(""),
      parse(
        """
          {
            "foo": "bar"
          }
        """
      ).toTry.get
    )

    val Right(actual) = decode[KinesisRecord](json): @unchecked
    actual.data.flatten shouldBe List(expected)
  }

  describe("decodeEventStrs") {
    val se =
      """{ "version": "1.0", "type": "person_events", "payload": { "person_id": 12345678, "tenant_id": 1234, "action": "Open", "properties": { "foo": "bar" }, "normalized_action": "open", "occurred_at": 1619038951000000000, "source": "" } }"""
    val de =
      """{ "version": "1.0", "type": "tenant_events", "payload": { "person_id": 12345678, "tenant_id": 1234, "action": "open", "occurred_at": 1619038951000000000, "category": "broadcast" } }"""
    val er =
      """{ "version": "1.0", "type": "person_events", "payload": { "person_id": 12345678, "tenant_id": 1234 } }"""
    val ig =
      """{ "version": "1.0", "type": "ignored", "payload": { "ignored": "data" } }"""

    def make(events: String*): String = s"""{"data":[${events.mkString(",")}]}"""

    it("should decode kinesis payloads") {
      val recordStrs = Seq(
        make(de, se, se, se, ig),
        make(se, de, se, ig, se),
        make(se, se, de, se, se),
        make(se, ig, se, de, se),
        make(ig, se, se, se, de)
      )

      CirceCodec.decodeEventStrs(recordStrs) match {
        case Right((ses, des, ignoredCount)) =>
          ses.length shouldBe 16
          des.length shouldBe 5
          ignoredCount shouldBe 4
        case Left(errs) =>
          println(errs)
          assert(false)
      }
    }

    it("should detect errors") {
      val recordStrs = Seq(
        make(de, se, se),
        make(se, er, se),
        make(se, se, de)
      )

      CirceCodec.decodeEventStrs(recordStrs) match {
        case Right((ses, des, ignoredCount)) =>
          assert(false)
        case Left(errs) =>
          errs.toString shouldBe "DecodingFailure at .data[1].action: Missing required field"
      }
    }
  }
}
