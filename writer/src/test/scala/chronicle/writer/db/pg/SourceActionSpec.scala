package chronicle.writer.db.pg

import java.time.Instant

import cats.*
import cats.syntax.all.*
import cats.effect.*
import chronicle.core.db.{database, XaUtils}
import chronicle.core.struct.*
import com.typesafe.config.ConfigFactory
import doobie.*
import doobie.implicits.*
import doobie.postgres.implicits.*
import io.circe.Json
import org.scalatest.funspec.AnyFunSpec

class SourceActionSpec extends AnyFunSpec {
  import cats.effect.unsafe.implicits.global

  val config = ConfigFactory.load

  // Always roll back to make testing repeatable
  val xa = Transactor.after.set(
    XaUtils.make[IO]("test", config.database),
    HC.rollback
  )

  describe("source actions") {
    def countSql(tenantId: Long): ConnectionIO[Int] =
      sql"""
        select count(*)
        from source_actions
        where tenant_id = $tenantId
      """.query[Int].unique

    describe("insertSourceAction") {
      it("should insert one source action") {
        val se = PersonEvent(
          personId = 1,
          tenantId = 1,
          action = "Source action",
          normalizedAction = "source action",
          occurredAt = Instant.now,
          source = Some("source"),
          properties = Json.Null
        )

        val program = for {
          before <- countSql(se.tenantId)
          i <- SourceAction.insert(se)
          after <- countSql(se.tenantId)
        } yield (before, i, after)

        assert(program.transact(xa).unsafeRunSync() === (0, 1, 1))
      }

      it("should insert multiple source actions") {
        val a = PersonEvent(
          personId = 1,
          tenantId = 1,
          action = "A",
          normalizedAction = "a",
          occurredAt = Instant.now,
          source = Some("source"),
          properties = Json.Null
        )

        val b = PersonEvent(
          personId = 1,
          tenantId = 1,
          action = "B",
          normalizedAction = "b",
          occurredAt = Instant.now,
          source = Some("source"),
          properties = Json.Null
        )

        val program = for {
          before <- countSql(a.tenantId)
          i <- SourceAction.insertBatch(Seq(a, b, a))
          after <- countSql(a.tenantId)
        } yield (before, i, after)

        assert(program.transact(xa).unsafeRunSync() === (0, 2, 2))
      }
    }
  }
}
