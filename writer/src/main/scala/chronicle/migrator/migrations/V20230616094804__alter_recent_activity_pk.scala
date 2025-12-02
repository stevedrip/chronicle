package chronicle.migrator.migrations

import org.flywaydb.core.api.migration.{BaseJavaMigration, Context}

import scala.util.Properties

class V20230616094804__alter_recent_activity_pk extends BaseJavaMigration {
  override def migrate(context: Context): Unit = {
    e(
      context,
      """|ALTER TABLE recent_activities
         |DROP CONSTRAINT recent_activities_pkey;
         |""".stripMargin
    )

    e(
      context,
      """|ALTER TABLE ONLY recent_activities
         |    ADD CONSTRAINT recent_activities_pkey
         |    PRIMARY KEY (occurred_at, tenant_id, person_id, action);
         |""".stripMargin
    )
  }

  private def e(context: Context, sql: String): Unit = {
    context.getConnection.createStatement().executeUpdate(sql)
    ()
  }
}
