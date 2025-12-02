package chronicle.core.struct

import io.circe.Json

import java.time.Instant

final case class PersonEvent(
  personId: Long,
  tenantId: Int,
  action: String,
  normalizedAction: String,
  occurredAt: Instant,
  source: Option[String],
  properties: Json
)

final case class PersonEventReader(
  action: String,
  tenantId: Int,
  personId: Int
)

final case class PersonRecentActivity(
  personId: Long,
  count: Int,
  maxOccurredAt: Instant
)
