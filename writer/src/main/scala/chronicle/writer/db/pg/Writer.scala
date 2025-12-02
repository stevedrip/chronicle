package chronicle.writer.db.pg

import cats.*
import cats.syntax.all.*
import io.chrisdavenport.epimetheus.*

trait Writer[F[_], E] {
  def name: String
  def insert(event: E): F[Int]
  def insertBatch(events: Seq[E]): F[Int]
}
