# EKS: AWS runs the Kubernetes control plane, we run 2 worker nodes in the private subnets
module "eks" {
  # Checkov findings we accept, each with its reason (reviewed in the pull request like any code):
  #checkov:skip=CKV_AWS_39:The API is public but only our Jenkins server IP may reach it (admin_cidrs). A private endpoint needs a VPN, later.
  #checkov:skip=CKV_AWS_339:False positive. Checkov 3.4.20 knows EKS versions up to 1.35; AWS lists 1.37 in standard support.
  #checkov:skip=CKV_AWS_58:False positive. Module v21 encrypts Kubernetes secrets with its own KMS key by default. We prove it on the live cluster after apply.
  #checkov:skip=CKV_TF_1:The KMS module inside the EKS module is pinned by its maintainers; we pin the EKS module itself by commit.
  #checkov:skip=CKV2_AWS_5:False positive. The node security groups are attached through the launch template, the unused one is never created.
  # pinned to the commit of tag v21.31.0
  source = "git::https://github.com/terraform-aws-modules/terraform-aws-eks.git?ref=f057d60777dce405957db9afe9a22cac1783a365"

  name               = "${var.name}-eks"
  kubernetes_version = var.kubernetes_version

  # the API is reachable from the internet only from our Jenkins server
  endpoint_public_access       = true
  endpoint_public_access_cidrs = var.admin_cidrs

  # whoever runs terraform apply (the Jenkins server role) becomes cluster admin
  enable_cluster_creator_admin_permissions = true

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

      ami_type       = "AL2023_x86_64_STANDARD"
      instance_types = ["t3.medium"]

      min_size     = 2
      max_size     = 3
      desired_size = 2
    }
  }
}
