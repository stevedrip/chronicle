package chronicle.writer.db.service

import cats.syntax.all.*
import cats.effect.*
import chronicle.core.struct
import chronicle.writer.db.dao
import chronicle.writer.db.pg
import doobie.*

class TenantEvent[F[_]: MonadCancelThrow](xa: Transactor[F]) extends dao.TenantEvent[F] {
  val name = "tenant_events"

  def insert(event: struct.TenantEvent): F[Int] = 1.pure[F]
  def insertBatch(events: Seq[struct.TenantEvent]): F[Int] = events.length.pure[F]
}
