#!/bin/bash
# =============================================================================
# EC2 user data: installs Jenkins on Amazon Linux 2023.
#
# Paste this whole file into "Advanced details > User data" when you launch the
# EC2 instance. It runs once, as root, on the first boot. Takes about 3-5 minutes.
#
# Check progress on the server:   sudo tail -f /var/log/jenkins-install.log
# Get the first admin password:   sudo cat /var/lib/jenkins/secrets/initialAdminPassword
# =============================================================================
set -euo pipefail
exec > >(tee -a /var/log/jenkins-install.log) 2>&1
echo "== Jenkins install started: $(date -u) =="

# 1. Patch the OS and install Java 21 (Amazon Corretto) and Git.
dnf -y upgrade --refresh
dnf -y install java-21-amazon-corretto-headless git fontconfig

# 2. Add the official Jenkins LTS (stable) package repository.
curl -fsSL -o /etc/yum.repos.d/jenkins.repo https://pkg.jenkins.io/redhat-stable/jenkins.repo

# 3. Install Jenkins, start it now, and start it on every boot.
dnf -y install jenkins
systemctl daemon-reload
systemctl enable --now jenkins

# 4. Wait until Jenkins answers on port 8080.
for _ in $(seq 1 60); do
  if curl -fs -o /dev/null http://localhost:8080/login; then break; fi
  sleep 5
done

echo "== Jenkins is up: $(date -u) =="
echo "Java:    $(java -version 2>&1 | head -1)"
echo "Jenkins: $(rpm -q jenkins)"
