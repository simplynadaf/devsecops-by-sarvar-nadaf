# 🧭 Course intro and a safe AWS setup

> Part 00 of **DevSecOps by Sarvar Nadaf**. Before we touch any tool: the whole pipeline we are building, in one picture, the course website, what it really costs, and an AWS account made safe with a root MFA check and a $10 budget alert. This is the starting point for the other 29 parts.

| | |
|---|---|
| ⏱️ Time | about 15 minutes |
| 💰 Cost | $0. Nothing runs yet. AWS Budgets alerts like the one we create are free |
| 🎯 Result | you know the plan, the site and the rules for your bill, and your AWS account has root MFA and a $10 monthly budget with email alerts |
| 🧰 Needs | an AWS account and an email address you can open right now (AWS sends a confirmation link) |
| 🎬 Video | [▶️ Watch part 00 on YouTube](https://youtu.be/uqAq9QpGdjE) |
| 📺 Playlist | [DevSecOps Zero to Hero on AWS](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA), every part in order |
| ✍️ Article | [Read it on Dev.to](https://dev.to/aws-builders/devsecops-full-course-on-aws-the-plan-the-tools-and-a-safe-budget-1c6p) |
| 🌐 Course page | [devsecops.sarvarnadaf.com/parts/course-intro-and-aws-setup](https://devsecops.sarvarnadaf.com/parts/course-intro-and-aws-setup/) |

> 💡 The plan can change as we go: testing, tool availability and compatibility decide. If a tool is swapped or the order moves, I say so on camera and update the site.

---

## 📁 What's in this folder

| File | What it is |
|---|---|
| `README.md` | this lesson: the plan, the cost rules and the AWS safety steps. No code yet, the first code comes in [part 1](../01-jenkins-on-aws/README.md) |

🎬 [Watch the video](https://youtu.be/uqAq9QpGdjE), then follow the steps below.

---

## 🧠 The words you need first

| Word | What it means |
|---|---|
| **DevSecOps** | DevOps with security built into every step, instead of bolted on at the end |
| **Shift left** | run every check as early as it can, automatically, on every commit. A leaked key caught at commit takes a minute to fix; found in production it is an incident |
| **Pipeline** | the automatic path every commit takes: checks, tests, build, scans, deploy. Ours is Jenkins, with 14 stages by the end |
| **Gate** | a pipeline step that can stop the build: a found secret, a failed quality gate, a critical vulnerability, an unsigned image |
| **Root user** | the email login that owns the AWS account. Protect it with MFA and never use it for daily work |
| **MFA** | multi-factor authentication: a code from your phone on top of the password |
| **AWS Budgets** | sends you an email when your spend, or the forecast, goes past an amount you set |

---

## 1. The whole pipeline, one piece at a time

One commit goes in, and every stage runs on it, from a secret scan to a canary release in prod. Each piece gets its own part:

| Module | What we build |
|---|---|
| **CI foundations** | Jenkins on an EC2 server in Mumbai, a private GitHub repo with a webhook, Gitleaks stops leaked secrets |
| **Build and code quality** | Maven builds and versions every build, JUnit and Mockito tests with JaCoCo coverage, SonarQube's quality gate, Semgrep for security bugs in our code, OWASP Dependency-Check for our libraries, Nexus keeps every tested jar |
| **Containers and supply chain** | Hadolint and a non-root Docker image, Trivy scans it and only a clean image goes to Docker Hub, Cosign signs it |
| **Platform and environments** | Terraform builds the network, an EKS cluster and a database server, Checkov scans that code first, secrets in AWS Secrets Manager, Helm deploys to dev, preprod and prod |
| **Testing a running app** | Playwright clicks through the site, k6 sends a crowd of users, OWASP ZAP attacks it |
| **Guard rails and runtime security** | Kyverno lets only signed images run, Falco alerts on Telegram, Kubescape and Prowler score the cluster and the AWS account |
| **Production and GitOps** | Argo CD changes prod only through Git, Argo Rollouts canary releases, Prometheus, Grafana and Loki, Flyway database changes, DefectDojo collects every finding |
| **Capstone** | the full pipeline end to end, then teardown to $0 and the site moves to S3 and CloudFront |

30 parts, 38 tools, all open source. The full list is in the [course README](../README.md#-the-curriculum).

## 2. The course website

Everything lives on [devsecops.sarvarnadaf.com](https://devsecops.sarvarnadaf.com):

- **Home:** the 14 stages every commit goes through, the 38 tools, and dev, preprod and prod.
- **Curriculum:** every part in pipeline order. Hit **Mark done** when you finish one; progress is saved in your browser, no account needed. Filter by recorded, next, or not done.
- **Part pages:** the goal, what you learn, what we break on purpose, the tools, links to the video, article and lesson, and what the part costs to run.
- **Tools:** all 38, filtered by stage. Each tool page has what it does, why it matters, the gate we set, a working config and the errors you will meet.
- **Pipeline and Environments:** all 14 stages in five groups, and what changes between dev, preprod and prod.
- **About:** who it is for, what you need, and the five rules we follow in every part.

## 3. What it costs, and the rules for your bill

- New AWS accounts get $100 in credits at sign up and can earn up to $100 more. The free plan ends after 6 months, or when the credits run out. Some services are not on it, so for the EKS parts you may need the paid plan; remaining credits carry over.
- Most parts run one or two small servers for a few cents an hour.
- The EKS parts cost more, around half a dollar an hour. We create the cluster only when a part needs it and delete it right after. Left running, that is about $10 a day.
- The rules: use the sizes I use, stop everything when you finish a part, skip what a part does not need, and check your own bill. Prices change.

## 4. AWS safety check: root MFA

1. Sign in to the AWS console, open **IAM**, and look at the **Dashboard**.
2. Under **Security recommendations**, you want **Root user has MFA**. If yours does not say that, stop here and turn on MFA for the root user first.
3. For daily work use an IAM user or IAM Identity Center, with MFA too. Never the root user.

> 🔐 Never share your account ID, username, keys or passwords. In the videos I blur only those.

## 5. A $10 monthly budget with email alerts

1. Open **Billing and Cost Management**, then **Budgets**, then **Create budget**.
2. Keep **Use a template**, pick **Monthly cost budget**.
3. Name: `devsecops-course-monthly`. Amount: `10` (USD).
4. Email recipients: your own email.
5. Read the note: you get an email when the **actual** spend reaches **85%**, when it reaches **100%**, and when the **forecast** says you will go over **100%**.
6. **Create budget.**
7. Open the verification email from AWS and confirm it. No confirmation, no alerts, and the link expires ([AWS docs](https://docs.aws.amazon.com/cost-management/latest/userguide/budgets-email-recipients.html)).

## 6. Do and don't

**Do:** keep the budget alert on, stop servers the moment you finish a part, use the instance sizes from the lessons, and stay in one region, Mumbai (`ap-south-1`), so nothing hides somewhere else.

**Elastic IP:** use one when you stop and start the same server across parts. The IP stays the same, so webhooks and URLs keep working. Every public IPv4 address costs $0.005 per hour, even when idle, so release it when you are done with the course.

**Don't:** leave EKS or a NAT gateway running overnight, use the root user for daily work, share your keys, passwords or account ID, or follow me blindly. Check your bill every week.

---

## 🛠️ Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| The budget exists but no alert email ever arrives | The recipient email was never confirmed | Open the AWS verification email and confirm it; create the subscriber again if the link expired |
| IAM dashboard shows "Add MFA for root user" | Root MFA is off | Turn it on before anything else |
| Costs show up in another region | A resource was created outside `ap-south-1` | Switch the console to each region in Billing's cost breakdown, delete what you did not mean to run |

---

## ➡️ Next

[Part 1: Jenkins on AWS with user data](../01-jenkins-on-aws/README.md) ([▶️ video](https://youtu.be/GKTMiUWnqIE) · [✍️ article](https://dev.to/aws-builders/install-jenkins-on-ec2-amazon-linux-2023-with-user-data-4ie5)). We launch our first server and Jenkins installs itself while it boots.

All code is in this repo, and every step is in the Dev.to article. Links are in the video description. Questions? Comment on the video.
