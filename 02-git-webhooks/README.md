# 🔔 A private GitHub repo to Jenkins: GitHub App, Elastic IP, webhook and deploy key

> Part 2 of **DevSecOps by Sarvar Nadaf**. Our repo is private now, like it is in every company. Jenkins gets in with a GitHub App (read only, one repo), GitHub tells Jenkins about every push with a webhook, and the server pushes code with a deploy key. Two things break on purpose: an anonymous scan of a private repo, and a webhook URL without its trailing slash.

| | |
|---|---|
| ⏱️ Time | about 25 minutes |
| 💰 Cost | t3.medium in ap-south-1: $0.0448 per hour, plus $0.005 per hour for the public IPv4 address (Elastic or not) |
| 🎯 Result | every branch and pull request of a private repo builds by itself, and main builds after each merge |
| 🧰 Needs | the stopped `jenkins-server` and the admin user from [part 1](../01-jenkins-on-aws/README.md), a GitHub account with a private copy of this repo |
| 🎬 Video | in the [course playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA), direct link added on release day |
| ✍️ Article | on [Dev.to](https://dev.to/sarvar_04), link added on release day |
| 🌐 Course page | [devsecops.sarvarnadaf.com/parts/git-and-webhooks](https://devsecops.sarvarnadaf.com/parts/git-and-webhooks/) |

**Measured in the recorded run:** Jenkins 2.580.3 LTS with the GitHub Branch Source plugin. Without a login the scan failed in seconds; with the GitHub App, Test Connection said `Success` and the rescan took about 2 seconds. The webhook ping got `405` without the trailing slash and `200` with it. The pushed branch showed up in Jenkins 16 seconds after `git push`.

> 🔐 In the video you see an IP, an App ID and a private key. I deleted or released all of them after recording, so they do not work. Create your own, and never share yours.

---

## 📸 Proof from the recording

Every screenshot in this lesson is a frame from the real recorded run, nothing staged.

| | |
|---|---|
| ![A private repo without a login: the scan fails](screenshots/09-anonymous-scan-fails.png)<br><sub>A private repo without a login: the scan fails</sub> | ![GitHub App credential: Test Connection says Success](screenshots/15-test-connection.png)<br><sub>GitHub App credential: Test Connection says Success</sub> |
| ![Webhook without the trailing slash: 405](screenshots/18-webhook-405.png)<br><sub>Webhook without the trailing slash: 405</sub> | ![With the trailing slash: 200](screenshots/19-webhook-200.png)<br><sub>With the trailing slash: 200</sub> |
| ![The pushed branch builds by itself, 16 s after git push](screenshots/22-branch-builds.png)<br><sub>The pushed branch builds by itself, 16 s after git push</sub> | ![After PR #1: one checkout on main](screenshots/25-one-checkout.png)<br><sub>After PR #1: one checkout on main</sub> |

---

## 📁 What's in this folder

| File | What it is |
|---|---|
| [`code/Jenkinsfile`](code/Jenkinsfile) | the full Jenkinsfile after this part (Checkout only, `skipDefaultCheckout()`) |
| [`screenshots/`](screenshots/) | screenshots from the recorded run, one per step |

🎬 Watch the video, then follow the steps below. Every command is here, in the same order as on screen.

---

## 🧠 The words you need first

| Word | What it means |
|---|---|
| **Webhook** | GitHub calls a URL on Jenkins the moment you push, so the build starts by itself. No polling |
| **GitHub App** | the enterprise way to connect Jenkins to GitHub: its own identity, only the permissions it needs, installed on one repo, short-lived tokens |
| **Multibranch Pipeline** | one Jenkins job that finds every branch and pull request and runs the `Jenkinsfile` in each |
| **Elastic IP** | a public IP that stays the same when you stop and start the server, so the webhook and Jenkins URL keep working |
| **Deploy key** | an SSH key that gives one server access to one repo, nothing else |
| **Squash merge** | all commits of a pull request become one clean commit on `main` |

---

## 1. Start the server and give it an Elastic IP

1. AWS console, **EC2**, region **Asia Pacific (Mumbai)** (top right). Wrong region is the most common reason people think their server is gone.
2. **Instances**, select `jenkins-server`, **Instance state, Start instance**. When it says Running, look at the public IP: it is a new one. AWS takes the address back on every stop.
3. Fix that for good: **Network & Security, Elastic IPs, Allocate Elastic IP address**, keep **Amazon's pool of IPv4 addresses**, **Allocate**.
4. **Actions, Associate Elastic IP address**, Resource type **Instance**, pick `jenkins-server`, **Associate**.

Same thing with the AWS CLI, if you prefer:

```bash
aws ec2 start-instances --region ap-south-1 --instance-ids <instance-id>
aws ec2 allocate-address --region ap-south-1 --domain vpc            # note the AllocationId
aws ec2 associate-address --region ap-south-1 --instance-id <instance-id> --allocation-id <allocation-id>
```

| | |
|---|---|
| ![A new public IP after the start](screenshots/02-new-public-ip.png) | ![Allocate an Elastic IP](screenshots/03-allocate-elastic-ip.png) |
| <sub>After a stop and start, the public IP is a new one.</sub> | <sub>Allocate from Amazon's pool, in Mumbai.</sub> |
| ![Associate it with the server](screenshots/04-associate-elastic-ip.png) | ![The Elastic IP on the instance](screenshots/05-elastic-ip-attached.png) |
| <sub>Associate it with `jenkins-server`.</sub> | <sub>Same address after every stop and start from now on.</sub> |

💰 Every public IPv4 address costs about half a cent an hour, Elastic or not. When you delete the server for good, **release** the Elastic IP too, or it keeps billing you.

## 2. Fix the Jenkins URL

Open `http://<elastic-ip>:8080` and log in with your admin user. Jenkins still remembers the address from part 1, and it puts that address in every link it sends to GitHub.

**Manage Jenkins, System, Jenkins URL:** `http://<elastic-ip>:8080/`, **Save**. With the Elastic IP this is the last time you touch it.

![Jenkins URL with the Elastic IP](screenshots/06-jenkins-url.png)

## 3. Install Pipeline: Stage View

**Manage Jenkins, Plugins, Available plugins**, search `Pipeline Stage View`, tick it, **Install**. It installs with its dependencies in seconds, no restart needed. It shows every stage of a build as a box with its time and status.

![Stage View installed](screenshots/07-stage-view-plugin.png)

## 4. A Multibranch Pipeline, and the first break: no login

1. **New Item**, name `devsecops`, **Multibranch Pipeline**, **OK**. It finds every branch and pull request and builds each one with the `Jenkinsfile` inside it. We keep this one pipeline for the whole course.
2. **Branch Sources, Add source, GitHub**, repository URL `https://github.com/<you>/devsecops-by-sarvar-nadaf`. Leave **Credentials** empty. **Save.**

The scan fails: `Invalid scan credentials when using anonymous access`. Jenkins knocked on GitHub with no login, and for a private repo GitHub answers as if the repo did not exist.

| | |
|---|---|
| ![New Item, Multibranch Pipeline](screenshots/08-multibranch-pipeline.png) | ![Anonymous scan of a private repo fails](screenshots/09-anonymous-scan-fails.png) |
| <sub>One Multibranch Pipeline for the whole course.</sub> | <sub>Break 1: a private repo with no login.</sub> |

**Public repo?** The anonymous scan works, but you only get 60 GitHub API calls an hour, and on a busy day builds sit and wait for the limit to reset. Give Jenkins a login either way.

## 5. Create a GitHub App (the enterprise way)

Never give a build server your personal token: if you leave the team the builds break, and the token can do everything you can. A GitHub App belongs to the account, gets only the access you pick, and can post build results on pull requests.

**GitHub, Settings, Developer settings, GitHub Apps, New GitHub App:**

| Field | Value |
|---|---|
| GitHub App name | anything unique, for example `jenkins-<you>` |
| Homepage URL | your repo URL |
| Webhook | **Active unticked** (we add the webhook on the repo itself in step 8) |
| Repository permissions | **Contents: Read-only**, **Pull requests: Read-only**, **Commit statuses: Read and write** (Metadata read-only is added for you) |
| Where can this GitHub App be installed? | **Only on this account** |

**Create GitHub App.** Note the **App ID**. Then **Private keys, Generate a private key**: a `.pem` file downloads.

| | |
|---|---|
| ![Webhook off on the app](screenshots/10-app-webhook-off.png) | ![Three permissions](screenshots/11-app-permissions.png) |
| <sub>No webhook on the app.</sub> | <sub>Least privilege: read the code, post a status.</sub> |

![The App ID](screenshots/12-app-id.png)

**Install App, Install, Only select repositories**, pick your repo, **Install**. One repo, three permissions.

![Installed on one repo only](screenshots/13-install-one-repo.png)

## 6. Convert the key on the Jenkins server (PKCS#8)

Jenkins wants the key in PKCS#8 format; GitHub gives you PKCS#1 (`BEGIN RSA PRIVATE KEY`). Convert it on the server, so you install nothing on your laptop.

EC2, select `jenkins-server`, **Connect, EC2 Instance Connect, Connect**. Open the downloaded `.pem` in any text editor, copy everything, then on the server:

```bash
nano app-key.pem          # paste, Ctrl+O, Enter, Ctrl+X
openssl pkcs8 -topk8 -inform PEM -outform PEM -in app-key.pem -out jenkins-key.pem -nocrypt
cat jenkins-key.pem       # first line is now: -----BEGIN PRIVATE KEY-----
```

`-nocrypt` means no passphrase on the file; Jenkins stores credentials encrypted anyway. Copy the whole converted key.

![openssl converts the key](screenshots/14-openssl-pkcs8.png)

## 7. The GitHub App credential in Jenkins

1. **Manage Jenkins, Credentials, System, Global credentials, Add Credentials**.
2. Kind **GitHub App**. ID `github-app`, a description, the **App ID**, and paste the converted key into **Key**.
3. **Test Connection** against your GitHub account: `Success`. **Create.**
4. Back in the job: **devsecops, Configure, Branch Sources, Credentials:** pick the `github-app` credential, **Validate** (`Credentials ok`), **Save**. The rescan finishes with `Finished: SUCCESS`.

| | |
|---|---|
| ![Test Connection success](screenshots/15-test-connection.png) | ![The rescan succeeds](screenshots/16-scan-success.png) |
| <sub>Jenkins can log in as the app.</sub> | <sub>Same repo, same Jenkins, a proper login now.</sub> |

Now open **main** in the job and look at Stage View: **Declarative: Checkout SCM**, then our own **Checkout**. Jenkins clones the code twice. We fix that in step 10.

![Two checkouts in Stage View](screenshots/17-two-checkouts.png)

## 8. The webhook, and the second break: 405

Without a webhook Jenkins only sees changes when it scans. With one, GitHub tells Jenkins the moment you push.

**Repo, Settings, Webhooks, Add webhook:**

| Field | Value |
|---|---|
| Payload URL | `http://<elastic-ip>:8080/github-webhook/` (**with** the trailing slash) |
| Content type | `application/json` |
| Events | **Let me select individual events:** Pushes and Pull requests |
| Active | ticked |

In the video I left the trailing slash out on purpose. **Recent Deliveries** shows the ping with `405`: Jenkins only answers on `/github-webhook/`. Add the slash, **Update webhook**, open the failed delivery, **Redeliver**: `200`.

| | |
|---|---|
| ![405 without the trailing slash](screenshots/18-webhook-405.png) | ![200 with the trailing slash](screenshots/19-webhook-200.png) |
| <sub>Break 2: no trailing slash, 405.</sub> | <sub>Fixed: 200, GitHub can talk to Jenkins.</sub> |

## 9. A deploy key so the server can push

Back on the server. First delete both key files: Jenkins has the key now, and keys lying around on servers are a classic leak.

```bash
rm app-key.pem jenkins-key.pem && ls
ssh-keygen -t ed25519 -C "jenkins-server" -f ~/.ssh/id_ed25519 -N ""
cat ~/.ssh/id_ed25519.pub
```

**Repo, Settings, Deploy keys, Add deploy key:** title `jenkins-server`, paste the **public** key, tick **Allow write access**, **Add key**. A deploy key works for one repo only and is not tied to a person.

![The server's SSH key](screenshots/20-deploy-key.png)

## 10. Clone, branch, fix, push (on the server)

```bash
git config --global user.name "<your-github-user>"
git config --global user.email "<id>+<your-github-user>@users.noreply.github.com"   # keeps your real email out of history
git clone git@github.com:<you>/devsecops-by-sarvar-nadaf.git                          # answer "yes" to trust github.com
cd devsecops-by-sarvar-nadaf
git switch -c fix/skip-double-checkout
nano Jenkinsfile
```

In `options { ... }` add one line:

```groovy
    skipDefaultCheckout()   // our Checkout stage does it once
```

```bash
git diff                                   # always look before you commit: one line
git commit -am "ci: check out the code once"
git push -u origin fix/skip-double-checkout
```

Nobody pushes straight to main in a real team: every change goes on a short branch, gets checked and reviewed, then merges. Paid plans enforce it with branch protection; on a free private repo we follow the rule ourselves.

| | |
|---|---|
| ![git diff shows one line](screenshots/21-git-diff.png) | ![The branch builds by itself](screenshots/22-branch-builds.png) |
| <sub>One line changed.</sub> | <sub>The webhook did it: the branch builds, nobody clicked.</sub> |

The full `Jenkinsfile` after this part:

```groovy
// The course pipeline. It starts small and grows one stage per part.
pipeline {
  agent any

  options {
    timestamps()
    disableConcurrentBuilds()
    buildDiscarder(logRotator(numToKeepStr: '20'))
    timeout(time: 30, unit: 'MINUTES')
    skipDefaultCheckout()   // our Checkout stage does it once
  }

  stages {
    stage('Checkout') {
      steps { checkout scm }
    }
  }

  post {
    success { echo "Build ${env.BUILD_NUMBER} passed" }
    failure { echo "Build ${env.BUILD_NUMBER} failed" }
  }
}
```

## 11. Pull request, squash merge, main builds

1. On GitHub, **Compare & pull request**. A short what and why, **Create pull request**.
2. Wait for the checks: GitHub Actions plus Jenkins (branch and pull request), posted through the GitHub App. Red check, no merge.
3. **Squash and merge, Confirm**: main gets one clean commit per change. The branch is deleted automatically (repo **Settings, General, Automatically delete head branches**).
4. Jenkins builds **main** again. Stage View now shows only our **Checkout** stage: the double checkout is gone.

| | |
|---|---|
| ![All checks passed](screenshots/23-pr-checks.png) | ![Merged, branch deleted](screenshots/24-merged.png) |
| <sub>GitHub Actions plus Jenkins.</sub> | <sub>Squash merged, branch deleted.</sub> |

![One checkout on main](screenshots/25-one-checkout.png)

## 12. Stop the server

**Instance state, Stop instance.** Next time it starts with the same Elastic IP.

---

## 🛠️ Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| `Invalid scan credentials when using anonymous access` | Private repo, no credential on the branch source | GitHub App credential (steps 5 to 7) |
| Builds wait, `API rate limit` in the scan log | Public repo scanned anonymously (60 calls an hour) | Add the GitHub App credential |
| Jenkins rejects the key / `Couldn't parse private key` | Key still PKCS#1 (`BEGIN RSA PRIVATE KEY`) | `openssl pkcs8 -topk8 ... -nocrypt` (step 6) |
| Test Connection fails | App not installed on the repo, or wrong App ID | Install App, Only select repositories, your repo |
| Webhook delivery `405` | Payload URL without the trailing slash | `http://<ip>:8080/github-webhook/` |
| Webhook delivery times out | Port 8080 not open, or the IP changed | Security group allows 8080; use the Elastic IP |
| Jenkins links point to an old IP | Jenkins URL not updated | Manage Jenkins, System, Jenkins URL |
| `git push` says `Permission denied (publickey)` | Deploy key without write access, or not added | Deploy keys, Allow write access |
| `warning: deleting branch ... not yet merged to HEAD` later | Squash merge creates a new commit on main | Safe after a squash merge (see part 3) |

## ➡️ Next

[Part 3: Stop leaked secrets with Gitleaks](../03-gitleaks/README.md). The pipeline gets its first security gate.

All code is in this repo, and every step is in the Dev.to article. Links are in the video description. Questions? Comment on the video.
