package chronicle.writer.db.pg

import doobie.*

/*
 * This class affords the ability to idempotently insert.
 */
abstract class IdempotentWriter[E] extends Writer[ConnectionIO, E] {
  type Record

  def tableName: String
  def name = tableName

  def columns: Seq[String]

  def toRecord(event: E): Record

  def insertSql: String = {
    val c = columns.mkString(",")
    val q = columns.map(_ => "?").mkString(",")
    s"INSERT INTO $tableName ($c) VALUES ($q) ON CONFLICT DO NOTHING"
  }

  def write: Write[E]
  def update = Update[E](insertSql)(write)

  def insert(event: E): ConnectionIO[Int] =
    update.toUpdate0(event).run

  def insertBatch(events: Seq[E]): ConnectionIO[Int] =
    update.updateMany(events)
}
