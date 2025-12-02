# Benchmark

To run benchmarks, run the following from sbt in the benchmarks project:
```
Jmh / run -t 1 -f 1 -wi 5 -i 5 -o output.txt .*Bench.*
```

Breaking down this command, we are running 1 thread, 1 fork, 5 warm-up iterations, and 5 iterations on tests with _Bench_ in their name, and outputting the human-readable results to `output.txt`.

More details on jmh and tips on benchmarking can be found here:
https://github.com/ktoso/sbt-jmh
