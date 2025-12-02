package chronicle.writer.db.pg

import chronicle.core.struct
import doobie.*
import doobie.implicits.*

object SourceAction extends IdempotentWriter[struct.PersonEvent] {
  type Record = (
    String, // id
    Int // tenant_id
  )

  val tableName = "source_actions"
  val columns = Seq(
    "id",
    "tenant_id"
  )

  def toRecord(
    a: struct.PersonEvent
  ): Record = (
    a.action,
    a.tenantId
  )

  val write: Write[struct.PersonEvent] = Write[Record].contramap(toRecord)
}
