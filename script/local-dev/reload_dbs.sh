#!/usr/bin/env bash

cd "$( cd "$( dirname "${BASH_SOURCE[0]}" )/../.." && pwd )" || exit 1

for env in development test; do
  dropdb chronicle_$env
  createdb chronicle_$env
  psql chronicle_$env < writer/structure.sql
done
