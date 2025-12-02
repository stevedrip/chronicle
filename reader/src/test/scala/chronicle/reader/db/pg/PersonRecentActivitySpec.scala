package chronicle.reader.db.pg

import cats.syntax.all.*
import cats.effect.*
import chronicle.core.db.{database, XaUtils}
import chronicle.core.struct
import com.typesafe.config.ConfigFactory
import doobie.*
import doobie.implicits.*
import doobie.implicits.javasql.*
import doobie.postgres.*
import doobie.postgres.implicits.*
import doobie.postgres.pgisimplicits.*
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.time.Millis

import java.time.Instant
import java.time.temporal.ChronoUnit

class PersonRecentActivitySpec extends AnyFunSpec {
  import cats.effect.unsafe.implicits.global

  val config = ConfigFactory.load

  // Always roll back to make testing repeatable
  val xa = Transactor.after.set(
    XaUtils.make[IO]("test", config.database),
    HC.rollback
  )

  val update: Update[(String, Int, Int, Instant)] =
    Update[(String, Int, Int, Instant)](
      "INSERT INTO recent_activities (action, tenant_id, person_id, occurred_at) VALUES (?, ?, ?, ?)"
    )

  val currentTime = Instant.now()
  describe("getPersonRecentActivity") {
    it("should get actions") {
      val program = for {
        updates <- update.updateMany(
          Seq(
            ("one", 1, 8, currentTime),
            ("two", 1, 7, currentTime),
            ("tres", 2, 6, currentTime)
          )
        )
        actions <- PersonRecentActivity
          .getRecentActivity(1)
          .compile
          .toList
          .map(a =>
            a.map(b =>
              struct.PersonRecentActivity(
                b.personId,
                b.count,
                b.maxOccurredAt.truncatedTo(ChronoUnit.MILLIS) // rounded
              )
            )
          )
      } yield (updates, actions)

      val (updates, actions) = program.transact(xa).unsafeRunSync()
      assert(updates === 3)
      assert(actions.toSet === Set(
        struct.PersonRecentActivity(7, 1, currentTime.truncatedTo(ChronoUnit.MILLIS)),
        struct.PersonRecentActivity(8, 1, currentTime.truncatedTo(ChronoUnit.MILLIS))
      ))
    }
  }
}
