package chronicle.reader.db.pg

import cats.syntax.all.*
import cats.effect.*
import chronicle.core.db.{database, XaUtils}
import com.typesafe.config.ConfigFactory
import doobie.*
import doobie.implicits.*
import org.scalatest.funspec.AnyFunSpec

class SourceActionSpec extends AnyFunSpec {
  import cats.effect.unsafe.implicits.global

  val config = ConfigFactory.load

  // Always roll back to make testing repeatable
  val xa = Transactor.after.set(
    XaUtils.make[IO]("test", config.database),
    HC.rollback
  )

  val update: Update[(String, Int)] =
    Update[(String, Int)]("INSERT INTO source_actions (id, tenant_id) VALUES (?, ?)")

  describe("getActions") {
    it("should get actions") {
      val program = for {
        updates <- update.updateMany(
          Seq(
            ("one", 1),
            ("two", 1),
            ("tres", 2)
          )
        )
        actions <- SourceAction.getActions(1).compile.toList
      } yield (updates, actions)

      val (updates, actions) = program.transact(xa).unsafeRunSync()
      assert(updates === 3)
      assert(actions.toSet === Set("one", "two"))
    }
  }
}
