package chronicle.writer.prometheus

import cats.*
import cats.implicits.*
import cats.effect.*
import io.chrisdavenport.epimetheus.*

case class MetricsCollection[F[_]](
  decodes: Histogram[F],
  events: UnlabelledCounter[F, String],
  errors: UnlabelledCounter[F, String],
  lag: UnlabelledGauge[F, String]
) {
  def mapK[G[_]](fk: F ~> G): MetricsCollection[G] =
    new MetricsCollection(
      decodes.mapK(fk),
      events.mapK(fk),
      errors.mapK(fk),
      lag.mapK(fk)
    )
}

object MetricsCollection {
  def build[F[_]: Sync](
    registry: CollectorRegistry[F],
    prefix: Name
  ) = for {
    decodes <- Histogram.noLabels(
      registry,
      prefix |+| Name("_") |+| Name("decodes_total"),
      "Total Decodes."
    )
    events <- Counter.labelled(
      registry,
      prefix |+| Name("_") |+| Name("events_total"),
      "Total Events Processed.",
      Sized(Label("type")),
      { (e: String) => Sized(e) }
    )
    errors <- Counter.labelled(
      registry,
      prefix |+| Name("_") |+| Name("errors_total"),
      "Total Errors.",
      Sized(Label("error")),
      { (e: String) => Sized(e) }
    )
    lag <- Gauge.labelled(
      registry,
      prefix |+| Name("_") |+| Name("lag_ms"),
      "Milliseconds behind latest record",
      Sized(Label("shard_id")),
      { (e: String) => Sized(e) }
    )
  } yield MetricsCollection[F](decodes, events, errors, lag)
}
