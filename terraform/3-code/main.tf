# This is for anything that changes as a result of changing code. ECS task definitions and lambdas are the most common examples.
# This should usually be deployed by CI.

terraform {
  required_version = "= 1.3.1"

  backend "s3" {
    bucket         = "drip-bucket"
    region         = "us-east-1"
    dynamodb_table = "terraform"
    key            = "terraform-drip-bucket-chronicle-code.tfstate"
  }

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "= 4.67.0"
    }
  }
}

provider "aws" {
  region = "us-east-1"

  default_tags {
    tags = {
      env          = terraform.workspace
      app          = "chronicle"
      team         = "platform"
      managed_with = "terraform"
    }
  }
}

variable "region" {
  default = "us-east-1"
}

data "terraform_remote_state" "ecs" {
  backend = "s3"

  config = {
    bucket = "drip-bucket"
    region = "us-east-1"
    key    = "env:/${terraform.workspace}/terraform-drip-bucket.tfstate"
  }
}

data "terraform_remote_state" "infrastructure" {
  backend = "s3"

  config = {
    bucket = "drip-bucket"
    region = "us-east-1"
    key    = "env:/${terraform.workspace}/terraform-drip-bucket-chronicle-infrastructure.tfstate"
  }
}

data "terraform_remote_state" "data" {
  backend = "s3"

  config = {
    bucket = "drip-bucket"
    region = "us-east-1"
    key    = "env:/${terraform.workspace}/terraform-drip-bucket-chronicle-data.tfstate"
  }
}

variable "app_version" {
  description = "Version of the application to deploy"
}

locals {
  host = "chronicle.internal.${data.terraform_remote_state.ecs.outputs.domain}"
}

module "chronicle_reader" {
  source = "SECRET"

  region = data.terraform_remote_state.ecs.outputs.region
  //task_role = data.terraform_remote_state.infrastructure.outputs.chronicle_reader_task_role_arn
  task_role = data.terraform_remote_state.ecs.outputs.default_ecs_task_role
  cluster   = data.terraform_remote_state.ecs.outputs.cluster
  vpc_id    = data.terraform_remote_state.ecs.outputs.vpc

  name           = "chronicle-reader-${terraform.workspace}"
  image          = data.terraform_remote_state.infrastructure.outputs.ecr_repo
  image_version  = "reader-${var.app_version}"
  container_port = "8080"
  repo           = false
  health_check   = "wget -O /dev/null --quiet http://localhost:8080/status || exit 1"

  port_mappings = jsonencode(
    [
      {
        "containerPort" : 8080,
        "hostPort" : 0
      }
  ])

  # Defaults to 2, but we need to manually bump up to avoid issues.
  desired_count = 2

  wait_for_steady_state = true

  lb_listener_arn         = data.terraform_remote_state.ecs.outputs.internal_https_lb
  lb_routing_domains      = [local.host]
  lb_healthcheck_path     = "/status"
  lb_deregistration_delay = 60

  env_vars = [
    { "name" : "AWS_REGION", "value" : var.region },
    { "name" : "WORKSPACE", "value" : terraform.workspace },
    { "name" : "PGHOST", "value" : data.terraform_remote_state.data.outputs.pghost-primary },
    { "name" : "PGPORT", "value" : data.terraform_remote_state.data.outputs.pgport },
    { "name" : "PGDATABASE", "value" : data.terraform_remote_state.data.outputs.pgdatabase },
    { "name" : "PGUSER", "value" : data.terraform_remote_state.data.outputs.pguser },
    { "name" : "PGPASSWORD", "value" : data.terraform_remote_state.data.outputs.pgpassword },
    { "name" : "APP_ROLE", "value" : "reader" },
    { "name" : "LOGBACK_APPENDER", "value" : "json" },
  ]

  labels = jsonencode({
    "PROMETHEUS_EXPORTER_PORT" : "8080"
  })

  log_retention = 5

  skip_setting_tags = true
}

module "chronicle_writer" {
  source = "SECRET"

  region    = data.terraform_remote_state.ecs.outputs.region
  task_role = data.terraform_remote_state.infrastructure.outputs.chronicle_writer_task_role_arn
  cluster   = data.terraform_remote_state.ecs.outputs.cluster
  vpc_id    = data.terraform_remote_state.ecs.outputs.vpc

  name           = "chronicle-writer-${terraform.workspace}"
  image          = data.terraform_remote_state.infrastructure.outputs.ecr_repo
  image_version  = "writer-${var.app_version}"
  container_port = "8080"
  repo           = false
  health_check   = "wget -O /dev/null --quiet http://localhost:8080/status || exit 1"

  port_mappings = jsonencode(
    [
      {
        "containerPort" : 8080,
        "hostPort" : 0
      }
  ])

  # Defaults to 2, but we need to manually bump up to avoid issues.
  desired_count = 2

  wait_for_steady_state = true

  lb_listener_arn         = data.terraform_remote_state.ecs.outputs.internal_https_lb
  lb_routing_domains      = [local.host]
  lb_healthcheck_path     = "/status"
  lb_deregistration_delay = 60

  env_vars = [
    { "name" : "AWS_REGION", "value" : var.region },
    { "name" : "ENV", "value" : terraform.workspace },
    { "name" : "PGHOST", "value" : data.terraform_remote_state.data.outputs.pghost-primary },
    { "name" : "PGPORT", "value" : data.terraform_remote_state.data.outputs.pgport },
    { "name" : "PGDATABASE", "value" : data.terraform_remote_state.data.outputs.pgdatabase },
    { "name" : "PGUSER", "value" : data.terraform_remote_state.data.outputs.pguser },
    { "name" : "PGPASSWORD", "value" : data.terraform_remote_state.data.outputs.pgpassword },
    { "name" : "APP_ROLE", "value" : "writer" },
    { "name" : "LOGBACK_APPENDER", "value" : "json" },
  ]

  labels = jsonencode({
    "PROMETHEUS_EXPORTER_PORT" : "8080"
  })

  log_retention = 5

  skip_setting_tags = true
}
