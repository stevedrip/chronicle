package chronicle.migrator.migrations

import org.flywaydb.core.api.migration.{BaseJavaMigration, Context}

import scala.util.Properties

class V20230626161551__create_source_actions_table extends BaseJavaMigration {
  override def migrate(context: Context): Unit = {
    e(
      context,
      """|CREATE TABLE source_actions (
         |    id character varying(255) NOT NULL,
         |    tenant_id bigint NOT NULL
         |) PARTITION BY HASH (tenant_id);
         |""".stripMargin
    )

    e(
      context,
      """|ALTER TABLE ONLY source_actions
         |    ADD CONSTRAINT source_actions_pkey
         |    PRIMARY KEY (tenant_id, id);
         |""".stripMargin
    )

    val env = sys.env.get("WORKSPACE").getOrElse("development")
    val numPartitions = if (Seq("development", "test").contains(env)) 2 else 512
    (0.to(numPartitions - 1)).foreach { i =>
      val mod = f"$i%03d"
      e(
        context,
        s"""|CREATE TABLE source_actions_p$mod
            |PARTITION OF source_actions
            |FOR VALUES WITH (modulus $numPartitions, remainder $i);
            |""".stripMargin
      )
    }
  }

  private def e(context: Context, sql: String): Unit = {
    context.getConnection.createStatement().executeUpdate(sql)
    ()
  }
}
