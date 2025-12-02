package chronicle.reader.db.pg

import chronicle.core.struct.PersonRecentActivity
import chronicle.reader.db.dao
import fs2.Stream
import doobie.*
import doobie.implicits.*
import doobie.postgres.*
import doobie.postgres.implicits.*

import java.time.Instant

object PersonRecentActivity extends dao.PersonRecentActivity[ConnectionIO] {
  def getRecentActivity(
    tenantId: Int,
    limit: Int = 10,
    occurredAtLowerBound: Instant = Instant.ofEpochMilli(0),
    occurredAtUpperBound: Instant = Instant.ofEpochMilli(System.currentTimeMillis())
  ): Stream[ConnectionIO, PersonRecentActivity] =
    sql"""select
    person_id,
    count(*),
    max(occurred_at)
    from recent_activities
    where tenant_id = $tenantId
    and $occurredAtLowerBound <= occurred_at
      and occurred_at < $occurredAtUpperBound
    group by person_id
    order by count(*) desc
      limit $limit""".query[PersonRecentActivity].stream
}
