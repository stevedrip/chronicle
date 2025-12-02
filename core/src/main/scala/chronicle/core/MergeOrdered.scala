package chronicle.core

import cats._
import cats.Comparison
import cats.syntax.all._

/**
  * Given two sorted streams emits a single sorted stream, like in merge-sort. For entries that are
  * considered equal by the Order, the Semigroup is used to merge entries.
  *
  * Note: Each stream MUST BE ORDERED already.
  *
  * Note: Each stream MUST HAVE DISTINCT entries with respect to the Order.
  *
  * @example
  * {{{
  * scala> val left = Stream(("a", 1), ("c", 3), ("d", 5))
  * scala> val right = Stream(("b", 2), ("c", 4), ("e", 6))
  * scala> val order = Order.by(_._1) scala> val semigroup = (a, b) => (a._1, a._2 + b._2)
  * scala> mergeOrdered(left, right).toList res0: List[Int] = List(("a", 1), ("b", 2), ("c", 7), ("d", 5), ("e", 6))
  * }}}
  *
  * Derived from: https://github.com/typelevel/fs2/pull/3110/files
  */
def mergeOrdered[F[_], O](
  left: fs2.Stream[F, O],
  right: fs2.Stream[F, O],
  order: Order[O],
  semigroup: Semigroup[O]
): fs2.Stream[F, O] = {
  val ordering = order.toOrdering // collections API needs Ordering, not cats.Order

  def go(
    leftLeg: fs2.Stream.StepLeg[F, O],
    rightLeg: fs2.Stream.StepLeg[F, O]
  ): fs2.Pull[F, O, Unit] = {
    val lChunk = leftLeg.head
    val rChunk = rightLeg.head
    if (lChunk.nonEmpty && rChunk.nonEmpty) { // the only case where we need chunk merging and sorting
      val lFirst = lChunk(0)
      val rFirst = rChunk(0)
      val (lNext, rNext, out) = order.comparison(lFirst, rFirst) match {
        case Comparison.LessThan =>
          val (emit, keep) = lChunk.splitAt(
            lChunk.indexWhere(ordering.gteq(_, rFirst)).getOrElse(lChunk.size)
          )
          (keep, rChunk, emit)
        case Comparison.GreaterThan =>
          val (emit, keep) = rChunk.splitAt(
            rChunk.indexWhere(ordering.gteq(_, lFirst)).getOrElse(rChunk.size)
          )
          (lChunk, keep, emit)
        case Comparison.EqualTo =>
          // Outputting singleton/small chunks isn't particularly efficient
          // Consider changing if this becomes a bottleneck
          (lChunk.drop(1), rChunk.drop(1), fs2.Chunk.singleton(semigroup.combine(lFirst, rFirst)))
      }
      fs2.Pull.output(out) >> go(leftLeg.setHead(lNext), rightLeg.setHead(rNext))
    } else { // otherwise, we need to shift leg
      if (lChunk.isEmpty) {
        leftLeg.stepLeg.flatMap {
          case Some(leg) => go(leg, rightLeg)
          case None => fs2.Pull.output(rChunk) >> rightLeg.stream.pull.echo
        }
      } else {
        rightLeg.stepLeg.flatMap {
          case Some(leg) => go(leftLeg, leg)
          case None => fs2.Pull.output(lChunk) >> leftLeg.stream.pull.echo
        }
      }
    }
  }

  val leftPull = left.pull
  val rightPull = right.pull

  (leftPull.stepLeg, rightPull.stepLeg).tupled.flatMap {
    case (Some(leg1), Some(leg2)) => go(leg1, leg2)
    case (_, None) => leftPull.echo
    case (None, _) => rightPull.echo
  }.stream
}
