package chronicle.reader

import com.typesafe.config.Config

case class AppConfig(
  appName: String
)

extension (config: Config) {
  def app: AppConfig = AppConfig(
    appName = config.getString("app.name")
  )
}
