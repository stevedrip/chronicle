package chronicle.reader.db.service

import cats.syntax.all.*
import cats.effect.*
import fs2.Stream
import chronicle.reader.db.dao
import chronicle.reader.db.pg
import chronicle.core.struct
import doobie.*
import doobie.implicits.*

import java.time.Instant

class PersonRecentActivity[F[_]: MonadCancelThrow](xa: Transactor[F])
    extends dao.PersonRecentActivity[F] {
  def getRecentActivity(
    tenantId: Int,
    limit: Int,
    occurredAtLowerBound: Instant,
    occurredAtUpperBound: Instant
  ): Stream[F, struct.PersonRecentActivity] =
    pg.PersonRecentActivity
      .getRecentActivity(
        tenantId: Int,
        limit: Int,
        occurredAtLowerBound: Instant,
        occurredAtUpperBound: Instant
      )
      .transact(xa)
}
