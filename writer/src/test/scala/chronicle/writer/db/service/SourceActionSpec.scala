package chronicle.writer.db.service

import java.time.Instant

import cats.*
import cats.syntax.all.*
import cats.effect.*
import chronicle.core.db.{database, XaUtils}
import chronicle.core.struct
import com.typesafe.config.ConfigFactory
import doobie.*
import doobie.implicits.*
import doobie.postgres.implicits.*
import io.circe.Json
import org.scalatest.funspec.AnyFunSpec

// I assumed the cats effect 3 typeclass `Clock` would allow us to inject a
// "fixed" clock into specs, but this doesn't appear to be the case. 😭
//
// * https://typelevel.org/cats-effect/docs/typeclasses/clock
// * https://typelevel.org/cats-effect/docs/core/test-runtime
// * https://github.com/typelevel/cats-effect/issues/2220

class SourceActionSpec extends AnyFunSpec {
  import cats.effect.unsafe.implicits.global

  val config = ConfigFactory.load
  val xa = XaUtils.make[IO]("test", config.database)
  val sourceAction = new SourceAction(xa)

  def countSql(tenantId: Long): ConnectionIO[Int] =
    sql"""
      select count(*)
      from source_actions
      where tenant_id = $tenantId
    """.query[Int].unique

  def delSql(tenantId: Long): ConnectionIO[Int] =
    sql"""
      delete from source_actions
      where tenant_id = $tenantId
    """.update.run

  describe("insert") {
    it("should insert one source action") {
      val se = struct.PersonEvent(
        personId = 1,
        tenantId = 1,
        action = "Source action",
        normalizedAction = "source action",
        occurredAt = Instant.now,
        source = Some("source"),
        properties = Json.Null
      )

      val program = for {
        count0 <- countSql(se.tenantId).transact(xa)
        i0 <- sourceAction.insert(se)
        count1 <- countSql(se.tenantId).transact(xa)
        i1 <- sourceAction.insert(se)
        count2 <- countSql(se.tenantId).transact(xa)
        i2 <- delSql(se.tenantId).transact(xa)
        count3 <- countSql(se.tenantId).transact(xa)
      } yield (count0, i0, count1, i1, count2, i2, count3)

      assert(program.unsafeRunSync() === (0, 1, 1, 0, 1, 1, 0))
    }
  }

  describe("insertBatch") {
    it("should insert one source action") {
      val se = struct.PersonEvent(
        personId = 1,
        tenantId = 1,
        action = "Source action",
        normalizedAction = "source action",
        occurredAt = Instant.now,
        source = Some("source"),
        properties = Json.Null
      )

      val program = for {
        count0 <- countSql(se.tenantId).transact(xa)
        i0 <- sourceAction.insertBatch(Seq(se, se))
        count1 <- countSql(se.tenantId).transact(xa)
        i1 <- delSql(se.tenantId).transact(xa)
        count2 <- countSql(se.tenantId).transact(xa)
      } yield (count0, i0, count1, i1, count2)

      assert(program.unsafeRunSync() === (0, 1, 1, 1, 0))
    }
  }
}
