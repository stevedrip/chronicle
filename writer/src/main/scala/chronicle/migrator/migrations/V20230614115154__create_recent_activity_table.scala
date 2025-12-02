package chronicle.migrator.migrations

import org.flywaydb.core.api.migration.{BaseJavaMigration, Context}

import scala.util.Properties

class V20230614115154__create_recent_activity_table extends BaseJavaMigration {
  override def migrate(context: Context): Unit = {
    e(
      context,
      """|CREATE TABLE recent_activities (
         |    tenant_id bigint NOT NULL,
         |    person_id bigint NOT NULL,
         |    action varchar(255) NOT NULL,
         |    occurred_at timestamp without time zone NOT NULL
         |);
         |""".stripMargin
    )

    e(
      context,
      """|ALTER TABLE ONLY recent_activities
         |    ADD CONSTRAINT recent_activities_pkey
         |    PRIMARY KEY (occurred_at, tenant_id, action, person_id);
         |""".stripMargin
    )

    e(
      context,
      """|CREATE INDEX recent_activities_tenant_id_idx
         |ON recent_activities (tenant_id);
         |""".stripMargin
    )

    e(
      context,
      """|CREATE INDEX recent_activities_person_id_idx
         |ON recent_activities (person_id);
         |""".stripMargin
    )
  }

  private def e(context: Context, sql: String): Unit = {
    context.getConnection.createStatement().executeUpdate(sql)
    ()
  }
}
