package chronicle.core

import cats.Order
import cats.Semigroup
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

class MergeOrderedSpec extends AnyFunSpec with Matchers {
  it("should merge ordered streams") {
    val left = fs2.Stream(("a", 1), ("c", 3), ("d", 5))
    val right = fs2.Stream(("b", 2), ("c", 4), ("e", 6))
    val order: Order[(String, Int)] = Order.by(_._1)
    val semigroup: Semigroup[(String, Int)] = (a, b) => (a._1, a._2 + b._2)

    val expected = List(("a", 1), ("b", 2), ("c", 7), ("d", 5), ("e", 6))
    val actual = mergeOrdered(left, right, order, semigroup).toList

    actual shouldBe expected
  }
}
