package chronicle.core.db

import com.typesafe.config.Config

case class DatabaseConfig(
  url: String,
  host: String,
  port: Int,
  name: String,
  user: String,
  password: String,
  connectionTimeout: Int,
  poolSize: Int,
  driver: String,
  migrationsTable: String,
  migrationsLocation: String
)

extension (config: Config) {
  def database: DatabaseConfig = {
    val db = config.getConfig("database")
    DatabaseConfig(
      url = db.getString("url"),
      host = db.getString("host"),
      port = db.getInt("port"),
      name = db.getString("name"),
      user = db.getString("user"),
      password = db.getString("password"),
      connectionTimeout = db.getInt("connection-timeout"),
      poolSize = db.getInt("pool-size"),
      driver = db.getString("driver"),
      migrationsTable = db.getString("migrations-table"),
      migrationsLocation = db.getString("migrations-location")
    )
  }
}
