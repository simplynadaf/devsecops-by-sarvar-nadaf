data "aws_availability_zones" "available" {
  state = "available"
}

locals {
  azs      = slice(data.aws_availability_zones.available.names, 0, 2)
  vpc_cidr = "10.20.0.0/16"
}

# Our own network: public subnets for the load balancers and the NAT gateway,
# private subnets for the nodes and the database. Nothing private gets a public IP.
module "vpc" {
  source  = "terraform-aws-modules/vpc/aws"
  version = "6.9.0"

  name = "${var.name}-vpc"
  cidr = local.vpc_cidr
  azs  = local.azs

  public_subnets  = ["10.20.0.0/24", "10.20.1.0/24"]
  private_subnets = ["10.20.10.0/24", "10.20.11.0/24"]

  # one NAT gateway to save money; production uses one per AZ
  enable_nat_gateway = true
  single_nat_gateway = true

  # tags the AWS Load Balancer Controller looks for (used from part 16)
  public_subnet_tags  = { "kubernetes.io/role/elb" = 1 }
  private_subnet_tags = { "kubernetes.io/role/internal-elb" = 1 }
}
