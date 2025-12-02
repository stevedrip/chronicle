package chronicle.writer.db.pg

import chronicle.core.struct
import doobie.*
import doobie.implicits.*
import doobie.postgres.implicits.*

import java.time.Instant

object RecentActivity extends IdempotentWriter[struct.PersonEvent] {
  type Record = (
    Int, // tenant_id
    Instant, // occurred_at
    String, // action
    Long // person_id
  )

  val tableName = "recent_activities"
  val columns = Seq(
    "tenant_id",
    "occurred_at",
    "action",
    "person_id"
  )

  def toRecord(
    a: struct.PersonEvent
  ): Record = (
    a.tenantId,
    a.occurredAt,
    a.normalizedAction,
    a.personId
  )

  val write: Write[struct.PersonEvent] = Write[Record].contramap(toRecord)

  val deleteSql: String = s"DELETE FROM $tableName WHERE occurred_at < ?"

  def delete(olderThan: Instant): ConnectionIO[Int] =
    Update[Instant](deleteSql).toUpdate0(olderThan).run
}
