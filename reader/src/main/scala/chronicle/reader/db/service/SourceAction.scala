package chronicle.reader.db.service

import cats.syntax.all.*
import cats.effect.*
import fs2.Stream
import chronicle.reader.db.dao
import chronicle.reader.db.pg
import doobie.*
import doobie.implicits.*

class SourceAction[F[_]: MonadCancelThrow](xa: Transactor[F]) extends dao.SourceAction[F] {
  def getActions(tenantId: Int): Stream[F, String] =
    pg.SourceAction.getActions(tenantId).transact(xa)
}
