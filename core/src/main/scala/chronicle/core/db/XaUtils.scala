package chronicle.core.db

import cats.data.Kleisli
import cats.effect.*
import cats.implicits.*
import doobie.*
import doobie.implicits.*
import doobie.hikari.*
import trace4cats.Span

import concurrent.duration.DurationInt

object XaUtils {
  def config(name: String, databaseConfig: DatabaseConfig): Config =
    Config(
      driverClassName = Some(databaseConfig.driver),
      jdbcUrl = Some(databaseConfig.url),
      username = Some(databaseConfig.user),
      password = Some(databaseConfig.password),
      connectionTimeout = databaseConfig.connectionTimeout.seconds,
      maximumPoolSize = Some(databaseConfig.poolSize)
    )

  def makePoolResource[F[_]: Async](
    name: String,
    databaseConfig: DatabaseConfig
  ): Resource[F, HikariTransactor[F]] = for {
    ce <- ExecutionContexts.fixedThreadPool[F](32)
    xa <- HikariTransactor.fromConfig[F](config(name, databaseConfig), ce)
  } yield xa

  def make[F[_]: Async](name: String, databaseConfig: DatabaseConfig): Transactor[F] = {
    Transactor.fromDriverManager[F](
      databaseConfig.driver,
      databaseConfig.url,
      databaseConfig.user,
      databaseConfig.password
    )
  }

  // Consider: deeper integration with Transactor to automatically trace sql statements
  def liftTraced[F[_]: Async](xa: Transactor[F]): Transactor[Kleisli[F, Span[F], *]] =
    xa.mapK[Kleisli[F, Span[F], *]](Kleisli.liftK)
}
