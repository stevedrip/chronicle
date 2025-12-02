package chronicle.writer.db.dao

import cats.*
import cats.syntax.all.*
import chronicle.writer.db.pg
import io.chrisdavenport.epimetheus.*
import trace4cats.{Span, Trace}

// Appends observability to pg.Writer
trait Writer[F[_], E] extends pg.Writer[F, E] {
  def observe(metric: UnlabelledCounter[F, String], method: String, f: F[Int])(using
    trace: Trace[F],
    flatMap: FlatMap[F]
  ) = {
    trace.span(method)(
      for {
        _ <- trace.put("name", name)
        i <- f
        _ <- metric.label(name).incBy(i.toDouble)
        _ <- trace.put("num", i.toString)
      } yield i
    )
  }
}
