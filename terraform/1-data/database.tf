
locals {
  name    = "chronicle-${terraform.workspace}-db"
  db_user = "chronicle_user"
  class   = "db"
  vpc_id  = "SECRET"
  cidr    = "SECRET"
  port    = 5432
}

resource "aws_security_group" "database" {
  name        = "${local.name}-sg"
  vpc_id      = local.vpc_id
  description = "Allows traffic to the ${local.name} database"

  lifecycle {
    create_before_destroy = true
  }

  tags = {
    "Name" = "${local.name}-sg"
  }
}

resource "aws_vpc_security_group_ingress_rule" "database" {
  security_group_id = aws_security_group.database.id

  cidr_ipv4   = local.cidr
  from_port   = local.port
  ip_protocol = "tcp"
  to_port     = local.port
}

resource "aws_vpc_security_group_egress_rule" "database" {
  security_group_id = aws_security_group.database.id

  from_port   = 0
  to_port     = 0
  ip_protocol = "tcp"
  cidr_ipv4   = "0.0.0.0/0"
}

data "aws_ssm_parameter" "db-password" {
  name = "/chronicle/${terraform.workspace}/db/root-password"
}

module "db-primary" {
  source = "terraform-aws-modules/rds/aws"

  identifier = local.name

  # All available versions: https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/CHAP_PostgreSQL.html#PostgreSQL.Concepts
  engine               = "postgres"
  engine_version       = "15.3"
  family               = "postgres15" # DB parameter group
  major_engine_version = "15"         # DB option group
  instance_class       = "db.t4g.micro"

  tags = {
    Name = "chronicle-${terraform.workspace}-db-primary"
    role = "primary"
  }

  allocated_storage     = 20
  max_allocated_storage = 100
  storage_encrypted     = true

  # NOTE: Do NOT use 'user' as the value for 'username' as it throws:
  # "Error creating DB Instance: InvalidParameterValue: MasterUsername
  # user cannot be used as it is a reserved word used by the engine"
  db_name  = "chronicle_${terraform.workspace}"
  username = local.db_user
  password = data.aws_ssm_parameter.db-password.value
  port     = local.port

  multi_az = true

  create_db_subnet_group = true
  subnet_ids             = data.terraform_remote_state.ecs.outputs.subnets

  vpc_security_group_ids = [aws_security_group.database.id]

  maintenance_window = "Mon:00:00-Mon:03:00"
  backup_window      = "03:00-06:00"

  backup_retention_period = 0
  skip_final_snapshot     = true
  deletion_protection     = true

  performance_insights_enabled          = true
  performance_insights_retention_period = 7

  parameters = [
    {
      name  = "autovacuum"
      value = 1
    },
    {
      name  = "client_encoding"
      value = "utf8"
    }
  ]

  db_option_group_tags = {
    "Sensitive" = "low"
  }
  db_parameter_group_tags = {
    "Sensitive" = "low"
  }
}

# TODO
#module "db-replica" {
#  ...
#  # Source database. For cross-region use db_instance_arn
#  replicate_source_db    = module.db-primary.db_instance_id
#}

# https://registry.terraform.io/modules/terraform-aws-modules/rds/aws/latest#outputs

output "pghost-primary" {
  value = module.db-primary.db_instance_address
}

# TODO
#output "pghost-replica" {
#  value = "module.db-replica.db_instance_address"
#}

output "pgport" {
  value = module.db-primary.db_instance_port
}

output "pgdatabase" {
  value = module.db-primary.db_instance_name
}

output "pguser" {
  value     = module.db-primary.db_instance_username
  sensitive = true
}

output "pgpassword" {
  #value = data.aws_ssm_parameter.db-password.value
  value     = module.db-primary.db_instance_password
  sensitive = true
}
