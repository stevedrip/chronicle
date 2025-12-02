package chronicle.migrator.migrations

import org.flywaydb.core.api.migration.{BaseJavaMigration, Context}

class V00001__create_test_table extends BaseJavaMigration {
  override def migrate(context: Context): Unit = {
    context.getConnection
      .createStatement()
      .executeUpdate(
        """|CREATE TABLE test (
           | name TEXT NOT NULL PRIMARY KEY
           |);""".stripMargin
      )
    ()
  }
}
