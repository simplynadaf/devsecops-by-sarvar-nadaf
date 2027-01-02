# 🏗️ Terraform and Checkov: the platform as code, scanned before it exists

> Part 13 of **DevSecOps by Sarvar Nadaf**. Until now we worked on the app: build it, test it, scan it, sign it. Today we build the platform it will run on, all in **Terraform**: our own VPC, a **private EKS cluster on spot nodes**, a Postgres database server, and a small **jump box** we get into with **Session Manager**, the way companies do it. **Checkov** scans every change in the pipeline, before anything exists in AWS. And when its built-in rules miss an open database, we write our own rule.

| | |
|---|---|
| ⏱️ Time | about 60 minutes (the platform takes about 11 minutes to create and 11 to destroy; in the video I pause the recording for those waits) |
| 💰 Cost | while the platform runs, about **$0.20 per hour** in ap-south-1: EKS control plane $0.10, one NAT gateway $0.056, two spot nodes about $0.01 each, the jump box and the database server (t3.micro) $0.0112 each. Plus Jenkins (t3.medium, $0.0448) and the tools server (t3.large, $0.0896) while they run. We destroy everything at the end |
| 🎯 Result | eighteen stages: the seventeen from part 12 plus **Checkov IaC Scan** right after Hadolint. The platform code in [`infra/`](../infra/), applied, proved, used from the jump box, and destroyed |
| 🧰 Needs | the state from [part 12](../12-cosign/README.md): main build #14, seventeen green stages, release 1.0.14 signed on Docker Hub. A Docker Hub login, because we make a fresh token again |
| 🎬 Video | in the [course playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA), direct link added on release day |
| ✍️ Article | on [Dev.to](https://dev.to/sarvar_04), link added on release day |
| 🌐 Course page | [devsecops.sarvarnadaf.com/parts/terraform-and-checkov](https://devsecops.sarvarnadaf.com/parts/terraform-and-checkov/) |

**Measured in the recorded run (2 Jan 2027):** Terraform v1.17.3, checked against its SHA-256. AWS provider 6.75.0, VPC module v6.9.0 and EKS module v21.31.0, both pinned by commit. Kubernetes 1.37. Checkov 3.4.20, pinned by image digest. `terraform plan`: **71 to add**. Branch build #1: red, **12 failed checks** (368 passed). After the fixes: 0 failed, 14 skipped, each with a reason. With Postgres opened to the internet on purpose: still 0 failed, until our own rule `CKV2_DEVSECOPS_1` caught it (1 failed). Build #2 red on our rule, build #3 green. The pull request: one GitHub check failed for a real reason (network ranges looked like personal data), fixed, both pull request builds green, squash merged. Main build #15, right after part 12's #14: eighteen stages green, Checkov IaC Scan 22 s, release 1.0.15 pushed to Docker Hub and signed. `terraform apply`: **71 created**. From the jump box: 2 nodes Ready on v1.37.4, both **SPOT**, every system pod Running. `terraform destroy`: **71 destroyed**.

---

## 📸 Proof from the recording

Every screenshot in this lesson is a frame from the real recorded run, nothing staged.

| | |
|---|---|
| ![12 failed](screenshots/36-twelve-failed-checks.png)<br><sub>First build: Checkov finds 12 problems before anything exists</sub> | ![Still 0 failed](screenshots/47-break-still-0-failed.png)<br><sub>Postgres open to the internet, and the built-in rules say 0 failed</sub> |
| ![Our rule](screenshots/50-rule-1-failed.png)<br><sub>Our own rule catches it</sub> | ![71 created](screenshots/63-apply-71-created.png)<br><sub>The reviewed code, applied: 71 resources</sub> |
| ![No public API](screenshots/64-no-public-api.png)<br><sub>Proof: no public Kubernetes API</sub> | ![Spot nodes](screenshots/70-kubectl-nodes-spot.png)<br><sub>From the jump box: 2 nodes Ready, both spot</sub> |

---

## 📁 What's in this folder

| File | What it is |
|---|---|
| [`../infra/`](../infra/) | the platform code: `versions.tf`, `variables.tf`, `vpc.tf`, `eks.tf`, `database.tf`, `jumpbox.tf`, `outputs.tf` |
| [`../infra/iam/devsecops-terraform-policy.json`](../infra/iam/devsecops-terraform-policy.json) | the least-privilege IAM policy for the role Terraform runs as |
| [`../infra/checkov-policies/no-world-ingress.yaml`](../infra/checkov-policies/no-world-ingress.yaml) | our own Checkov rule |
| [`code/checkov-stage.groovy`](code/checkov-stage.groovy) | the Checkov IaC Scan stage, pasted after Hadolint |
| [`code/Jenkinsfile`](code/Jenkinsfile) | the full Jenkinsfile after this part, eighteen stages |
| [`screenshots/`](screenshots/) | 74 screenshots from the recorded run, one per step |

🎬 Watch the video, then follow the steps below. Every command is here, in the same order as on screen.

---

## 🧠 The words you need first

| Word | What it means |
|---|---|
| **Infrastructure as code (IaC)** | the servers, network and cluster written as files in Git. Reviewed in a pull request, scanned, and rebuilt the same way every time |
| **Terraform** | the tool that reads those files, works out what must change (**plan**), and makes AWS match (**apply**) |
| **State** | Terraform's record of what it created. Ours lives in S3, with **native locking**, so two runs can never change the platform at the same time |
| **Module** | a ready-made block of Terraform. We use the official community modules for the VPC and EKS, **pinned by commit** |
| **EKS** | AWS runs the Kubernetes control plane for us; we run the worker **nodes** |
| **Spot instance** | spare EC2 capacity at a big discount. AWS can take it back with a two-minute warning, so it fits nodes that Kubernetes can replace |
| **Jump box** | a small server inside the private network, used to reach private things (here, the private Kubernetes API) and to troubleshoot |
| **Session Manager** | opens a shell on a server through AWS itself: no SSH key, no public IP, no open inbound port, and every session is logged |
| **Access entry** | the EKS way to say which IAM role may do what inside the cluster |
| **Checkov** | an open-source scanner for infrastructure code. Hundreds of built-in checks, plus our own rules |

---

## 🏛️ What we build

```
VPC 10.20.0.0/16, two zones
├── public subnets   : NAT gateway (and later, load balancers)
└── private subnets  : no public IPs
    ├── EKS 1.37, private API only, secrets encrypted with KMS, every control plane log kept a year
    │   └── 2 nodes, SPOT (t3a.medium or t3.medium)
    ├── Postgres server (t3.micro): port 5432 from the EKS nodes only, IMDSv2, encrypted disk
    └── jump box (t3.micro): no inbound at all, Session Manager + kubectl, the only cluster admin
```

**Who can do what:**
- **Jenkins** (through its IAM role) can create and destroy the platform, but it is **not** given access inside the cluster.
- **The jump box role** is the only cluster admin (an EKS access entry). On the AWS side it can only describe our cluster.
- **Nobody** reaches the Kubernetes API from the internet, because there is no public endpoint.

---

## 1. Where we left off

Main build #14 from part 12: seventeen stages, all green. Build, scan, push to Docker Hub, sign, verify.

![Where we left off](screenshots/01-where-we-left-off.png)

On Docker Hub, release `1.0.14`, signed with Cosign last time.

![Last part's signed release](screenshots/02-docker-hub-last-part-signed-release.png)

### A fresh Docker Hub token

Main builds again at the end of this part and pushes to Docker Hub. I deleted last part's token after that recording, so we make a new one. In Docker Hub: **Account settings** > **Personal access tokens** > **Generate new token**. Description `jenkins-devsecops-course`, expiration **30 days**, access **Read & Write**.

![Token settings](screenshots/03-docker-hub-token-30-days-read-write.png)

Docker Hub shows the token only once.

![Token shown once](screenshots/04-docker-hub-token-shown-once.png)

> 🔐 You saw my token in the video. I deleted it right after the recording. Make your own, and never share yours.

In Jenkins: **Manage Jenkins** > **Credentials** > **System** > **Global credentials** > **Add Credentials**, kind **Username with password**, username `sarvar04` (use yours), password = the token, ID `dockerhub`. The old, dead credential was removed first.

![Stored in Jenkins](screenshots/05-jenkins-credential-dockerhub.png)

## 2. A least-privilege policy for Terraform (console)

IAM, Policies, Create policy, JSON. Paste [`infra/iam/devsecops-terraform-policy.json`](../infra/iam/devsecops-terraform-policy.json) and name it `DevSecOpsTerraform`.

What it allows, and why:
- **Network and EKS** (`ec2:*`, `eks:*`): that is what we build.
- **IAM only on `devsecops-*`** roles, policies and instance profiles. Terraform cannot touch any other role in the account, and it cannot edit its own role, because that role is not named `devsecops-*`.
- **One state bucket**, and only the `platform/` folder in it. There is no account number in the file.

| | |
|---|---|
| ![Network + EKS](screenshots/06-iam-policy-network-eks.png) | ![Only devsecops roles](screenshots/07-iam-policy-only-devsecops-roles.png) |

## 3. A role for the Jenkins server

IAM, Roles, Create role: trusted entity **AWS service**, use case **EC2**, attach only `DevSecOpsTerraform`, name it `jenkins-server-terraform`.

| | |
|---|---|
| ![EC2 service](screenshots/09-role-aws-service-ec2.png) | ![Only our policy](screenshots/10-role-only-our-policy.png) |

Then EC2, select `jenkins-server`, Actions, Security, **Modify IAM role**, pick `jenkins-server-terraform`, Update.

![Role attached](screenshots/11-role-attached.png)

## 4. An S3 bucket for the state

S3, Create bucket: `devsecops-by-sarvar-tfstate` (bucket names are global, so pick your own). Keep **Block all public access** on, turn **Bucket Versioning** on, and keep the default encryption.

| | |
|---|---|
| ![Versioning on](screenshots/12-s3-versioning-on.png) | ![Encrypted](screenshots/13-s3-encrypted.png) |

## 5. Install Terraform on the Jenkins server, checksum first

Connect to the Jenkins server (EC2, select it, Connect, EC2 Instance Connect), then:

```bash
curl -fsSLO https://releases.hashicorp.com/terraform/1.17.3/terraform_1.17.3_linux_amd64.zip
curl -fsSLO https://releases.hashicorp.com/terraform/1.17.3/terraform_1.17.3_SHA256SUMS
grep linux_amd64 terraform_1.17.3_SHA256SUMS | sha256sum -c -
unzip -oq terraform_1.17.3_linux_amd64.zip terraform && sudo install -m 755 terraform /usr/local/bin/ && rm terraform terraform_1.17.3_*
terraform version | head -1
```

Then check that the server uses the new role. No access keys anywhere:

```bash
aws sts get-caller-identity --region ap-south-1 --query Arn --output text | cut -d: -f6
```

| | |
|---|---|
| ![Checksum OK](screenshots/14-terraform-checksum-ok.png) | ![The role](screenshots/15-terraform-uses-the-role.png) |

## 6. Pull main, start a branch

```bash
cd devsecops-by-sarvar-nadaf
git switch main && git pull
git switch -c feat/terraform
mkdir -p infra/iam && cd infra
```

## 7. The platform code

Write the files in [`infra/`](../infra/). The first version is the straightforward one you would write from the module docs. Checkov will have opinions about it in a minute. The important lines:

**`versions.tf`**: Terraform and the AWS provider pinned, state in S3 with `use_lockfile = true` (S3 native locking, no DynamoDB table), and default tags on everything.

**`vpc.tf`**: two zones, public and private subnets, and **one NAT gateway** to save money (production uses one per zone).

**`eks.tf`**:
```hcl
endpoint_public_access  = false   # the API is private
endpoint_private_access = true
enable_cluster_creator_admin_permissions = false   # Jenkins builds it, but does not get in
access_entries = { jumpbox = { principal_arn = aws_iam_role.jumpbox.arn, ... AmazonEKSClusterAdminPolicy } }
security_group_additional_rules = { jumpbox_https = { from_port = 443, to_port = 443, source_security_group_id = aws_security_group.jumpbox.id } }
enable_irsa = true
...
capacity_type  = "SPOT"
instance_types = ["t3a.medium", "t3.medium"]   # two types: more spot pools, fewer interruptions
```

**`database.tf`**: a t3.micro Postgres server in a private subnet. Port 5432 is allowed **only from the EKS nodes' security group**, IMDSv2 only, and an encrypted disk.

**`jumpbox.tf`**: a t3.micro in a private subnet with **no public IP, no SSH key and no inbound rule**. Its role has `AmazonSSMManagedInstanceCore` (for Session Manager) plus `eks:DescribeCluster` on our cluster only. At boot it installs kubectl v1.37.4, checked against its SHA-256. `depends_on = [module.vpc]` makes it wait for the NAT gateway route, because the download goes out through it.

| | |
|---|---|
| ![API private](screenshots/20-eks-api-private.png) | ![Only the jump box](screenshots/21-only-jumpbox-admin.png) |
| ![Spot](screenshots/23-spot-nodes.png) | ![No public IP](screenshots/26-jumpbox-no-public-ip-no-ssh.png) |

And `infra/.gitignore` keeps state files and `.terraform/` out of Git.

## 8. init, validate, plan

```bash
cd ~/devsecops-by-sarvar-nadaf/infra && terraform init
terraform fmt -check && terraform validate
terraform plan
```

`Plan: 71 to add`, and nothing is created yet. A plan only reads.

![Plan 71](screenshots/31-terraform-plan-71.png)

## 9. The Checkov IaC Scan stage

In the Jenkinsfile, paste [`code/checkov-stage.groovy`](code/checkov-stage.groovy) right after **Hadolint Dockerfile Lint**. Notes on the stage:
- The image is pinned by version **and** digest.
- `--download-external-modules true` means Checkov also reads the modules we use, not only our own files.
- `--external-checks-dir` loads our own rules.
- The JUnit report puts every check in Jenkins as a test result.

```bash
grep -c "stage('" Jenkinsfile    # 18
```

![Stage after Hadolint](screenshots/32-checkov-stage-after-hadolint.png)

## 10. Push, and the first build: red on 12 findings

```bash
git add -A && git status --short
git commit -m "infra: VPC, EKS and the database server in Terraform, scanned by Checkov"
git push -u origin feat/terraform
```

Build #1 stops at Checkov IaC Scan: **12 failed checks**, before anything exists in AWS.

| | |
|---|---|
| ![Red](screenshots/35-build-red-checkov.png) | ![12 failed](screenshots/36-twelve-failed-checks.png) |

| Finding | What we did |
|---|---|
| CKV_TF_1 on `vpc` and `eks`: module source not pinned by commit | **fixed**: `source = "git::...?ref=<commit>"`. A tag can be moved, a commit cannot |
| CKV_TF_1 on `module.eks.kms` | **skip with reason**: that module is inside the EKS module, pinned by its maintainers; we pin the EKS module itself |
| CKV_AWS_394: the zones came from a data source whose result can change | **fixed**: two fixed zones, so the network never grows by itself |
| CKV_AWS_37: not every control plane log type | **fixed**: all five log types |
| CKV_AWS_338: logs kept less than a year | **fixed**: 365 days (and the KMS key deletion window set to 7 days while we were there) |
| CKV2_AWS_12: default security group may allow traffic | **skip with reason**: the module adopts it and removes every rule. We prove it after apply |
| CKV_AWS_58: secrets encryption | **skip with reason**: module v21 encrypts secrets with KMS by default. We prove it after apply |
| CKV_AWS_339: unsupported Kubernetes version | **skip with reason**: false positive, Checkov 3.4.20 knows EKS versions up to 1.35 and AWS supports 1.37 |
| CKV2_AWS_5 (x3): security group not attached | **skip with reason**: false positive, the node groups attach them through the launch template, and the unused ones are never created |

A skip is written in the code, next to the resource, so it is reviewed in the pull request like any other line:

```hcl
#checkov:skip=CKV_AWS_58:False positive. Module v21 encrypts Kubernetes secrets with its own KMS key by default. We prove it on the live cluster after apply.
```

![Skips with reasons](screenshots/43-fix-skips-with-reasons.png)

## 11. Run Checkov yourself before you push

```bash
sudo docker run --rm --user "$(id -u):$(id -g)" -e HOME=/tmp -v "$PWD:/src" -w /src \
  bridgecrew/checkov:3.4.20@sha256:1c5f618d66e66483f015ece1beded362239ab77ac9de6841a3c89c44b2dadfb3 \
  -d infra --framework terraform --download-external-modules true \
  --external-checks-dir infra/checkov-policies --compact --quiet
```

`0 failed, 14 skipped`, each with its reason.

![0 failed](screenshots/45-local-checkov-0-failed.png)

## 12. Break it: Postgres open to the whole internet

The classic shortcut: "quick access from home". Add this to `database.tf`:

```hcl
resource "aws_vpc_security_group_ingress_rule" "postgres_from_home" {
  security_group_id = aws_security_group.database.id
  description       = "Quick access from home"
  ip_protocol       = "tcp"
  from_port         = 5432
  to_port           = 5432
  cidr_ipv4         = "0.0.0.0/0"
}
```

Run Checkov again: **still 0 failed**. The built-in rules check some well-known ports (22, 3389, 80 and so on), but not 5432.

![Still 0 failed](screenshots/47-break-still-0-failed.png)

## 13. Our own rule

[`infra/checkov-policies/no-world-ingress.yaml`](../infra/checkov-policies/no-world-ingress.yaml) says that no security group may accept traffic from `0.0.0.0/0` or `::/0`, on **any** port. Run Checkov again and you get **1 failed**, `CKV2_DEVSECOPS_1`, pointing at the exact resource.

| | |
|---|---|
| ![Our rule](screenshots/48-our-own-rule.png) | ![1 failed](screenshots/50-rule-1-failed.png) |

Push it, and branch build #2 goes red on our rule. The open database is stopped before it exists.

![Red on our rule](screenshots/52-build-red-on-our-rule.png)

## 14. Remove the open rule

Delete the `postgres_from_home` block, then commit and push. If you ever need the database, you reach it from inside the VPC: the jump box. Build #3 is green, eighteen stages, and Checkov shows up as a test report.

| | |
|---|---|
| ![Green](screenshots/53-build-green-18-stages.png) | ![Test report](screenshots/54-checkov-test-report.png) |

## 15. The pull request, and a real CI failure

Open the pull request. One GitHub check fails: **No IPs, emails or home paths**. It has flagged our network ranges (`10.20.0.0/16`, and `0.0.0.0/0` in the outbound rules and in our rule). Those are infrastructure code, not personal data. The check is right to be strict; it just didn't know about CIDRs yet. We fix it in `.github/workflows/ci.yml`:

```yaml
# network ranges (CIDRs like 10.20.0.0/16) in infra code are not personal data: skip them too
... | grep -vE 'version "[0-9.]+"|git@github\.com|([0-9]{1,3}\.){3}[0-9]{1,3}/[0-9]{1,2}' ; then
```

A plain IP address (four numbers with dots, no slash) is still caught. Only a range with a `/` is skipped.

| | |
|---|---|
| ![Check failed](screenshots/56-ci-check-failed.png) | ![Network ranges](screenshots/57-ci-network-ranges.png) |

Push, the checks go green (both pull request builds in Jenkins were green), and we squash merge. Main build #15 runs all eighteen stages green, right after part 12's #14.

![Main green](screenshots/60-main-green.png)

## 16. terraform apply

From main, the reviewed code only:

```bash
cd ~/devsecops-by-sarvar-nadaf && git switch main && git pull
git branch -D feat/terraform
cd infra && terraform init -input=false
terraform plan -input=false
terraform apply      # type yes
```

About 11 minutes, most of it the EKS control plane. **71 added.** In the video I pause the recording for this wait.

![71 created](screenshots/63-apply-71-created.png)

## 17. Prove it on the live platform

Those skips said "we prove it after apply", so here is the proof, run from the Jenkins server:

```bash
aws eks describe-cluster --region ap-south-1 --name devsecops-eks \
  --query 'cluster.resourcesVpcConfig.[endpointPublicAccess,endpointPrivateAccess]' --output text
# False  True   -> no public API

aws eks describe-cluster --region ap-south-1 --name devsecops-eks \
  --query 'cluster.encryptionConfig[0].resources' --output text
# secrets       -> Kubernetes secrets are encrypted with KMS

aws ec2 describe-security-groups --region ap-south-1 --filters Name=group-name,Values=default \
  Name=vpc-id,Values=$(aws ec2 describe-vpcs --region ap-south-1 --filters Name=tag:Name,Values=devsecops-vpc --query 'Vpcs[0].VpcId' --output text) \
  --query 'SecurityGroups[0].[length(IpPermissions),length(IpPermissionsEgress)]' --output text
# 0  0          -> the default security group has no rules
```

| | | |
|---|---|---|
| ![No public API](screenshots/64-no-public-api.png) | ![Secrets](screenshots/65-secrets-encrypted.png) | ![Default SG](screenshots/66-default-sg-no-rules.png) |

In the console: the EKS cluster is **Active** on Kubernetes 1.37, and EC2 shows the jump box and the database server, both with private IPs only.

| | |
|---|---|
| ![EKS](screenshots/67-eks-console-active-137.png) | ![EC2](screenshots/68-ec2-jumpbox-database.png) |

## 18. Into the cluster through the jump box

This is how teams do it. Nobody runs kubectl from a laptop against a public API. Instead:

1. EC2, select **devsecops-jumpbox**, **Connect**.
2. Pick the **Session Manager** tab. There's no key to pick and no port to open.
3. **Connect**. You get a shell in the browser, as `ssm-user`. Type `bash`.

![Session Manager](screenshots/69-session-manager-no-keys.png)

```bash
aws eks update-kubeconfig --region ap-south-1 --name devsecops-eks
kubectl get nodes -L eks.amazonaws.com/capacityType
kubectl get pods -n kube-system
```

2 nodes, Ready, v1.37.4, both **SPOT**. Every system pod is Running. When something breaks in a later part, this is where we troubleshoot.

| | |
|---|---|
| ![Nodes](screenshots/70-kubectl-nodes-spot.png) | ![Pods](screenshots/71-kubectl-pods-running.png) |

## 19. terraform destroy

Back on the Jenkins server:

```bash
cd ~/devsecops-by-sarvar-nadaf/infra && terraform destroy     # type yes
```

Everything goes, in reverse order. About 11 minutes: **71 destroyed**. The state file stays in S3 (versioned), ready for the next `apply`.

![71 destroyed](screenshots/73-destroy-71.png)

## 20. Stop both servers

EC2, filter on **running**, select `jenkins-server` and the tools server, Instance state, **Stop instance**.

![Stopped](screenshots/74-servers-stopped.png)

---

## 🛠️ Troubleshooting

| Problem | Fix |
|---|---|
| `AccessDenied` on the state file | the role may only use `platform/*` in the bucket. Check the `key` in `versions.tf` |
| kubectl `i/o timeout` from the Jenkins server or a laptop | expected: the API is private. Use the jump box |
| kubectl `the server has asked for the client to provide credentials` | only the jump box role has an access entry. Run kubectl on the jump box |
| The jump box has no `kubectl` | the boot script downloads it through the NAT gateway. `sudo tail /var/log/cloud-init-output.log` shows why. Our code waits for the network (`depends_on = [module.vpc]`) and retries the download |
| The Session Manager tab says the instance is not connected | wait a minute after apply. The agent needs HTTPS out (port 443) through the NAT gateway |
| Spot nodes replaced | normal for spot. The node group brings a new node, and that is why we allow two instance types |
| `Error acquiring the state lock` after an interrupted run | make sure no other run is active, then `terraform force-unlock <ID>` with the ID from the error |
| Checkov `CKV_AWS_339` on a new EKS version | false positive on Checkov 3.4.20. Keep the skip with its reason until Checkov knows the version |

---

## ➡️ Next

[Part 14: Secrets](../README.md): no passwords in Git, no long-lived keys anywhere. AWS Secrets Manager, External Secrets in the cluster, IRSA, and GitHub OIDC.
