resource "aws_ecr_repository" "chronicle-repo" {
  count = terraform.workspace == "production" ? 1 : 0 // only run on production workspace

  name = "drip/chronicle"

  tags = {
    Name      = "drip/chronicle"
    temporary = "false"
  }
}

data "aws_ecr_repository" "chronicle-repo" {
  name = "drip/chronicle"
}

output "ecr_repo" {
  value = data.aws_ecr_repository.chronicle-repo.repository_url
}
