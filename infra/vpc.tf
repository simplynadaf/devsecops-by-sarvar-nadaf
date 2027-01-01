locals {
  # two fixed zones: the network never grows by itself when AWS adds a zone
  azs      = ["${var.region}a", "${var.region}b"]
  vpc_cidr = "10.20.0.0/16"
}

# Our own network: public subnets for the load balancers and the NAT gateway,
# private subnets for the nodes and the database. Nothing private gets a public IP.
module "vpc" {
  #checkov:skip=CKV2_AWS_12:False positive. The module adopts the default security group and removes every rule. We prove it on the live VPC after apply.
  # pinned to the commit of tag v6.9.0: a tag can be moved, a commit cannot
  source = "git::https://github.com/terraform-aws-modules/terraform-aws-vpc.git?ref=de96717ffa9ef9315ea14687055c0d53f85db5c6"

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
