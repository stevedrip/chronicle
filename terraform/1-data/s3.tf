resource "aws_kms_key" "chronicle-s3-key" {
  description = "This key is used to encrypt Chronicle bucket objects"
}

resource "aws_s3_bucket" "chronicle-bucket" {
  bucket = "chronicle-${terraform.workspace}-bucket"

  tags = {
    "Name" = "chronicle-${terraform.workspace}-s3-bucket"
  }
}

resource "aws_s3_bucket_server_side_encryption_configuration" "chronicle-bucket" {
  bucket = aws_s3_bucket.chronicle-bucket.id

  rule {
    apply_server_side_encryption_by_default {
      kms_master_key_id = aws_kms_key.chronicle-s3-key.arn
      sse_algorithm     = "aws:kms"
    }
  }
}

resource "aws_s3_bucket_lifecycle_configuration" "chronicle-bucket-lifecycle-config" {
  bucket = aws_s3_bucket.chronicle-bucket.bucket

  rule {
    id     = "Expire and Delete chronicle-bucket data"
    status = "Enabled"

    filter {
      prefix = ""
    }

    expiration {
      # 24 months
      days = 730
    }

    abort_incomplete_multipart_upload {
      days_after_initiation = 7
    }
  }
}