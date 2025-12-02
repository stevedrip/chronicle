package chronicle.migrator.migrations

import org.flywaydb.core.api.migration.{BaseJavaMigration, Context}

class V00002__drop_test_table extends BaseJavaMigration {
  override def migrate(context: Context): Unit = {
    context.getConnection
      .createStatement()
      .executeUpdate(
        """|DROP TABLE test CASCADE;
           |""".stripMargin
      )
    ()
  }
}
