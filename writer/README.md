# Writer

To run the writer locally, you will also need localstack running via `docker-compose up` in the repo's root directory.

And have AWS_HOST=localhost and AWS_PORT=4566 via your `.env` file.

If you don't have a traditionally configured `~/.aws/config`, then you might also
need to export a dummy AWS_ACCESS_KEY_ID and AWS_SECRET_ACCESS_KEY.

Then you can run the following:

```
aws --endpoint-url=http://localhost:4566 kinesis list-streams
aws --endpoint-url=http://localhost:4566 kinesis create-stream --stream-name chronicle-development-stream --shard-count 2
aws --endpoint-url=http://localhost:4566 kinesis put-record --stream-name chronicle-development-stream --data d29ybGQ= --partition-key test
```

Next start the server:

```
> sbt "project writer" run
```

If presented with:

```
Multiple main classes detected. Select one to run:
 [1] chronicle.writer.Main
 [2] chronicle.migrator.Migrate
```

Press 1 to run the main writer process.

This produces `Hello, world.`, where `d29ybGQ=` is base64 encoded.

You can also verify that the healthcheck returns a 200 with:

```
> curl -v localhost:8080/status
```
