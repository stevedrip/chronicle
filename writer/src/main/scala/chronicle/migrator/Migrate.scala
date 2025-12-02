package chronicle.migrator

import cats.*
import cats.effect.*
import cats.effect.implicits.*
import cats.syntax.all.*
import chronicle.core.db.{database, DatabaseConfig}
import chronicle.writer.db.*
import com.typesafe.config.ConfigFactory
import fly4s.core.*
import fly4s.core.data.*
import fly4s.implicits.*
import org.flywaydb.core.api.MigrationInfo

import scala.concurrent.duration.*
import scala.jdk.CollectionConverters.*

object Migrate extends IOApp {
  def databaseConfigResource[F[_]: Sync]: Resource[F, DatabaseConfig] =
    Resource.make(Sync[F].blocking(ConfigFactory.load.database))(_ => Sync[F].unit)

  def fly4sResource[F[_]: Async](
    databaseConfig: DatabaseConfig,
    configUpdate: Fly4sConfig => Fly4sConfig = Id[Fly4sConfig]
  ): Resource[F, Fly4s[F]] = Fly4s.make[F](
    url = databaseConfig.url,
    user = Some(databaseConfig.user),
    password = Some(databaseConfig.password.toCharArray),
    config = configUpdate(
      Fly4sConfig(
        table = databaseConfig.migrationsTable,
        locations = Location.of(databaseConfig.migrationsLocation),
        baselineOnMigrate = true,
        baselineVersion = MigrationVersion("00000"),
        group = true,
        outOfOrder = false,
        validateMigrationNaming = true,
        defaultSchemaName = Some("public")
      )
    )
  )

  override def run(args: List[String]): IO[ExitCode] = {
    val parsedArgs = Args.parse(args)
    if (parsedArgs.action.isEmpty) {
      IO.println(s"ERROR: action is required!\n\n$helpMessage").as(ExitCode.Error)
    } else {
      databaseConfigResource[IO].use { dbConfig =>
        parsedArgs.action.get match {
          case Action.ValidateAndMigrate =>
            fly4sResource[IO](
              dbConfig,
              config =>
                config
                  .withIgnoreMigrationPatterns(List(ValidatePattern.ignorePendingMigrations))
                  .withTargetVersion(parsedArgs.targetVersion)
            ).use { fly4s =>
              for {
                result <- fly4s.validateAndMigrate
                ioResult <- ValidatedMigrateResult.liftTo[IO](result)
                _ <- IO.println(
                  s"migrations: ${ioResult.migrations.asScala.map(_.version).mkString(", ")}"
                )
                _ <- IO.println(s"num executed: ${ioResult.migrationsExecuted}")
                _ <- IO.println(s"success?: ${ioResult.success}")
                dumpResult <- schemaDump[IO](dbConfig)
                _ <- IO.print(dumpResult.stdout)
                _ <- IO.print(dumpResult.stderr)
              } yield dumpResult.exitCode
            }
          case Action.Validate =>
            fly4sResource[IO](
              dbConfig,
              config =>
                config.withIgnoreMigrationPatterns(List(ValidatePattern.ignorePendingMigrations))
            ).use { fly4s =>
              for {
                result <- fly4s.validate
                _ <- IO.println(result)
              } yield ExitCode.Success
            }
          case Action.Migrate =>
            fly4sResource[IO](
              dbConfig,
              config => config.withTargetVersion(parsedArgs.targetVersion)
            )
              .use { fly4s =>
                for {
                  result <- fly4s.migrate
                  _ <- IO.println(
                    s"migrations: ${result.migrations.asScala.map(_.version).mkString(", ")}"
                  )
                  _ <- IO.println(s"num executed: ${result.migrationsExecuted}")
                  _ <- IO.println(s"success?: ${result.success}")
                  dumpResult <- schemaDump[IO](dbConfig)
                  _ <- IO.print(dumpResult.stdout)
                  _ <- IO.print(dumpResult.stderr)
                } yield dumpResult.exitCode
              }
          case Action.Info =>
            fly4sResource[IO](dbConfig).use { fly4s =>
              for {
                results <- fly4s.info
                out <- IO.pure(results.all.map(_.show).mkString("\n"))
                _ <- IO.println(out)
              } yield ExitCode.Success
            }
          case Action.Undo =>
            fly4sResource[IO](dbConfig).use { fly4s =>
              for {
                result <-
                  fly4s.undo // flyway-proprietary error message appears until first undo migration is created
                _ <- IO.println(result)
              } yield ExitCode.Success
            }
          case Action.Clean =>
            fly4sResource[IO](dbConfig).use { fly4s =>
              for {
                result <- fly4s.clean
                _ <- IO.println(result)
              } yield ExitCode.Success
            }
          case Action.Baseline =>
            fly4sResource[IO](dbConfig).use { fly4s =>
              for {
                result <- fly4s.baseline
                _ <- IO.println(result)
              } yield ExitCode.Success
            }
          case Action.Repair =>
            fly4sResource[IO](dbConfig).use { fly4s =>
              for {
                result <- fly4s.repair
                _ <- IO.println(result)
              } yield ExitCode.Success
            }
          case Action.SchemaDump =>
            for {
              r <- schemaDump[IO](dbConfig)
              _ <- IO.print(r.stdout)
              _ <- IO.print(r.stderr)
            } yield r.exitCode
          case Action.Help =>
            IO.println(helpMessage).as(ExitCode.Success)
        }
      }
    }
  }

  def schemaDump[F[_]: Async](
    dbConfig: DatabaseConfig,
    timeout: Duration = 60.seconds
  ): F[CommandResult] = {
    val connStr =
      s"postgresql://${dbConfig.user}:${dbConfig.password}@${dbConfig.host}:${dbConfig.port}/${dbConfig.name}"
    OSUtils
      .executeShellCommand[F](
        "pg_dump",
        "--format=plain",
        "--no-owner",
        "--no-privileges",
        "--schema-only",
        "--schema=public",
        "--file=structure.sql",
        connStr
      )
      .timeout(timeout)
  }

  def helpMessage: String =
    s"""|chronicle migrate ACTION [OPTIONS]
       |
       |actions:
       |
       |  ${Action.values.map(Action.toString(_)).mkString(", ")}
       |
       |options:
       |
       |  --target-version VERSION
       |
       |    Only applicable to ${Action.toString(Action.Migrate)} and ${Action.toString(
      Action.ValidateAndMigrate
    )}
       |
       |""".stripMargin

  given Show[MigrationInfo] = Show.show(migrationInfoToString(_))

  def migrationInfoToString(info: MigrationInfo): String =
    s"""|##################################################
        |version:      ${info.getVersion} (${info.getType})
        |description:  ${info.getDescription}
        |state:        ${info.getState}
        |installed by: ${info.getInstalledBy}
        |installed on: ${info.getInstalledOn}
    """.stripMargin
}
