# 🔍 Trivy + Docker Hub: scan the image, then ship it

> Part 11 of **DevSecOps by Sarvar Nadaf**. Last time we built a small, non-root image of our tested jar. But a clean Dockerfile does not mean clean packages: the image has Ubuntu inside and a lot of Java libraries, and any of them can have a known vulnerability. Today **Trivy** scans every package in the image, a fixable HIGH or CRITICAL vulnerability stops the pipeline, every build keeps an **SBOM** (a list of everything inside the image), and only main pushes the image to **Docker Hub**. We create the Docker Hub repository and a scoped access token live, and Trivy finds real HIGH vulnerabilities in our own base image, which we fix.

| | |
|---|---|
| ⏱️ Time | about 30 minutes, with every build shown live (watch at 1.5x or 2x if you like) |
| 💰 Cost | Jenkins on a t3.medium ($0.0448 per hour) and the tools server on a t3.large ($0.0896 per hour), in ap-south-1, only while they run. Trivy is free and open source. A public repository on Docker Hub's free Personal plan costs nothing. Stop both servers when you finish |
| 🎯 Result | fifteen stages: `SCM Checkout, Gitleaks Secret Scan, Semgrep SAST Scan, Hadolint Dockerfile Lint, Set Version, OWASP Dependency Check, Unit Tests & Coverage, SonarQube SAST Analysis, SonarQube Quality Gate, Maven Build, Nexus Publish, Docker Image Build, Container Smoke Test, Trivy Image Scan, Docker Hub Push`. Main pushes `sarvar04/devsecops-course-site:<version>` and `:latest` to Docker Hub |
| 🧰 Needs | the state from [part 10](../10-docker/README.md): Docker on the Jenkins server, the image built and smoke tested on every build. A free Docker Hub account |
| 🎬 Video | in the [course playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA), direct link added on release day |
| ✍️ Article | on [Dev.to](https://dev.to/sarvar_04), link added on release day |
| 🌐 Course page | [devsecops.sarvarnadaf.com/parts/trivy-image-scanning](https://devsecops.sarvarnadaf.com/parts/trivy-image-scanning/) |

**Measured in the recorded run (1 Jan 2027):** Trivy 0.77.0, checked against its SHA-256 on every build, with its temp folder on the disk because `/tmp` is a 1.9 GB tmpfs. Branch build #1: red at Trivy after 72 s (the first run downloads both databases), **2 HIGH** vulnerabilities with a fix, `CVE-2026-150246` in `login` and `passwd` (installed `1:4.13+dfsg1-4ubuntu3.2`, fixed in `1:4.13+dfsg1-4ubuntu3.4`). Jenkins recorded 116 findings: 2 HIGH, 95 MEDIUM, 19 LOW. Build #2 with Ubuntu's fixed packages: green, Trivy 10.5 s, Docker Hub Push skipped because it is a branch. The pull request build: green. Main build #13 made release **1.0.13**: Trivy 10.7 s, Docker Hub Push 24.7 s, both tags on Docker Hub with the same digest `sha256:8bda516adde1…`.

---

## 📸 Proof from the recording

Every screenshot in this lesson is a frame from the real recorded run, nothing staged.

| | |
|---|---|
| ![Token](screenshots/06-token-shown-once.png)<br><sub>A scoped Docker Hub token, made live, shown once</sub> | ![tmpfs](screenshots/09-tmp-is-ram.png)<br><sub>`/tmp` is a 1.9 GB RAM disk on Amazon Linux 2023</sub> |
| ![Fixable HIGH](screenshots/19-fixable-high-login-passwd.png)<br><sub>Build #1: 2 fixable HIGH in our own base image</sub> | ![Findings by severity](screenshots/20-trivy-warnings-by-severity.png)<br><sub>Every finding in Jenkins, by severity</sub> |
| ![Push skipped](screenshots/24-push-skipped-on-branch.png)<br><sub>Build #2: green, the push skipped on the branch</sub> | ![Same digest](screenshots/33-docker-hub-same-digest.png)<br><sub>Docker Hub: 1.0.13 and latest, the digest from the Jenkins log</sub> |

---

## 📁 What's in this folder

| File | What it is |
|---|---|
| [`code/trivy-push-stages.groovy`](code/trivy-push-stages.groovy) | the Trivy Image Scan and Docker Hub Push stages, pasted after Container Smoke Test |
| [`code/Dockerfile`](code/Dockerfile) | `app/Dockerfile` after this part, with Ubuntu's fixed `login` and `passwd` |
| [`code/Jenkinsfile`](code/Jenkinsfile) | the full Jenkinsfile after this part, fifteen stages |
| [`screenshots/`](screenshots/) | 34 screenshots from the recorded run, one per step |

🎬 Watch the video, then follow the steps below. Every command is here, in the same order as on screen.

---

## 🧠 The words you need first

| Word | What it means |
|---|---|
| **Vulnerability (CVE)** | a known security bug in a package, with a public id like `CVE-2026-150246` |
| **Severity** | how bad it is: CRITICAL, HIGH, MEDIUM, LOW, UNKNOWN |
| **Fixed version** | the package version that no longer has the bug. "Unfixed" means nobody released a fix yet |
| **Image scanner** | reads every package inside an image (OS packages and app libraries) and looks each one up in a vulnerability database. Trivy is one |
| **SBOM** | Software Bill of Materials: a list of every package in the image, with its version. CycloneDX and SPDX are the two common formats |
| **Registry** | a server that stores images: Docker Hub, Amazon ECR, Nexus and others |
| **Tag** | a name for an image version, like `1.0.13` or `latest`. A tag can move; a digest cannot |
| **Access token** | a password made for one job, with limited rights, that you can delete any time. Never give a pipeline your real password |

**Why scan the image when we already scan the code?** Gitleaks, Semgrep, SonarQube and Dependency-Check look at *our* code and *our* Java libraries. The image also carries the operating system (Ubuntu here) and Java itself. Trivy sees all of it, exactly as it will run.

---

## 1. Where we left off

Main, build 12, thirteen stages, all green. The image is built and smoke tested on every build, but it only lives on the Jenkins server. Nobody else can pull it.

![Where we left off](screenshots/01-where-we-left-off.png)

---

## 2. Why a registry, and a Docker Hub repository

A **registry** is where images live, so servers and clusters can pull them: build once, push, and everyone runs the exact same image. We use Docker Hub, the biggest public registry. In companies you also see Amazon ECR, GitHub Container Registry or Harbor; the idea is the same.

1. Sign in at [hub.docker.com](https://hub.docker.com).
2. **Create repository**: name `devsecops-course-site`, a short description, visibility **Public**, **Create**. Ours is `sarvar04/devsecops-course-site`, empty for now.

![Signed in](screenshots/02-docker-hub-signed-in.png)

![Public](screenshots/03-docker-hub-create-repo-public.png)

![Empty repo](screenshots/04-docker-hub-repo-empty.png)

## 2b. A scoped access token

Jenkins must never log in with your password. A **personal access token** can only do what you allow, can expire, and can be revoked without touching the password.

Account menu, **Account settings**, **Personal access tokens**, **Generate new token**:

| Field | Value | Why |
|---|---|---|
| Description | `jenkins-devsecops-course` | so you know later what it is for |
| Expiration date | 30 days | tokens that never expire get forgotten |
| Access permissions | **Repo Read & Write** | enough to push, no delete |

![30 days, Read and Write](screenshots/05-token-30-days-read-write.png)

**Generate**, then copy the token: Docker Hub shows it only once.

![Shown once](screenshots/06-token-shown-once.png)

> 🔐 I'm not hiding my token in the video because I delete it right after the recording, so it won't work. Create your own, and never share yours. It lives in one place only: the Jenkins credential below.

---

## 3. The token as a Jenkins credential

**Manage Jenkins**, **Credentials**, **System**, **Global credentials**, **Add Credentials**:

| Field | Value |
|---|---|
| Kind | Username with password |
| Username | your Docker Hub user |
| Password | the access token |
| ID | `dockerhub` (the Jenkinsfile asks for exactly this id) |
| Description | `Docker Hub token, read and write` |

![Credential](screenshots/07-jenkins-credential-dockerhub.png)

Jenkins stores it encrypted and masks it as `****` in every log.

---

## 4. Pull main and start a branch

EC2 console, the Jenkins server, **Connect**, **EC2 Instance Connect**, **Connect**. Then:

```bash
cd ~/devsecops-by-sarvar-nadaf
git switch main && git pull
git switch -c feat/trivy
```

![New branch](screenshots/08-pull-new-branch.png)

**Before we write the stage: `/tmp` is in memory.** Trivy downloads its vulnerability database and by default unpacks it into `/tmp`:

```bash
df -h /tmp
# tmpfs           1.9G  4.8M  1.9G   1% /tmp
```

![tmpfs](screenshots/09-tmp-is-ram.png)

On Amazon Linux 2023, `/tmp` is a **tmpfs**: it lives in memory and is half the RAM (3.7 GiB here). Trivy's Java database is bigger than that when it unpacks, so the scan dies with `no space left on device` (I hit exactly that in testing). Our stage gives Trivy its own temp folder on the real disk.

---

## 5. The Trivy Image Scan stage

```bash
nano Jenkinsfile
```

Paste [`code/trivy-push-stages.groovy`](code/trivy-push-stages.groovy) after the **Container Smoke Test** stage.

**Pinned version and pinned checksum:**

```groovy
environment {
  TRIVY_VERSION = '0.77.0'
  TRIVY_SHA256  = 'c9504e6ff8184b91e8e7266c84ad8538f76347f1e5488e07cb083855883cd9a6'
}
```

![Pinned](screenshots/10-trivy-pinned-sha256.png)

> ⚠️ **Why this matters for Trivy in particular.** In March 2026 attackers stole a token and published a fake Trivy release, v0.69.4, that stole secrets from build servers (CVE-2026-33634, [the advisory](https://github.com/aquasecurity/trivy/security/advisories/GHSA-69fq-xp46-6x23)). Pipelines that downloaded "the newest" got hit. A pinned SHA-256 refuses any file that is not exactly the one you checked. Before this recording I verified the 0.77.0 checksums file with Cosign: `Verified OK`, signed by Trivy's own GitHub release workflow.

**The temp folder on the disk**, only for this stage:

```bash
# /tmp is a small RAM disk on Amazon Linux 2023: Trivy's Java DB does not fit there
mkdir -p .tools/tmp && export TMPDIR="$PWD/.tools/tmp"
```

![TMPDIR](screenshots/11-trivy-tmpdir-on-disk.png)

**The full report and the SBOM** (one scan, every package, every severity):

```bash
.tools/trivy image --no-progress --scanners vuln --list-all-pkgs --format json --output trivy.json devsecops-course-site:${APP_VERSION}
.tools/trivy convert --format cyclonedx --output sbom.cdx.json trivy.json
```

![Report and SBOM](screenshots/12-trivy-full-report-sbom.png)

**The gate:**

```bash
.tools/trivy image --no-progress --scanners vuln --severity HIGH,CRITICAL --ignore-unfixed --exit-code 1 devsecops-course-site:${APP_VERSION}
```

![Gate](screenshots/13-trivy-gate-fixable-high-critical.png)

| Flag | Why |
|---|---|
| `--severity HIGH,CRITICAL` | only these stop the build. MEDIUM and LOW are in the report |
| `--ignore-unfixed` | don't fail on problems nobody can fix yet; we still see them in the report |
| `--exit-code 1` | a finding makes the command, and so the stage, fail |

The second scan reuses the downloaded database, so it takes about a second. (`trivy convert` has no `--ignore-unfixed` in 0.77, which is why the gate is a second scan and not a filter on the JSON.)

**After the scan**, even when it fails:

```groovy
recordIssues(enabledForFailure: true, tools: [trivy(pattern: 'trivy.json')])
archiveArtifacts artifacts: 'sbom.cdx.json, trivy.json', allowEmptyArchive: true
```

![Post](screenshots/14-trivy-post-findings-sbom.png)

---

## 6. The Docker Hub Push stage

```groovy
stage('Docker Hub Push') {
  when { branch 'main' }
  environment { IMAGE_REPO = 'sarvar04/devsecops-course-site' }
  steps {
    withCredentials([usernamePassword(credentialsId: 'dockerhub', usernameVariable: 'DOCKERHUB_USER', passwordVariable: 'DOCKERHUB_TOKEN')]) {
      sh '''
        set -eu
        echo "$DOCKERHUB_TOKEN" | docker login -u "$DOCKERHUB_USER" --password-stdin
        docker tag devsecops-course-site:${APP_VERSION} ${IMAGE_REPO}:${APP_VERSION}
        docker tag devsecops-course-site:${APP_VERSION} ${IMAGE_REPO}:latest
        docker push ${IMAGE_REPO}:${APP_VERSION}
        docker push ${IMAGE_REPO}:latest
      '''
    }
  }
  post {
    always { sh 'docker logout' }
  }
}
```

![Push stage](screenshots/15-docker-hub-push-stage.png)

- **`when { branch 'main' }`**: branches and pull requests build and scan, but only main publishes.
- **`--password-stdin`**: the token goes in through standard input, so it never shows up in the process list or the shell history.
- **`docker logout` in `post`**: `docker login` saves the token in `/var/lib/jenkins/.docker/config.json` (Docker even warns about it in the log). Logging out always, even after a failure, removes it from the build server.

Use your own repository name in `IMAGE_REPO`. Fifteen stages now:

![Fifteen stages](screenshots/16-fifteen-stages.png)

```bash
git add -A && git status --short
git commit -m "ci: Trivy image scan with SBOM, and Docker Hub push from main"
git push -u origin feat/trivy
```

![Push](screenshots/17-push.png)

---

## 7. The build, live: Trivy finds HIGH vulnerabilities in our own image

In the video every build plays live, stage by stage, with what each tool does. Build #1 is red at Trivy after 72 seconds. Trivy did its job.

![Red at Trivy](screenshots/18-red-at-trivy.png)

```
Total: 2 (HIGH: 2, CRITICAL: 0)
│ login  │ CVE-2026-150246 │ HIGH │ fixed │ 1:4.13+dfsg1-4ubuntu3.2 │ 1:4.13+dfsg1-4ubuntu3.4 │ shadow-utils ...
│ passwd │                 │      │       │                         │                         │
```

![Fixable HIGH](screenshots/19-fixable-high-login-passwd.png)

The two packages come from `shadow-utils` in the Ubuntu base image. Ubuntu already released the fixed version, but the base image we pinned by digest in part 10 does not have it yet. **This is the flip side of pinning by digest**: the image never changes under us, so it never gets fixes by itself. Someone has to update it on purpose, and this gate makes us do it.

The Trivy page in Jenkins shows every finding: 116 in total, 2 HIGH, 95 MEDIUM, 19 LOW. Most MEDIUM and LOW findings have no fix yet; the gate only stops on fixable HIGH and CRITICAL.

![By severity](screenshots/20-trivy-warnings-by-severity.png)

The SBOM is kept with the build. Remember Log4Shell in December 2021: teams spent days finding out whether they even used Log4j, and where. With an SBOM for every image, you search and know in minutes. That is why more and more companies, and US government agencies, ask their software suppliers for SBOMs.

![SBOM](screenshots/21-sbom-artifact.png)

---

## 8. The fix: Ubuntu's fixed packages, pinned

The newest Eclipse Temurin `21-jre-noble` was still the same digest, so we could not just bump the base image. Instead we upgrade exactly these two packages, in stage 2 of `app/Dockerfile`, before the `# A normal user...` line:

```dockerfile
# Security fixes Ubuntu has released but the base image does not have yet, found by Trivy.
# Pinned to the fixed versions. Remove this block when a newer base image digest includes them
RUN apt-get update \
 && apt-get install -y --no-install-recommends --only-upgrade \
      login=1:4.13+dfsg1-4ubuntu3.4 passwd=1:4.13+dfsg1-4ubuntu3.4 \
 && rm -rf /var/lib/apt/lists/*
```

![Dockerfile fix](screenshots/22-dockerfile-fixed-packages.png)

Pinned versions, no extra packages, apt lists removed: Hadolint stays happy.

```bash
nano app/Dockerfile
git commit -am "fix: Ubuntu's fixed login and passwd in the image, found by Trivy"
git push
```

> 💡 When you follow along later, Temurin may have published a new image with the fix. Then the better fix is to bump the digest in the `FROM` line, and Trivy tells you if anything is left.

Build #2 is green. Trivy took 10.5 seconds (the database is cached on the server now), no fixable HIGH or CRITICAL left. Docker Hub Push is skipped: this is a branch, and only main pushes.

![Green](screenshots/23-branch-green.png)

![Skipped](screenshots/24-push-skipped-on-branch.png)

---

## 9. Pull request, its build, merge, and the push

**Compare & pull request**, fill in the template (what changed, why, how it was tested), **Create pull request**. Jenkins builds the pull request too: that is the check GitHub waits for before we may merge.

![Compare](screenshots/25-compare-pr.png)

![Pull request build green](screenshots/26-pr-build-green.png)

All checks pass, **Squash and merge**, **Delete branch**.

![Checks green](screenshots/27-checks-green.png)

![Merged](screenshots/28-merged-branch-deleted.png)

Main builds all fifteen stages. Build #13 makes release 1.0.13, Trivy passes in 10.7 s, and Docker Hub Push runs (24.7 s). We push two tags: the version tag never changes, so a deployment can point at exactly this image; `latest` always moves to the newest build. In production, deploy by version or digest, never by `latest`.

![Fifteen green](screenshots/29-main-fifteen-green.png)

![Login](screenshots/30-docker-login-succeeded.png)

![Pushed](screenshots/31-pushed-and-logged-out.png)

`Login Succeeded`, both tags pushed, then `docker logout` removes the login again.

---

## 10. On Docker Hub

The repository now has `1.0.13` and `latest`, and the digest matches the one in the Jenkins log. Anyone can pull it:

```bash
docker pull sarvar04/devsecops-course-site:1.0.13
```

![Tags](screenshots/32-docker-hub-tags.png)

![Same digest](screenshots/33-docker-hub-same-digest.png)

---

## 11. Stop both servers

EC2 console, filter **Instance state = running**, select both servers, **Instance state**, **Stop instance**. The Elastic IPs stay.

![Stopping](screenshots/34-servers-stopping.png)

---

## 🛠️ Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| `no space left on device` in Trivy, but `df -h /` shows free space | `/tmp` is a tmpfs (RAM) on Amazon Linux 2023, half the memory | `export TMPDIR="$PWD/.tools/tmp"` in the stage |
| `trivy convert` stops with an error about `--ignore-unfixed` | `convert` only changes the format; it has no such filter in 0.77 | run the gate as a second `trivy image` with the filters (the database is cached) |
| Trivy red with HIGH in `login` / `passwd` | the pinned base image is older than Ubuntu's fix | bump the base image digest, or `--only-upgrade` the packages to the fixed versions |
| `WARNING! Your password will be stored unencrypted` in the push log | `docker login` saves the token in the Jenkins user's `config.json` | `docker logout` in `post { always { } }` |
| `denied: requested access to the resource is denied` on push | wrong `IMAGE_REPO`, or a token with Read only access | use your own `user/repo`, a token with Read & Write |
| Stage View shows Docker Hub Push red after a failed Trivy | Stage View marks every stage after a failure; it did not run | open the build's **Stages** page: skipped stages are grey there |

---

## ➡️ Next

Part 12: Cosign. We sign the image we just pushed, so anyone can prove it came from our pipeline and nobody changed it.

All code is in this repo, and every step is in the Dev.to article. Links are in the video description. Questions? Comment on the video.
