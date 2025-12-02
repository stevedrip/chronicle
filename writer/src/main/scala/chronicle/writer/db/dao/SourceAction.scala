package chronicle.writer.db.dao

import cats.FlatMap
import chronicle.core.struct
import io.chrisdavenport.epimetheus.*
import trace4cats.Trace

trait SourceAction[F[_]] extends Writer[F, struct.PersonEvent] { self =>
  def observed(using trace: Trace[F], flatMap: FlatMap[F])(metric: UnlabelledCounter[F, String]) =
    new SourceAction[F] {
      val name = self.name
      def insert(event: struct.PersonEvent): F[Int] =
        observe(metric, "insert", self.insert(event))
      def insertBatch(events: Seq[struct.PersonEvent]) =
        observe(metric, "insertBatch", self.insertBatch(events))
    }
}
