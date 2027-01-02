# 🛠️ Jenkins on AWS with user data

> Part 1 of **DevSecOps by Sarvar Nadaf**. One script installs Java 21 and Jenkins LTS while an EC2 server boots. Then we break port 8080 on purpose and fix it.

| | |
|---|---|
| ⏱️ Time | about 20 minutes (plus about 7 minutes of plugin installs) |
| 💰 Cost | t3.medium in ap-south-1: $0.0448 per hour; stop the server when done |
| 🎯 Result | a Jenkins dashboard with your own admin user, on a stopped server you reuse in the next part |
| 🌍 Region | Asia Pacific (Mumbai), `ap-south-1` |
| 🧰 Needs | an AWS account with the $10 budget alert from [part 00](../00-course-intro/README.md). Nothing else, we start from zero |
| 🎬 Video | [▶️ Watch part 01 on YouTube](https://youtu.be/GKTMiUWnqIE) |
| 📺 Playlist | [DevSecOps Zero to Hero on AWS](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA), every part in order |
| ✍️ Article | [Read it on Dev.to](https://dev.to/aws-builders/install-jenkins-on-ec2-amazon-linux-2023-with-user-data-4ie5) |
| 🌐 Course page | [devsecops.sarvarnadaf.com/parts/jenkins-on-aws](https://devsecops.sarvarnadaf.com/parts/jenkins-on-aws/) |

**Measured in the recorded run:** Jenkins 2.580.3 LTS on Amazon Corretto 21.0.13, Amazon Linux 2023. Jenkins answered on port 8080 about 80 seconds after boot (cloud-init log). Suggested plugins took 401 seconds in the rehearsal run.

---

## 📸 Proof from the recording

Every screenshot in this lesson is a frame from the real recorded run, nothing staged.

| | |
|---|---|
| ![The whole install script goes into User data](screenshots/01-user-data.png)<br><sub>The whole install script goes into User data</sub> | ![Port 8080 times out, on purpose: only SSH is open](screenshots/03-timeout-on-purpose.png)<br><sub>Port 8080 times out, on purpose: only SSH is open</sub> |
| ![One inbound rule for 8080 fixes it](screenshots/04-inbound-rule-8080.png)<br><sub>One inbound rule for 8080 fixes it</sub> | ![Jenkins asks for its one-time password](screenshots/05-unlock-jenkins.png)<br><sub>Jenkins asks for its one-time password</sub> |
| ![Setup complete: Jenkins 2.580.3 LTS](screenshots/06-jenkins-ready.png)<br><sub>Setup complete: Jenkins 2.580.3 LTS</sub> | ![A clean dashboard, ready for pipelines](screenshots/07-jenkins-dashboard.png)<br><sub>A clean dashboard, ready for pipelines</sub> |

---

## 📁 What's in this folder

| File | What it is |
|---|---|
| [`code/install-jenkins.sh`](code/install-jenkins.sh) | the EC2 user data script: Java 21, Git and Jenkins LTS on Amazon Linux 2023 |
| [`screenshots/`](screenshots/) | screenshots from the recorded run |

🎬 [Watch the video](https://youtu.be/GKTMiUWnqIE), then follow the steps below. Every command is here, in the same order as on screen.

---

## 🧠 The words you need first

| Word | What it means |
|---|---|
| **EC2 instance** | a virtual server in AWS. We use a **t3.medium** (2 vCPU, 4 GiB), because Jenkins with plugins needs more than 1 GiB |
| **User data** | a script you paste when you launch the server. It runs once, as root, on the first boot, so the server installs its own software |
| **Security group** | the server's firewall. Nothing gets in unless an **inbound rule** allows that port |
| **Timeout vs refused** | a **timeout** means the packets were dropped on the way (firewall). **Connection refused** means they arrived but nothing listens on that port |
| **EC2 Instance Connect** | a terminal for the server right in the browser. No key file to download or lose |
| **Jenkins LTS** | the Long Term Support release of Jenkins: fewer, well tested updates. What companies run |

---

## 1. Read the script

```bash
git clone https://github.com/simplynadaf/devsecops-by-sarvar-nadaf.git
cd devsecops-by-sarvar-nadaf
cat 01-jenkins-on-aws/code/install-jenkins.sh
```

[`code/install-jenkins.sh`](code/install-jenkins.sh) does four things: patch the OS and install Java 21 and Git, add the official Jenkins LTS repo, install and start Jenkins, then wait until it answers on 8080. Everything it prints goes to `/var/log/jenkins-install.log`.

## 2. Launch the server (EC2 console)

1. Region: **Asia Pacific (Mumbai)**.
2. **Launch instance**, name `jenkins-server`, AMI **Amazon Linux 2023**, type **t3.medium** (the 1 GiB micro is too small for Jenkins with plugins).
3. Key pair: **Proceed without a key pair** (we use EC2 Instance Connect).
4. Network: keep **Allow SSH traffic from Anywhere**. Do not add 8080 yet.
5. **Advanced details, User data:** paste the whole script. **Launch instance.**

| | |
|---|---|
| ![User data with the script pasted](screenshots/01-user-data.png) | ![Only SSH is open](screenshots/02-only-ssh-open.png) |
| <sub>The script goes into User data.</sub> | <sub>Only SSH is open. Remember this.</sub> |

## 3. Break it on purpose

Open `http://<public-ip>:8080`. The page spins, then `ERR_CONNECTION_TIMED_OUT` (about 138 seconds in Chrome in our run).

A **timeout** means packets are dropped on the way (security group or network ACL). **Connection refused** would mean they arrived but nothing listens. Here the security group only allows SSH.

![Timed out on port 8080](screenshots/03-timeout-on-purpose.png)

## 4. Fix it

Instance, **Security** tab, the security group, **Edit inbound rules, Add rule**: Custom TCP, port `8080`, source Anywhere-IPv4. **Save rules.** Reload the page.

For a lesson that runs a few minutes this is fine; the setup wizard is locked behind a one-time password. For anything longer use **My IP**, and later in the course Jenkins moves behind HTTPS.

| | |
|---|---|
| ![Inbound rule for 8080](screenshots/04-inbound-rule-8080.png) | ![Unlock Jenkins](screenshots/05-unlock-jenkins.png) |
| <sub>One rule fixes it.</sub> | <sub>Jenkins asks for its one-time password.</sub> |

## 5. Unlock Jenkins

Instance, **Connect, EC2 Instance Connect, Connect**. In the browser terminal:

```bash
sudo tail -n 3 /var/log/jenkins-install.log
sudo cat /var/lib/jenkins/secrets/initialAdminPassword
```

Expected log tail:

```text
== Jenkins is up: <date> ==
Java:    openjdk version "21.0.13.1" 2026-11-17 LTS
Jenkins: jenkins-2.580.3-1.noarch
```

Paste the password, **Continue, Install suggested plugins**, create your admin user (save the password, you need it in the next part), keep the suggested URL, **Save and Finish, Start using Jenkins**.

| | |
|---|---|
| ![Jenkins is ready](screenshots/06-jenkins-ready.png) | ![Jenkins dashboard](screenshots/07-jenkins-dashboard.png) |
| <sub>Setup complete.</sub> | <sub>A clean dashboard, ready for pipelines.</sub> |

## 6. Stop the server

**Instance state, Stop instance, Stop.** No compute charges while stopped; the 8 GiB gp3 disk costs about $0.73 a month in ap-south-1 ($0.0912 per GB-month). Do not terminate it: the next part continues on this server.

---

## 🛠️ Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| `ERR_CONNECTION_TIMED_OUT` on 8080 | Security group does not allow 8080 | Add an inbound rule for TCP 8080 |
| `ERR_CONNECTION_REFUSED` on 8080 | Jenkins not started (yet) | `sudo systemctl status jenkins`, read `/var/log/jenkins-install.log` |
| `Permission denied` on `initialAdminPassword` | File owned by the jenkins user | `sudo cat ...` |
| Instance Connect fails | Port 22 not allowed | Allow SSH in the security group |
| Can't find the server | Wrong console region | Switch to Asia Pacific (Mumbai) |
| Jenkins warns its URL is wrong after a restart | Public IP changes on stop and start | Update it in Manage Jenkins, System, or use an Elastic IP |

## ➡️ Next

[Part 2: a private GitHub repo to Jenkins](../02-git-webhooks/README.md). GitHub App, Elastic IP, webhook and deploy key.

All code is in this repo, and every step is in the Dev.to article. Links are in the video description. Questions? Comment on the video.
