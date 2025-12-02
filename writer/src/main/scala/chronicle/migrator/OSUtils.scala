package chronicle.migrator

import cats.effect.*
import cats.effect.implicits.*
import cats.syntax.all.*
import org.apache.commons.text.StringEscapeUtils
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.Path

final case class CommandResult(
  exitCode: ExitCode,
  stdout: String,
  stderr: String
)

// Taken from: https://alexn.org/blog/2022/10/03/execute-shell-commands-in-java-scala-kotlin/#scala
object OSUtils {
  def executeCommand[F[_]: Async](executable: Path, args: String*): F[CommandResult] =
    Async[F]
      .blocking {
        val commandArgs = executable.toAbsolutePath.toString +: args
        Runtime.getRuntime.exec(commandArgs.toArray)
      }
      // A `bracket` works like `try-with-resources` or `try-finally`
      .bracket { proc =>
        // These aren't "interruptible", what actually interrupts them
        // is proc.destroy(); and due to how they are used, it's better
        // to not declare them as interruptible, as to not mislead:
        val collectStdout = Async[F].blocking {
          new String(proc.getInputStream.readAllBytes(), UTF_8)
        }
        val collectStderr = Async[F].blocking {
          new String(proc.getErrorStream.readAllBytes(), UTF_8)
        }
        // This is actually cancellable via thread interruption
        val awaitReturnCode = Async[F].interruptible {
          proc.waitFor()
        }
        for {
          // Starts jobs asynchronously
          stdoutFiber <- collectStdout.start
          stderrFiber <- collectStderr.start
          // Waits for process to complete
          code <- awaitReturnCode
          // Reads output
          stdout <- stdoutFiber.joinWithNever
          stderr <- stderrFiber.joinWithNever
        } yield {
          CommandResult(ExitCode(code), stdout, stderr)
        }
      } { proc =>
        Async[F].blocking {
          proc.destroy()
        }
      }

  def executeShellCommand[F[_]: Async](command: String, args: String*): F[CommandResult] =
    executeCommand[F](
      Path.of("/bin/sh"),
      "-c",
      (command +: args).map(StringEscapeUtils.escapeXSI).mkString(" ")
    )
}
