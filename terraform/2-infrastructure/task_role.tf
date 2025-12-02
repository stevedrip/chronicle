data "aws_kinesis_stream" "primary_stream" {
  name = "chronicle-${terraform.workspace}-stream"
}

//data "aws_iam_policy_document" "chronicle_reader_task_role_policy" {
//}

data "aws_iam_policy_document" "chronicle_writer_task_role_policy" {
  statement {
    actions = [
      "kinesis:DescribeStream",
      "kinesis:DescribeStreamSummary",
      "kinesis:Get*",
      "kinesis:ListShards",
      "kinesis:ListTagsForStream"
    ]
    resources = [
      data.aws_kinesis_stream.primary_stream.arn
    ]
  }

  statement {
    actions   = ["kinesis:ListStreams"]
    resources = ["*"]
  }

  statement {
    actions   = ["cloudwatch:PutMetricData"]
    resources = ["*"]
  }

  statement {
    actions = [
      "dynamodb:CreateTable",
      "dynamodb:PutItem",
      "dynamodb:DescribeTable",
      "dynamodb:DeleteItem",
      "dynamodb:GetItem",
      "dynamodb:Scan",
      "dynamodb:Query",
      "dynamodb:UpdateItem"
    ]
    resources = [
      "arn:aws:dynamodb:us-east-1:${data.aws_caller_identity.current.account_id}:table/chronicle-writer-${terraform.workspace}"
    ]
  }
}

data "aws_iam_policy_document" "task_role_assume_role_policy" {
  statement {
    actions = ["sts:AssumeRole"]
    principals {
      type        = "Service"
      identifiers = ["ecs-tasks.amazonaws.com"]
    }
  }
}

//resource "aws_iam_role" "chronicle_reader_task_role" {
//  name               = "chronicle-reader-${terraform.workspace}-task"
//  path               = "/ecs/"
//  assume_role_policy = data.aws_iam_policy_document.task_role_assume_role_policy.json
//}

resource "aws_iam_role" "chronicle_writer_task_role" {
  name               = "chronicle-writer-${terraform.workspace}-task"
  path               = "/ecs/"
  assume_role_policy = data.aws_iam_policy_document.task_role_assume_role_policy.json
}

//resource "aws_iam_role_policy" "chronicle_reader_ecs" {
//  name        = "drip-bucket-${terraform.workspace}-chronicle-reader"
//  role        = aws_iam_role.chronicle_reader_task_role.id
//  policy      = data.aws_iam_policy_document.chronicle_reader_task_role_policy.json
//}

resource "aws_iam_role_policy" "chronicle_writer_ecs" {
  name   = "drip-bucket-${terraform.workspace}-chronicle-writer"
  role   = aws_iam_role.chronicle_writer_task_role.id
  policy = data.aws_iam_policy_document.chronicle_writer_task_role_policy.json
}

//resource "aws_iam_role_policy_attachment" "chronicle_reader_task_role_attach_policy" {
//  role       = aws_iam_role.chronicle_reader_task_role.name
//  policy_arn = data.terraform_remote_state.ecs.outputs.default_ecs_task_policy
//}

resource "aws_iam_role_policy_attachment" "chronicle_writer_task_role_attach_policy" {
  role       = aws_iam_role.chronicle_writer_task_role.name
  policy_arn = data.terraform_remote_state.ecs.outputs.default_ecs_task_policy
}

//output "chronicle_reader_task_role_arn" {
//  value = aws_iam_role.chronicle_reader_task_role.arn
//}

output "chronicle_writer_task_role_arn" {
  value = aws_iam_role.chronicle_writer_task_role.arn
}
