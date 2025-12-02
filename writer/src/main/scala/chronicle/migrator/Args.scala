package chronicle.migrator

import fly4s.core.data.*

case class Args(
  action: Option[Action] = None,
  targetVersion: MigrationVersion = MigrationVersion.latest,
  rest: List[String] = List.empty[String]
)

object Args {
  def parse(args: List[String], acc: Args = Args()): Args = args match {
    case "--target-version" :: targetVersion :: rest =>
      parse(rest, acc.copy(targetVersion = MigrationVersion(targetVersion)))
    case arg :: rest => parse(rest, acc.copy(rest = acc.rest :+ arg)) // accumulate arg in rest
    case Nil =>
      val rest = acc.rest
      acc.copy(
        action = Action.fromString(rest.headOption),
        rest = rest.drop(1)
      )
  }
}

enum Action {
  case Baseline extends Action
  case Clean extends Action
  case Info extends Action
  case Migrate extends Action
  case Repair extends Action
  case Undo extends Action
  case Validate extends Action
  case ValidateAndMigrate extends Action
  case SchemaDump extends Action
  case Help extends Action
}

object Action {
  def fromString(maybeActionString: Option[String]): Option[Action] =
    maybeActionString.flatMap(actionStr =>
      actionStr match {
        case "baseline" => Some(Action.Baseline)
        case "clean" => Some(Action.Clean)
        case "info" => Some(Action.Info)
        case "migrate" => Some(Action.Migrate)
        case "repair" => Some(Action.Repair)
        case "undo" => Some(Action.Undo)
        case "validate" => Some(Action.Validate)
        case "validate-and-migrate" => Some(Action.ValidateAndMigrate)
        case "schema-dump" => Some(Action.SchemaDump)
        case "help" => Some(Action.Help)
        case _ => None
      }
    )

  def toString(action: Action): String = action match {
    case Baseline => "baseline"
    case Clean => "clean"
    case Info => "info"
    case Migrate => "migrate"
    case Repair => "repair"
    case Undo => "undo"
    case Validate => "validate"
    case ValidateAndMigrate => "validate-and-migrate"
    case SchemaDump => "schema-dump"
    case Help => "help"
  }
}
