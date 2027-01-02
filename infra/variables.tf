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
