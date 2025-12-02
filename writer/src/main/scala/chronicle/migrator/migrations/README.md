# Migrations

Database migrations are integrated into the application with a thin wrapper around flyway.

## Convention

Migration versions should be named with a timestamp to avoid conflicts, ie.

```
$ date +%Y%m%d%H%M%S
20230614115154
```

Becomes:

```
chronicle/writer/src/main/scala/chronicle/migrator/migrations/V20230614115154__create_recent_activity_table.scala
```

With class name:

```
V20230614115154__create_recent_activity_table
```

## Local

To run migrations for your test database, run:

```
> sbt "project writer" "Test / runMain chronicle.migrator.Migrate validate-and-migrate"
```

To run migrations for your development database, run:

```
> sbt "project writer" "runMain chronicle.migrator.Migrate validate-and-migrate"
```

## Remote

Use `sshto` from the `foundation-tools` project to get a shell on a docker container, ie:

```sh
$ sshto -e production -s chronicle-writer
```

Then run the migrations:

```
$ java -cp app.jar chronicle.migrator.Migrate validate-and-migrate
```

Use the "info" subcommand to get more information about running migrations:

```
$ java -cp app.jar chronicle.migrator.Migrate info
```
