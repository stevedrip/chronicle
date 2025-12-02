package chronicle.writer.db.dao

import cats.syntax.all.*
import cats.FlatMap
import chronicle.core.struct
import io.chrisdavenport.epimetheus.*
import org.typelevel.log4cats.Logger
import trace4cats.Trace

trait TenantEvent[F[_]] extends Writer[F, struct.TenantEvent] { self =>
  def observed(using trace: Trace[F], flatMap: FlatMap[F], logger: Logger[F])(
    metric: UnlabelledCounter[F, String]
  ) =
    new TenantEvent[F] {
      val name = self.name
      def insert(event: struct.TenantEvent): F[Int] =
        logger.info(s"Tenant event: $event") *> observe(metric, "insert", self.insert(event))
      def insertBatch(events: Seq[struct.TenantEvent]) =
        observe(metric, "insertBatch", self.insertBatch(events))
    }
}
