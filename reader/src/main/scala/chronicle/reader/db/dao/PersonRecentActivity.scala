package chronicle.reader.db.dao

import cats.FlatMap
import chronicle.core.struct
import fs2.Stream
import io.chrisdavenport.epimetheus.*
import trace4cats.Trace

import java.time.Instant

trait PersonRecentActivity[F[_]] { self =>
  def getRecentActivity(
    tenantId: Int,
    limit: Int,
    occurredAtLowerBound: Instant,
    occurredAtUpperBound: Instant
  ): Stream[F, struct.PersonRecentActivity]
}
