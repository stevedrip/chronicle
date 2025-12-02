lazy val versions = new {
  val scala = "3.3.7"

  val apacheCommons = "1.10.0"
  val circe = "0.14.5"
  val doobie = "1.0.0-RC2"
  val epimetheus = "0.5.0"
  val epimetheusHttp4s = "0.6.0"
  val fly4s = "0.0.18"
  val fs2Aws = "6.0.2"
  val http4s = "0.23.22"
  val logback = "1.4.8"
  val logstash = "7.4"
  val scalacheck = "1.17.0"
  val scalaTest = "3.2.16"
  val trace4cats = "0.14.3"
  val trace4catsHttp4s = "0.14.1" // Bypass https://github.com/trace4cats/trace4cats-http4s/pull/156
  val typelevelDisciplineCore = "1.5.1"
  val typelevelDisciplineScalatest = "2.2.0"
  val typesafeConfig = "1.4.2"
}

lazy val modules = new {
  def apacheCommons(module: String): ModuleID =
    "org.apache.commons" % s"commons-$module" % versions.apacheCommons
  def circe(module: String): ModuleID =
    "io.circe" %% s"circe-$module" % versions.circe
  def doobie(module: String): ModuleID =
    "org.tpolecat" %% s"doobie-$module" % versions.doobie
  def epimetheus(module: String): ModuleID =
    "io.chrisdavenport" %% s"epimetheus-$module" % versions.epimetheus
  def fly4s(module: String): ModuleID =
    "com.github.geirolz" %% s"fly4s-$module" % versions.fly4s
  def fs2Aws(module: String): ModuleID =
    "io.laserdisc" %% s"fs2-aws-$module" % versions.fs2Aws
  def http4s(module: String): ModuleID =
    "org.http4s" %% s"http4s-$module" % versions.http4s
  def logback(module: String): ModuleID =
    "ch.qos.logback" % s"logback-$module" % versions.logback
  def logstash(module: String): ModuleID =
    "net.logstash.logback" % s"logstash-logback-$module" % versions.logstash
  def trace4cats(module: String): ModuleID =
    "io.janstenpickle" %% s"trace4cats-$module" % versions.trace4cats
  def trace4catsHttp4s(module: String): ModuleID =
    "io.janstenpickle" %% s"trace4cats-http4s-$module" % versions.trace4catsHttp4s

  val epimetheus: ModuleID =
    "io.chrisdavenport" %% s"epimetheus" % versions.epimetheus
  val epimetheusHttp4s: ModuleID =
    "io.chrisdavenport" %% s"epimetheus-http4s" % versions.epimetheusHttp4s
  val scalacheck: ModuleID =
    "org.scalacheck" %% "scalacheck" % versions.scalacheck % Test
  val scalaTest: ModuleID =
    "org.scalatest" %% "scalatest" % versions.scalaTest % Test
  def typelevelDisciplineCore: ModuleID =
    "org.typelevel" %% s"discipline-core" % versions.typelevelDisciplineCore % Test
  def typelevelDisciplineScalatest: ModuleID =
    "org.typelevel" %% s"discipline-scalatest" % versions.typelevelDisciplineScalatest % Test
  val typesafeConfig =
    "com.typesafe" % "config" % versions.typesafeConfig
}

lazy val buildSettings = Seq(
  scalaVersion := versions.scala,
  fork := true,
  scalacOptions ++= Seq(
    "-explain-types"
  ),
  javaOptions ++= Seq(
    // Avoid bugs in java standard library around Instant and Timestamp and WITHOUT TIME ZONE
    // https://github.com/typelevel/doobie/issues/633
    "-Duser.timezone=UTC"
  )
)

lazy val projectSettings = buildSettings ++ Seq(
  organization := "drip"
)

lazy val assemblySettings = Seq(
  assembly / assemblyJarName := name.value + ".jar",
  assembly / assemblyMergeStrategy := {
    case PathList("META-INF", xs @ _*) =>
      xs.map { _.toLowerCase } match {
        case "services" :: xs =>
          MergeStrategy.filterDistinctLines
        case _ => MergeStrategy.discard
      }
    case PathList("reference.conf") => MergeStrategy.concat
    case _ => MergeStrategy.first
  }
)

lazy val benchmark = project in file("benchmark")

lazy val core = (project in file("core"))
  .settings(projectSettings)
  .settings(
    name := "chronicle-core",
    version := "0.1.0-SNAPSHOT",
    libraryDependencies ++= Seq(
      modules.circe("generic"),
      modules.circe("parser"),
      modules.circe("testing"),
      modules.doobie("core"),
      modules.doobie("hikari"),
      modules.doobie("postgres"),
      modules.epimetheus,
      modules.http4s("dsl"),
      modules.logback("classic"),
      modules.logstash("encoder"),
      modules.trace4cats("core"),
      modules.scalacheck,
      modules.scalaTest,
      modules.typelevelDisciplineCore,
      modules.typelevelDisciplineScalatest,
      modules.typesafeConfig
    ),
    Test / envVars += ("WORKSPACE" -> "test")
  )
  .settings(assemblySettings)

lazy val reader = (project in file("reader"))
  .settings(projectSettings)
  .settings(
    name := "chronicle-reader",
    version := "0.1.0-SNAPSHOT",
    libraryDependencies ++= Seq(
      modules.epimetheusHttp4s,
      modules.http4s("ember-server"),
      modules.trace4catsHttp4s("server")
    ),
    Test / envVars += ("WORKSPACE" -> "test")
  )
  .settings(assemblySettings)
  .dependsOn(core)
  .dependsOn(core % "test->test")

lazy val writer = (project in file("writer"))
  .settings(projectSettings)
  .settings(
    name := "chronicle-writer",
    version := "0.1.0-SNAPSHOT",
    libraryDependencies ++= Seq(
      modules.http4s("ember-server"),
      modules.fs2Aws("kinesis"),
      modules.trace4cats("fs2"),
      modules.fly4s("core"),
      modules.apacheCommons("text")
    ),
    Test / envVars += ("WORKSPACE" -> "test")
  )
  .settings(assemblySettings :+ (assembly / mainClass := Some("chronicle.writer.Main")))
  .dependsOn(core)
  .dependsOn(core % "test->test")
