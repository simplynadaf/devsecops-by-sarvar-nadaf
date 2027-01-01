# The jump box: a small Linux server inside the VPC where we run kubectl and troubleshoot.
# No public IP, no SSH, no open port: we connect with Session Manager from the AWS console.
resource "aws_security_group" "jumpbox" {
  name        = "${var.name}-jumpbox"
  description = "Jump box: no inbound at all, Session Manager needs none"
  vpc_id      = module.vpc.vpc_id
}

resource "aws_vpc_security_group_egress_rule" "jumpbox_https_out" {
  security_group_id = aws_security_group.jumpbox.id
  description       = "HTTPS out: Session Manager, the private EKS API, package downloads"
  ip_protocol       = "tcp"
  from_port         = 443
  to_port           = 443
  cidr_ipv4         = "0.0.0.0/0"
}

resource "aws_iam_role" "jumpbox" {
  name = "${var.name}-jumpbox"
  assume_role_policy = jsonencode({
    Version   = "2012-10-17"
    Statement = [{ Effect = "Allow", Action = "sts:AssumeRole", Principal = { Service = "ec2.amazonaws.com" } }]
  })
}

resource "aws_iam_role_policy_attachment" "jumpbox_ssm" {
  role       = aws_iam_role.jumpbox.name
  policy_arn = "arn:aws:iam::aws:policy/AmazonSSMManagedInstanceCore"
}

# enough AWS access to write a kubeconfig; what it may do inside Kubernetes comes from the EKS access entry
resource "aws_iam_role_policy" "jumpbox_eks" {
  name = "describe-our-cluster"
  role = aws_iam_role.jumpbox.id
  policy = jsonencode({
    Version   = "2012-10-17"
    Statement = [{ Effect = "Allow", Action = "eks:DescribeCluster", Resource = module.eks.cluster_arn }]
  })
}

resource "aws_iam_instance_profile" "jumpbox" {
  name = "${var.name}-jumpbox"
  role = aws_iam_role.jumpbox.name
}

resource "aws_instance" "jumpbox" {
  ami                    = data.aws_ssm_parameter.al2023.value
  instance_type          = "t3.micro"
  subnet_id              = module.vpc.private_subnets[1]
  vpc_security_group_ids = [aws_security_group.jumpbox.id]
  iam_instance_profile   = aws_iam_instance_profile.jumpbox.name
  monitoring             = true
  ebs_optimized          = true

  # kubectl, pinned and checked against its checksum, like every tool in this course
  user_data = <<-EOT
    #!/bin/bash
    set -euo pipefail
    cd /tmp
    curl -fsSLO --retry 10 --retry-all-errors --retry-delay 10 https://dl.k8s.io/release/v1.37.4/bin/linux/amd64/kubectl
    curl -fsSLO --retry 10 --retry-all-errors --retry-delay 10 https://dl.k8s.io/release/v1.37.4/bin/linux/amd64/kubectl.sha256
    echo "$(cat kubectl.sha256)  kubectl" | sha256sum -c -
    install -m 755 kubectl /usr/local/bin/kubectl
  EOT

  metadata_options {
    http_tokens   = "required" # IMDSv2 only
    http_endpoint = "enabled"
  }

  root_block_device {
    volume_type = "gp3"
    volume_size = 20
    encrypted   = true
  }

  tags = { Name = "${var.name}-jumpbox" }

  # the downloads above go out through the NAT gateway: wait until the whole network exists
  depends_on = [module.vpc]

  lifecycle {
    ignore_changes = [ami]
  }
}
