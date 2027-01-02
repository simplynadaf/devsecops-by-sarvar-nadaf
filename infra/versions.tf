# Pinned versions: the same plan today and in a year
terraform {
  required_version = "~> 1.17.0"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "6.75.0"
    }
  }

  # State lives in S3, not on a laptop. use_lockfile = S3 native locking (no DynamoDB table needed)
  backend "s3" {
    bucket       = "devsecops-by-sarvar-tfstate"
    key          = "platform/terraform.tfstate"
    region       = "ap-south-1"
    encrypt      = true
    use_lockfile = true
  }
}

provider "aws" {
  region = var.region

  # every resource gets these tags, so the bill shows what belongs to the course
  default_tags {
    tags = {
      Project   = "devsecops-by-sarvar-nadaf"
      ManagedBy = "terraform"
    }
  }
}
