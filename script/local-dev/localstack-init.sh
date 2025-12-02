#!/usr/bin/env bash

# create kinesis stream
aws --endpoint-url=http://localhost:4566 kinesis create-stream --stream-name chronicle-development-stream --shard-count  2

# create S3 bucket
aws --endpoint-url=http://localhost:4566 s3api create-bucket --bucket chronicle-development-bucket