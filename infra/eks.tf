# EKS: AWS runs the Kubernetes control plane, we run 2 worker nodes in the private subnets
module "eks" {
  # Checkov findings we accept, each with its reason (reviewed in the pull request like any code):
  #checkov:skip=CKV_AWS_339:False positive. Checkov 3.4.20 knows EKS versions up to 1.35; AWS lists 1.37 in standard support.
  #checkov:skip=CKV_AWS_58:False positive. Module v21 encrypts Kubernetes secrets with its own KMS key by default. We prove it on the live cluster after apply.
  #checkov:skip=CKV_TF_1:The KMS module inside the EKS module is pinned by its maintainers; we pin the EKS module itself by commit.
  #checkov:skip=CKV2_AWS_5:False positive. The node security groups are attached through the launch template, the unused one is never created.
  # pinned to the commit of tag v21.31.0
  source = "git::https://github.com/terraform-aws-modules/terraform-aws-eks.git?ref=f057d60777dce405957db9afe9a22cac1783a365"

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

  # every control plane log type goes to CloudWatch, kept for a year (who did what, and when)
  enabled_log_types                      = ["api", "audit", "authenticator", "controllerManager", "scheduler"]
  cloudwatch_log_group_retention_in_days = 365

  # the key that encrypts Kubernetes secrets: removed 7 days after a destroy (the shortest AWS allows)
  kms_key_deletion_window_in_days = 7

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
