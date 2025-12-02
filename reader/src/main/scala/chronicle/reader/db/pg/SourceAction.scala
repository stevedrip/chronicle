package chronicle.reader.db.pg

import chronicle.reader.db.dao
import fs2.Stream
import doobie.*
import doobie.implicits.*

object SourceAction extends dao.SourceAction[ConnectionIO] {
  def getActions(tenantId: Int): Stream[ConnectionIO, String] =
    sql"SELECT id FROM source_actions WHERE tenant_id = $tenantId".query[String].stream
}
