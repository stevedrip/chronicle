package chronicle.writer.db.dao

import cats.FlatMap
import chronicle.core.struct
import io.chrisdavenport.epimetheus.*
import trace4cats.Trace

import java.time.Instant

trait RecentActivity[F[_]] extends Writer[F, struct.PersonEvent] { self =>
  def delete(olderThan: Instant): F[Int]

  def observed(using trace: Trace[F], flatMap: FlatMap[F])(metric: UnlabelledCounter[F, String]) =
    new RecentActivity[F] {
      val name = self.name
      def insert(event: struct.PersonEvent): F[Int] =
        observe(metric, "insert", self.insert(event))
      def insertBatch(events: Seq[struct.PersonEvent]) =
        observe(metric, "insertBatch", self.insertBatch(events))
      def delete(olderThan: Instant): F[Int] = observe(metric, "delete", self.delete(olderThan))
    }
}
