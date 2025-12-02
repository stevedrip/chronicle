package chronicle.writer.db.service

import java.time.Instant
import java.time.temporal.ChronoUnit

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

class RecentActivitySpec extends AnyFunSpec {
  import cats.effect.unsafe.implicits.global

  val config = ConfigFactory.load
  val xa = XaUtils.make[IO]("test", config.database)
  val recentActivity = new RecentActivity(xa)

  def countSql(se: struct.PersonEvent): ConnectionIO[Int] =
    sql"""
      select count(*)
      from recent_activities
      where person_id = ${se.personId}
      and tenant_id = ${se.tenantId}
      and action = ${se.normalizedAction}
      and occurred_at = ${se.occurredAt}
    """.query[Int].unique

  def delSql(se: struct.PersonEvent): ConnectionIO[Int] =
    sql"""
      delete from recent_activities
      where person_id = ${se.personId}
      and tenant_id = ${se.tenantId}
      and action = ${se.normalizedAction}
      and occurred_at = ${se.occurredAt}
    """.update.run

  describe("insert") {
    it("should insert a record") {
      val se = struct.PersonEvent(
        personId = 1,
        tenantId = 1,
        action = "Visited a page",
        normalizedAction = "visited a page",
        occurredAt = Instant.now,
        source = Some("source"),
        properties = Json.Null
      )

      val program = for {
        countBefore <- countSql(se).transact(xa)
        i <- recentActivity.insert(se)
        countAfter <- countSql(se).transact(xa)
        _ <- delSql(se).transact(xa)
      } yield (countBefore, i, countAfter)

      assert(program.unsafeRunSync() === (0, 1, 1))
    }

    it("should not insert an invalid record") {
      val se = struct.PersonEvent(
        personId = 1,
        tenantId = 1,
        action = "Applied a tag",
        normalizedAction = "applied a tag",
        occurredAt = Instant.now,
        source = None,
        properties = Json.Null
      )

      val program = for {
        countBefore <- countSql(se).transact(xa)
        i <- recentActivity.insert(se)
        countAfter <- countSql(se).transact(xa)
        _ <- delSql(se).transact(xa)
      } yield (countBefore, i, countAfter)

      assert(program.unsafeRunSync() === (0, 0, 0))
    }

    it("should not insert an old record") {
      val se = struct.PersonEvent(
        personId = 1,
        tenantId = 1,
        action = "Applied a tag",
        normalizedAction = "applied a tag",
        occurredAt = Instant.now.minus(100, ChronoUnit.DAYS),
        source = Some("source"),
        properties = Json.Null
      )

      val program = for {
        countBefore <- countSql(se).transact(xa)
        i <- recentActivity.insert(se)
        countAfter <- countSql(se).transact(xa)
        _ <- delSql(se).transact(xa)
      } yield (countBefore, i, countAfter)

      assert(program.unsafeRunSync() === (0, 0, 0))
    }

    it("should not insert a record twice") {
      val se = struct.PersonEvent(
        personId = 1,
        tenantId = 1,
        action = "Visited a page",
        normalizedAction = "visited a page",
        occurredAt = Instant.now,
        source = Some("source"),
        properties = Json.Null
      )

      val program = for {
        count0 <- countSql(se).transact(xa)
        i0 <- recentActivity.insert(se)
        count1 <- countSql(se).transact(xa)
        i1 <- recentActivity.insert(se)
        count2 <- countSql(se).transact(xa)
        i2 <- delSql(se).transact(xa)
        count3 <- countSql(se).transact(xa)
      } yield (count0, i0, count1, i1, count2, i2, count3)

      assert(program.unsafeRunSync() === (0, 1, 1, 0, 1, 1, 0))
    }
  }

  describe("insertBatch") {
    it("should insert a record") {
      val se = struct.PersonEvent(
        personId = 1,
        tenantId = 1,
        action = "Visited a page",
        normalizedAction = "visited a page",
        occurredAt = Instant.now,
        source = Some("source"),
        properties = Json.Null
      )

      val program = for {
        countBefore <- countSql(se).transact(xa)
        i <- recentActivity.insertBatch(Seq(se))
        countAfter <- countSql(se).transact(xa)
        _ <- delSql(se).transact(xa)
      } yield (countBefore, i, countAfter)

      assert(program.unsafeRunSync() === (0, 1, 1))
    }

    it("should not insert an invalid record") {
      val se = struct.PersonEvent(
        personId = 1,
        tenantId = 1,
        action = "Applied a tag",
        normalizedAction = "applied a tag",
        occurredAt = Instant.now,
        source = None,
        properties = Json.Null
      )

      val program = for {
        countBefore <- countSql(se).transact(xa)
        i <- recentActivity.insertBatch(Seq(se))
        countAfter <- countSql(se).transact(xa)
        _ <- delSql(se).transact(xa)
      } yield (countBefore, i, countAfter)

      assert(program.unsafeRunSync() === (0, 0, 0))
    }

    it("should not insert an old record") {
      val se = struct.PersonEvent(
        personId = 1,
        tenantId = 1,
        action = "Applied a tag",
        normalizedAction = "applied a tag",
        occurredAt = Instant.now.minus(100, ChronoUnit.DAYS),
        source = Some("source"),
        properties = Json.Null
      )

      val program = for {
        countBefore <- countSql(se).transact(xa)
        i <- recentActivity.insertBatch(Seq(se))
        countAfter <- countSql(se).transact(xa)
        _ <- delSql(se).transact(xa)
      } yield (countBefore, i, countAfter)

      assert(program.unsafeRunSync() === (0, 0, 0))
    }

    it("should not insert a record twice") {
      val se = struct.PersonEvent(
        personId = 1,
        tenantId = 1,
        action = "Visited a page",
        normalizedAction = "visited a page",
        occurredAt = Instant.now,
        source = Some("source"),
        properties = Json.Null
      )

      val program = for {
        count0 <- countSql(se).transact(xa)
        i0 <- recentActivity.insertBatch(Seq(se, se))
        count1 <- countSql(se).transact(xa)
        i1 <- delSql(se).transact(xa)
        count2 <- countSql(se).transact(xa)
      } yield (count0, i0, count1, i1, count2)

      assert(program.unsafeRunSync() === (0, 1, 1, 1, 0))
    }
  }

  describe("delete") {
    it("should delete records older than argument") {
      val now = Instant.now
      val d1 = now.minus(1, ChronoUnit.DAYS)
      val d2 = now.minus(2, ChronoUnit.DAYS)
      val d3 = now.minus(3, ChronoUnit.DAYS)

      val data =
        Seq(d1, d3).map { inst =>
          struct.PersonEvent(
            personId = 1,
            tenantId = 1,
            action = "Visited a page",
            normalizedAction = "visited a page",
            occurredAt = inst,
            source = Some("source"),
            properties = Json.Null
          )
        }

      val (se0, se1) = (data(0), data(1))

      val program = for {
        i0 <- recentActivity.insert(se0)
        i1 <- recentActivity.insert(se1)
        c0 <- countSql(se0).transact(xa)
        c1 <- countSql(se1).transact(xa)
        d0 <- recentActivity.delete(d2)
        c2 <- countSql(se0).transact(xa)
        c3 <- countSql(se1).transact(xa)
        d1 <- delSql(se0).transact(xa) // cleanup
      } yield (i0, i1, c0, c1, d0, c2, c3, d1)

      assert(program.unsafeRunSync() === (1, 1, 1, 1, 1, 1, 0, 1))
    }
  }
}
