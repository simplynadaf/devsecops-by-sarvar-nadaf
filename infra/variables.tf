variable "region" {
  description = "AWS region for the whole platform"
  type        = string
  default     = "ap-south-1"
}

variable "name" {
  description = "Name prefix for every resource"
  type        = string
  default     = "devsecops"
}

variable "kubernetes_version" {
  description = "EKS Kubernetes version (standard support)"
  type        = string
  default     = "1.37"
}

variable "admin_cidrs" {
  description = "Who may reach the EKS API from the internet: our Jenkins server only"
  type        = list(string)
  default     = ["3.7.2.220/32"]
}
