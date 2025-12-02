package chronicle.benchmark.example

import java.util.concurrent.TimeUnit

import org.openjdk.jmh.annotations._

@BenchmarkMode(Array(Mode.AverageTime))
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@State(Scope.Thread)
class ExampleBench {
  var count: Int = _

  @Setup
  def setup(): Unit = {
    count = 3
  }

  @Benchmark
  def countdown(): Unit = {
    while (count > 0) {
      Thread.sleep(1)
      count -= 1
    }
  }
}
