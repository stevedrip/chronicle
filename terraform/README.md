# Terraform

Each stage's `main.tf` file describes its purpose. One primary rule is that higher order manifests are allowed to access the remote state of lower order manifests, but the reverse is not allowed.

## Deploying

TL;DR:

```bash
cd terraform/1-data/ && make planfile.staging && make deploy-staging
```

Go into the directory for the deploy you want to make and run `make` as above.

For `3-code`, it should almost always be run through CI. It must have the docker container built and pushed first, which is accomplished through the top level push.
