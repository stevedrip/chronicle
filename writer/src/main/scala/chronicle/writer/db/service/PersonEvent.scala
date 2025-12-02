package chronicle.writer.db.service

import cats.effect.*
import cats.syntax.all.*
import chronicle.core.struct
import chronicle.writer.db.dao
import doobie.*

class PersonEvent[F[_]: MonadCancelThrow: Clock](
  sourceAction: dao.SourceAction[F],
  recentActivity: dao.RecentActivity[F],
  xa: Transactor[F]
) extends dao.PersonEvent[F] {
  val name = "person_events"

  def insert(event: struct.PersonEvent): F[Int] =
    for {
      a <- sourceAction.insert(event)
      b <- recentActivity.insert(event)
    } yield (a + b)

  def insertBatch(events: Seq[struct.PersonEvent]): F[Int] =
    for {
      a <- sourceAction.insertBatch(events)
      b <- recentActivity.insertBatch(events)
    } yield (a + b)
}
