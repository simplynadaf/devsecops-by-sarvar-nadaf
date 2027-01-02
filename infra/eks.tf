# EKS: AWS runs the Kubernetes control plane, we run 2 worker nodes in the private subnets
module "eks" {
  source  = "terraform-aws-modules/eks/aws"
  version = "21.31.0"

  name               = "${var.name}-eks"
  kubernetes_version = var.kubernetes_version

  # the Kubernetes API is private: reachable only inside our VPC, nothing on the internet can knock on it
  endpoint_public_access  = false
  endpoint_private_access = true

  # Jenkins builds the cluster but does not get into it. Only the jump box role is cluster admin
  enable_cluster_creator_admin_permissions = false
  access_entries = {
    jumpbox = {
      principal_arn = aws_iam_role.jumpbox.arn
      policy_associations = {
        admin = {
          policy_arn   = "arn:aws:eks::aws:cluster-access-policy/AmazonEKSClusterAdminPolicy"
          access_scope = { type = "cluster" }
        }
      }
    }
  }

  # the private API accepts kubectl (HTTPS) from the jump box only
  security_group_additional_rules = {
    jumpbox_https = {
      description              = "kubectl from the jump box"
      from_port                = 443
      to_port                  = 443
      source_security_group_id = aws_security_group.jumpbox.id
    }
  }

  # IRSA: pods get their own IAM role instead of the node's (used in part 14)
  enable_irsa = true

  addons = {
    coredns                = {}
    kube-proxy             = {}
    eks-pod-identity-agent = { before_compute = true }
    vpc-cni                = { before_compute = true }
  }

  vpc_id     = module.vpc.vpc_id
  subnet_ids = module.vpc.private_subnets

  eks_managed_node_groups = {
    default = {
      # the role name starts with our prefix, so our Terraform policy may manage it
      iam_role_name = "${var.name}-eks-node"

      # spot: spare EC2 capacity at up to ~75% off. AWS can take a node back with a 2 minute warning,
      # EKS drains it and starts a new one. Two instance types, so spot capacity is easier to find
      ami_type       = "AL2023_x86_64_STANDARD"
      capacity_type  = "SPOT"
      instance_types = ["t3a.medium", "t3.medium"]

      min_size     = 2
      max_size     = 3
      desired_size = 2
    }
  }
}
