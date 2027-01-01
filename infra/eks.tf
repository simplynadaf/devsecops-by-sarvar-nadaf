# EKS: AWS runs the Kubernetes control plane, we run 2 worker nodes in the private subnets
module "eks" {
  source  = "terraform-aws-modules/eks/aws"
  version = "21.31.0"

  name               = "${var.name}-eks"
  kubernetes_version = var.kubernetes_version

  # the API is reachable from the internet only from our Jenkins server
  endpoint_public_access       = true
  endpoint_public_access_cidrs = var.admin_cidrs

  # whoever runs terraform apply (the Jenkins server role) becomes cluster admin
  enable_cluster_creator_admin_permissions = true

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
