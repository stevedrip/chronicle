package chronicle.writer.db.service

import cats.*
import cats.syntax.all.*
import cats.effect.*
import chronicle.core.struct
import chronicle.writer.db.dao
import chronicle.writer.db.pg
import doobie.*
import doobie.implicits.*

import java.time.Instant

import scala.concurrent.duration.*

class RecentActivity[F[_]: MonadCancelThrow: Clock](xa: Transactor[F])
    extends dao.RecentActivity[F] {
  val name = pg.RecentActivity.tableName

  val recentActivityAge = 90.days.toSeconds

  def isRecentActivity(duration: FiniteDuration, event: struct.PersonEvent): Boolean = {
    val eventDaysAge = duration.toSeconds - event.occurredAt.getEpochSecond

    // Example validation
    val valid = event.source.isDefined

    valid && eventDaysAge < recentActivityAge
  }

  def insert(event: struct.PersonEvent): F[Int] =
    Clock[F].realTime.flatMap { duration =>
      val empty = !isRecentActivity(duration, event)

      if (empty) {
        0.pure[F] // Optimization to skip creating connection
      } else {
        pg.RecentActivity.insert(event).transact(xa)
      }
    }

  def insertBatch(events: Seq[struct.PersonEvent]): F[Int] =
    Clock[F].realTime.flatMap { duration =>
      val validEvents = events.filter(isRecentActivity(duration, _))

      if (validEvents.isEmpty) {
        0.pure[F] // Optimization to skip creating connection
      } else {
        pg.RecentActivity.insertBatch(validEvents).transact(xa)
      }
    }

  def delete(olderThan: Instant): F[Int] =
    pg.RecentActivity.delete(olderThan).transact(xa)
}
