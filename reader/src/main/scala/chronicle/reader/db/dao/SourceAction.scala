package chronicle.reader.db.dao

import cats.FlatMap
import fs2.Stream
import io.chrisdavenport.epimetheus.*
import trace4cats.Trace

trait SourceAction[F[_]] { self =>
  def getActions(tenantId: Int): Stream[F, String]
}
