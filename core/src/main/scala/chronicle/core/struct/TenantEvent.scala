package chronicle.core.struct

import java.time.Instant

final case class TenantEvent(
  // these values are used for computing primary keys
  tenantId: Int,
  action: String,
  occurredAt: Instant,
  // data-only fields used for serialization into the eventPayload
  category: Option[String]
)
