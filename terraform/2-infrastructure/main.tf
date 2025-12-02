# This is for any infrastructure that isn't changed by deploying code.

terraform {
  required_version = "= 1.3.1"

  backend "s3" {
    bucket         = "drip-bucket"
    region         = "us-east-1"
    dynamodb_table = "terraform"
    key            = "terraform-drip-bucket-chronicle-infrastructure.tfstate"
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

data "terraform_remote_state" "ecs" {
  backend = "s3"

  config = {
    bucket = "drip-bucket"
    region = "us-east-1"
    key    = "env:/${terraform.workspace}/terraform-drip-bucket.tfstate"
  }
}

data "aws_caller_identity" "current" {}

data "aws_s3_bucket" "selected" {
  bucket = "drip-build-artifacts"
}

# This should be unused. Specified to more easily share code in the Makefile.
variable "app_version" {
  default = ""
}
