package chronicle.writer

import java.net.URI
import java.util.Date

import cats.implicits.*
import com.amazonaws.auth.{AWSStaticCredentialsProvider, BasicAWSCredentials}
import com.typesafe.config.Config
import fs2.aws.kinesis.{KinesisConsumerSettings, Polling}
import software.amazon.awssdk.auth.credentials.{
  AwsBasicCredentials,
  AwsCredentialsProvider,
  DefaultCredentialsProvider,
  StaticCredentialsProvider
}
import software.amazon.awssdk.awscore.client.builder.AwsClientBuilder
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.cloudwatch.{
  CloudWatchAsyncClient,
  CloudWatchAsyncClientBuilder
}
import software.amazon.awssdk.services.dynamodb.{DynamoDbAsyncClient, DynamoDbAsyncClientBuilder}
import software.amazon.awssdk.services.kinesis.{KinesisAsyncClient, KinesisAsyncClientBuilder}
import software.amazon.kinesis.common.InitialPositionInStream

import scala.util.Try

case class AppConfig(
  awsRegion: Region,
  streamName: String,
  appName: String,
  workspace: String,
  awsHost: Option[String],
  awsPort: Option[Long],
  awsKeyId: Option[String],
  awsKeySecret: Option[String]
) {
  val cp: AwsCredentialsProvider =
    if (awsKeyId.isDefined && awsKeySecret.isDefined) {
      StaticCredentialsProvider.create(AwsBasicCredentials.create(awsKeyId.get, awsKeySecret.get))
    } else {
      DefaultCredentialsProvider.create()
    }
}

extension (config: Config) {
  def app: AppConfig = AppConfig(
    awsHost = Try(config.getString("aws.host")).toOption,
    awsPort = Try(config.getLong("aws.port")).toOption,
    awsRegion = Region.of(config.getString("aws.region")),
    awsKeyId = Try(config.getString("aws.key-id")).toOption,
    awsKeySecret = Try(config.getString("aws.key-secret")).toOption,
    streamName = config.getString("aws.kinesis-stream-name"),
    appName = config.getString("app.name"),
    workspace = config.getString("workspace")
  )
}

extension (appConfig: AppConfig) {
  private def configure[B <: AwsClientBuilder[B, C], C](
    awsClientBuilder: AwsClientBuilder[B, C]
  ): B = {
    val builder = awsClientBuilder
      .credentialsProvider(appConfig.cp)
      .region(appConfig.awsRegion)

    if (appConfig.awsHost.isDefined && appConfig.awsPort.isDefined) {
      builder.endpointOverride(
        URI.create(s"http://${appConfig.awsHost.get}:${appConfig.awsPort.get}")
      )
    } else {
      builder
    }
  }

  // used by kinesis to uniquely identify this consumer,
  // uses on dynamodb table of the same name
  def appIdentifier: String = s"${appConfig.appName}-writer-${appConfig.workspace}"

  def kinesisSdkBuilder: KinesisAsyncClientBuilder =
    appConfig.configure(KinesisAsyncClient.builder())
  def dynamoSdkBuilder: DynamoDbAsyncClientBuilder =
    appConfig.configure(DynamoDbAsyncClient.builder())
  def cloudwatchSdkBuilder: CloudWatchAsyncClientBuilder =
    appConfig.configure(CloudWatchAsyncClient.builder())

  def consumerConfig: KinesisConsumerSettings = KinesisConsumerSettings(
    appConfig.streamName,
    appIdentifier,
    initialPositionInStream = InitialPositionInStream.TRIM_HORIZON.asLeft[Date],
    retrievalMode = Polling
  )
}
