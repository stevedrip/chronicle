package chronicle.reader.codec

import cats.Applicative
import fs2.Stream
import io.circe.Encoder
import io.circe.syntax.EncoderOps
import org.http4s.{EntityEncoder, MediaType}
import org.http4s.headers.`Content-Type`

/**
  * https://gist.github.com/BalmungSan/2b2fe66f63ecfb9fa7333342bee02820
  */
object Http4sCodec {
  given streamAsJsonArrayEncoder[F[_], T](using
    F: Applicative[F],
    tEncoder: Encoder[T]
  ): EntityEncoder[F, Stream[F, T]] =
    EntityEncoder
      .streamEncoder[F, String]
      .contramap[Stream[F, T]](stream =>
        Stream.emit("[") ++ stream.map(t => t.asJson.noSpaces).intersperse(",") ++ Stream.emit("]")
      )
      .withContentType(`Content-Type`(MediaType.application.json))
}
