package chronicle.writer.db.service

import cats.syntax.all.*
import cats.effect.*
import chronicle.core.struct
import chronicle.writer.db.dao
import chronicle.writer.db.pg
import doobie.*
import doobie.implicits.*

class SourceAction[F[_]: MonadCancelThrow](xa: Transactor[F]) extends dao.SourceAction[F] {
  val name = pg.SourceAction.tableName

  def isSourceAction(event: struct.PersonEvent): Boolean = {
    // Example validation
    event.source.isDefined
  }

  def insert(event: struct.PersonEvent): F[Int] = {
    if (!isSourceAction(event)) {
      0.pure[F] // Optimization to skip creating connection
    } else {
      pg.SourceAction.insert(event).transact(xa)
    }
  }

  def insertBatch(events: Seq[struct.PersonEvent]): F[Int] = {
    val validEvents = events.filter(isSourceAction)

    if (validEvents.isEmpty) {
      0.pure[F] // Optimization to skip creating connection
    } else {
      pg.SourceAction.insertBatch(validEvents).transact(xa)
    }
  }
}
