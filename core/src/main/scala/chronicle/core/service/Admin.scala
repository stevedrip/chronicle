package chronicle.core.service

import cats.effect.Sync
import cats.syntax.all.*
import io.chrisdavenport.epimetheus.CollectorRegistry
import org.http4s.{HttpRoutes, Response, Status}
import org.http4s.dsl.Http4sDsl

class Admin[F[_]: Sync](registry: CollectorRegistry[F]) {
  object dsl extends Http4sDsl[F]
  import dsl.*

  val routes: HttpRoutes[F] = HttpRoutes.of[F] {
    case GET -> Root / "status" =>
      Ok("ok response")
    case GET -> Root / "metrics" =>
      registry.write004.map(Response[F](Status.Ok).withEntity(_))
  }
}
