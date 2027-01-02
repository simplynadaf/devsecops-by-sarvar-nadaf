output "cluster_name" {
  value = module.eks.cluster_name
}

output "configure_kubectl" {
  description = "Run this on the jump box to point kubectl at the cluster"
  value       = "aws eks update-kubeconfig --region ${var.region} --name ${module.eks.cluster_name}"
}

output "database_private_ip" {
  value = aws_instance.database.private_ip
}

output "jumpbox_instance_id" {
  description = "Connect with Session Manager: EC2, select devsecops-jumpbox, Connect"
  value       = aws_instance.jumpbox.id
}
