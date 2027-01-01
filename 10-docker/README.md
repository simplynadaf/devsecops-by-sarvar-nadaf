# 🐳 Docker + Hadolint: a small, non-root image of the tested jar

> Part 10 of **DevSecOps by Sarvar Nadaf**. Our pipeline already builds a tested jar and stores it in Nexus. Most teams today ship container images, not jars. So today we package the app as a **Docker image, the right way**: multi-stage, a base image pinned to its digest, a normal user instead of root, a health check. **Hadolint** checks the Dockerfile on every build, and a **container smoke test** starts the image the way production should before we trust it. Then a teammate breaks it with `latest` and `USER root`, and Hadolint stops the build before anything is built.

| | |
|---|---|
| ⏱️ Time | about 17 minutes (watch at 1.5x or 2x if you like) |
| 💰 Cost | Jenkins on a t3.medium ($0.0448 per hour) and the tools server on a t3.large ($0.0896 per hour), in ap-south-1, only while they run. Growing the Jenkins disk from 8 to 30 GiB adds about $2.01 a month (22 GB of gp3 at $0.0912 per GB-month). Docker and Hadolint are free. Stop both servers when you finish |
| 🎯 Result | thirteen stages: `SCM Checkout, Gitleaks Secret Scan, Semgrep SAST Scan, Hadolint Dockerfile Lint, Set Version, OWASP Dependency Check, Unit Tests & Coverage, SonarQube SAST Analysis, SonarQube Quality Gate, Maven Build, Nexus Publish, Docker Image Build, Container Smoke Test`. Every build makes an image `devsecops-course-site:<version>` with the same version as the jar in Nexus |
| 🧰 Needs | the state from [part 9](../09-nexus/README.md): Nexus Publish on main, both servers with their Elastic IPs |
| 🎬 Video | in the [course playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA), direct link added on release day |
| ✍️ Article | on [Dev.to](https://dev.to/sarvar_04), link added on release day |
| 🌐 Course page | [devsecops.sarvarnadaf.com/parts/docker-and-hadolint](https://devsecops.sarvarnadaf.com/parts/docker-and-hadolint/) |

**Measured in the recorded run (31 Dec 2026):** Docker 25.0.14 from the Amazon Linux 2023 repository, Hadolint 2.20.0, base image Eclipse Temurin `21.0.13.1_2-jre-noble`. Jenkins disk before: 8.0 GB, 3.8 GB free (53% used). After growing online: 30 GB, 26 GB free (15% used), no reboot. Memory: 3.7 GiB total, 867 MiB used, so no change needed. Branch build #1: all thirteen stages green; Hadolint 2.3 s, Docker Image Build 11.1 s, Container Smoke Test 8.9 s. The smoke test: ready after 6 s, home page HTTP 200, runs as user id 10001, 179.7 MiB of memory. Image size: 314 MB. Build #2 with `latest` and `USER root`: red at Hadolint after 2.3 s, six findings, every later stage skipped. Build #3 after `git revert`: green, Docker Image Build 2.7 s because 6 layers came from the cache. Pull request #9 squash merged, main build #12 built and tested image **1.0.12**, and we opened the course site from that image on port 8090.

---

## 📸 Proof from the recording

Every screenshot in this lesson is a frame from the real recorded run, nothing staged.

| | |
|---|---|
| ![Thirteen stages](screenshots/23-branch-build-green.png)<br><sub>Branch build: thirteen stages green</sub> | ![Smoke test](screenshots/25-smoke-test-log.png)<br><sub>Smoke test: ready after 6 s, HTTP 200, user 10001</sub> |
| ![Red at Hadolint](screenshots/29-red-at-hadolint.png)<br><sub>`latest` + `USER root`: red at Hadolint, the rest skipped</sub> | ![Findings](screenshots/30-hadolint-findings-console.png)<br><sub>Hadolint's findings with their rules</sub> |
| ![Layer cache](screenshots/34-layer-cache.png)<br><sub>After the revert: CACHED layers, image built in 2.7 s</sub> | ![Site from the image](screenshots/41-site-from-the-image.png)<br><sub>Our course site, running from image 1.0.12</sub> |

---

## 📁 What's in this folder

| File | What it is |
|---|---|
| [`code/Dockerfile`](code/Dockerfile) | `app/Dockerfile`: multi-stage, pinned digest, user 10001, health check |
| [`code/.dockerignore`](code/.dockerignore) | `app/.dockerignore`: only the tested jar goes to Docker |
| [`code/hadolint-stage.groovy`](code/hadolint-stage.groovy) | the Hadolint Dockerfile Lint stage, pasted before Set Version |
| [`code/docker-stages.groovy`](code/docker-stages.groovy) | Docker Image Build and Container Smoke Test, pasted after Nexus Publish |
| [`code/Dockerfile.teammate`](code/Dockerfile.teammate) | the teammate's broken version (do not use it), so you can run Hadolint on it yourself |
| [`code/Jenkinsfile`](code/Jenkinsfile) | the full Jenkinsfile after this part, thirteen stages |
| [`screenshots/`](screenshots/) | 42 screenshots from the recorded run, one per step |

🎬 Watch the video, then follow the steps below. Every command is here, in the same order as on screen.

---

## 🧠 The words you need first

| Word | What it means |
|---|---|
| **Image** | a read-only package of an app with everything it needs to run: here Java 21 and our jar |
| **Container** | a running image. You can start many containers from one image |
| **Dockerfile** | the recipe for an image, one instruction per line |
| **Layer** | every `COPY` or `RUN` makes a layer. Docker reuses layers that did not change, so rebuilds are fast |
| **Multi-stage build** | a Dockerfile with more than one `FROM`. Early stages prepare files; only the last stage becomes the image |
| **Digest** | `sha256:...`, the fingerprint of an exact image. A tag like `21` or `latest` can point to a new image tomorrow; a digest cannot |
| **Linter** | a tool that reads code and reports risky patterns without running it. Hadolint is a linter for Dockerfiles |
| **Smoke test** | a quick "does it even start" test, before the real tests or a deployment |

**Why an image and not just the jar?** A jar needs the right Java on the server. An image carries its Java with it, so it runs the same on my laptop, on Jenkins and on Kubernetes later in this course. And it is built from the exact jar that passed every check, with the same version as in Nexus.

---

## 1. Where we left off, and check the Jenkins server

Main, ten stages, all green, and the jar in Nexus:

![Where we left off](screenshots/01-where-we-left-off.png)

Docker builds run on the Jenkins server, so we check that server before we add a tool. Same rule as last part: measure first.

EC2 console, select the Jenkins server, **Connect**, **EC2 Instance Connect**, **Connect**. Then:

```bash
df -h /
free -h
```

![Disk 8 GB](screenshots/02-jenkins-disk-8g.png)

![Memory](screenshots/03-memory-fine.png)

| Check | Result | Verdict |
|---|---|---|
| Disk | 8.0 GB, 3.8 GB free (53% used) | too small for images: base image, every built image and the build cache |
| Memory | 3.7 GiB, 867 MiB used | fine: building from a ready jar is light, the smoke test needs about 200 MB |

The Jenkins documentation recommends 50 GB or more of disk for a small team. For this course 30 GB is enough, and I fix it now, upfront, before a build fails on a full disk.

---

## 2. Grow the Jenkins disk from 8 to 30 GiB, online

1. EC2 console, the Jenkins server, **Storage** tab, click the volume.
2. **Actions**, **Modify volume**, Size **30**, **Modify**, **Modify** again to confirm.

![Modify volume](screenshots/04-modify-volume-30.png)

The volume grows while Jenkins keeps running. AWS gave us the space; now Linux has to use it:

```bash
lsblk                              # disk 30G, partition nvme0n1p1 still 8G
sudo growpart /dev/nvme0n1 1       # grow partition 1 to the end of the disk
sudo xfs_growfs -d /               # grow the XFS file system (Amazon Linux 2023 uses XFS)
df -h /                            # 30G, 26G free
```

![lsblk](screenshots/05-lsblk-disk-vs-partition.png)

![30 GB](screenshots/06-df-30g.png)

> 💡 You can modify one EBS volume once every 6 hours. Plan the size before you click.

---

## 3. Install Docker and give Jenkins access

```bash
sudo dnf install -y docker
sudo systemctl enable --now docker     # start now and on every boot
docker --version                       # Docker version 25.0.14
```

![Docker installed](screenshots/07-docker-installed.png)

Jenkins runs as the user `jenkins`. To use Docker it must be in the `docker` group:

```bash
sudo usermod -aG docker jenkins && id jenkins
sudo systemctl restart jenkins         # Jenkins only sees a new group after a restart
sudo -u jenkins docker ps              # CONTAINER ID ... : jenkins can use Docker
```

![docker group](screenshots/08-jenkins-docker-group.png)

![jenkins can use Docker](screenshots/09-jenkins-can-use-docker.png)

> ⚠️ **Honest warning.** The `docker` group is as powerful as root on this machine: anyone who can run `docker` can mount the whole disk into a container. That is fine for our course server. In big companies image builds usually run on short-lived build agents, or with rootless builders like BuildKit rootless, Kaniko or Buildah.

The restart signs you out of Jenkins. Log in again.

---

## 4. Pull main and make a branch

On the Jenkins server, in the repo folder from part 2:

```bash
git switch main && git pull
git branch -d feat/nexus
git switch -c feat/docker
```

`git branch -d feat/nexus` printed a warning: *deleting branch that has been merged to 'refs/remotes/origin/feat/nexus', but not yet merged to HEAD*. We squash merged it, so main got one new commit instead of ours. The remote branch still has the commits, so git deletes it anyway.

![Pull and branch](screenshots/10-pull-new-branch.png)

---

## 5. The Dockerfile

```bash
nano app/Dockerfile
```

The full file is [`code/Dockerfile`](code/Dockerfile). What each part does:

| Line | Why |
|---|---|
| `FROM eclipse-temurin:21.0.13.1_2-jre-noble@sha256:2499... AS layers` | stage 1. Java 21 runtime only (JRE, no compiler), an exact version **and** its digest, so nobody can swap the image under us |
| `COPY target/devsecops-course-site.jar app.jar` | the jar that already passed Gitleaks, Semgrep, Dependency-Check, the tests and the SonarQube quality gate. We never build the code again inside Docker |
| `RUN java -Djarmode=tools -jar app.jar extract --layers ...` | Spring Boot splits the jar into layers: dependencies, loader, snapshot dependencies, our code |
| second `FROM` (same pinned image) | stage 2, the image we run. Only the runtime and the layers: no JDK, no Maven, no source |
| `groupadd ... --gid 10001` and `useradd ... --uid 10001 ... --shell /usr/sbin/nologin` | a normal user with no shell and no home folder |
| four `COPY --from=layers` lines | libraries first (change rarely), our code last (changes often): the big layers come from the cache on every rebuild |
| `USER 10001:10001` | from here on the app never runs as root |
| `HEALTHCHECK ... /actuator/health/readiness` | every 30 seconds Docker asks the app if it is ready |
| `ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]` | Java sizes its memory from the container limit, not from the whole server |

![Multi-stage](screenshots/11-dockerfile-multi-stage.png)

![Pinned digest](screenshots/12-dockerfile-pinned-digest.png)

![User 10001](screenshots/13-dockerfile-user-10001.png)

![Layers](screenshots/14-dockerfile-layers.png)

![Health check](screenshots/15-dockerfile-healthcheck.png)

How to find the digest of a tag yourself:

```bash
docker pull eclipse-temurin:21.0.13.1_2-jre-noble
docker image inspect --format '{{index .RepoDigests 0}}' eclipse-temurin:21.0.13.1_2-jre-noble
```

Then the `.dockerignore` next to it:

```bash
nano app/.dockerignore
```

```text
*
!target/devsecops-course-site.jar
```

Ignore everything, except the tested jar. Docker never sees the source, build leftovers or a secret by accident, and the build context is tiny.

![dockerignore](screenshots/16-dockerignore.png)

---

## 6. Three new stages in the Jenkinsfile

```bash
nano Jenkinsfile
```

**Hadolint Dockerfile Lint** goes right after Semgrep, before Set Version: fail fast, a bad Dockerfile stops the build before Maven even starts. Code: [`code/hadolint-stage.groovy`](code/hadolint-stage.groovy).

- same pattern as Gitleaks: a pinned version (`2.20.0`, the latest on the day) and a pinned SHA-256, checked with `sha256sum -c` before we run it
- `--failure-threshold warning`: any warning or error fails the stage
- `hadolint.json` goes to the **Warnings Next Generation** plugin (`recordIssues` with the `hadoLint` parser), which lists every finding with its rule and keeps a trend

![Hadolint stage](screenshots/17-hadolint-stage-pinned.png)

![Any warning fails](screenshots/18-hadolint-any-warning-fails.png)

**Docker Image Build** and **Container Smoke Test** go after Nexus Publish. Code: [`code/docker-stages.groovy`](code/docker-stages.groovy).

- the image tag is `${APP_VERSION}`, the same version as the jar in Nexus: `1.0.1-SNAPSHOT` on a branch, `1.0.<build>` on main
- two labels: the version and the git commit (`org.opencontainers.image.revision`), so every image tells you where it came from
- the smoke test starts the image like production should: `--read-only`, `--tmpfs /tmp`, `--cap-drop ALL`, `--security-opt no-new-privileges`
- three checks: ready within 60 seconds, the home page answers, the user id is not 0. A `trap` removes the container even when a check fails

![Docker Image Build](screenshots/19-docker-image-build-stage.png)

![Smoke test](screenshots/20-smoke-test-restrictions.png)

Check the order:

```bash
grep -n "stage('" Jenkinsfile
```

![Thirteen stages](screenshots/21-thirteen-stages.png)

---

## 7. Push and the branch build

```bash
git status --short
git add -A && git status --short
git commit -m "ci: Docker image (multi-stage, non-root), Hadolint lint and a container smoke test"
git push -u origin feat/docker
```

![Push](screenshots/22-push.png)

The push starts the branch build. All thirteen stages green:

![Branch build green](screenshots/23-branch-build-green.png)

![Hadolint no findings](screenshots/24-hadolint-no-findings.png)

The smoke test log:

```text
Ready after 6s
Home page: HTTP 200
Runs as user id: 10001
Memory: 179.7MiB / 3.746GiB
```

![Smoke test log](screenshots/25-smoke-test-log.png)

On the server:

```bash
sudo docker image ls devsecops-course-site
sudo docker inspect --format '{{.Config.User}}' devsecops-course-site:1.0.1-SNAPSHOT   # 10001:10001
```

![Image](screenshots/26-image-on-server.png)

![User](screenshots/27-image-user-10001.png)

---

## 8. Break it: a teammate adds `latest` and `USER root`

A teammate wants `jq` inside the container to read the JSON health output. "Latest Java sounds good", so they change the base image to `latest`, switch to root to install the tool, and forget to switch back. [`code/Dockerfile.teammate`](code/Dockerfile.teammate):

```dockerfile
FROM eclipse-temurin:latest
...
USER 10001:10001

# need jq to debug the JSON health output
USER root
RUN apt-get update && apt-get install -y jq
```

```bash
nano app/Dockerfile
git commit -am "debug: add jq to the image"
git push
```

![Teammate change](screenshots/28-teammate-latest-root.png)

Build #2 is red at Hadolint, after 2.3 seconds. Every stage after it is skipped: no Maven, no SonarQube, no image.

![Red at Hadolint](screenshots/29-red-at-hadolint.png)

| Rule | Level | Finding |
|---|---|---|
| DL3007 | warning | Using latest is prone to errors if the image will ever update. Pin the version explicitly |
| DL3002 | warning | Last USER should not be root |
| DL3066 | info | Non-numeric user id may not be resolvable by host system |
| DL3008 | warning | Pin versions in apt get install |
| DL3015 | info | Avoid additional packages by specifying `--no-install-recommends` |
| DL3009 | info | Delete the apt lists (`/var/lib/apt/lists`) after installing something |

![Findings](screenshots/30-hadolint-findings-console.png)

![Warnings plugin](screenshots/31-hadolint-findings-by-rule.png)

**The teammate had a fair point**: they needed a debug tool. The answer is not root in production. Use `docker exec` with a separate debug image, or run the tool on your laptop against the health URL.

---

## 9. The fix: git revert, and the layer cache

```bash
git revert --no-edit HEAD
git push
```

`git revert` makes a new commit that reverses theirs. The history stays honest: anyone can see what happened and why.

![Revert](screenshots/32-git-revert.png)

Build #3 is green again. And the Docker Image Build took 2.7 seconds instead of 11: six steps say `CACHED`, Docker reused every layer that did not change.

![Green again](screenshots/33-green-again.png)

![Layer cache](screenshots/34-layer-cache.png)

---

## 10. Pull request #9, merge, and the release image

**Compare & pull request**, fill in the template (what changed, why, how it was tested), **Create pull request**. All checks pass, **Squash and merge**, **Delete branch**.

![Compare](screenshots/35-compare-pr.png)

![Checks green](screenshots/36-checks-green.png)

![Merged](screenshots/37-merged.png)

Main builds with all thirteen stages. On main the version is a release, so build #12 makes image `devsecops-course-site:1.0.12`.

![Main](screenshots/38-main-release-image.png)

---

## 11. Run the image and open the site

The container listens on port 8090 on the server. In the EC2 console: Jenkins server, **Security**, its security group, **Edit inbound rules**, **Add rule**: Custom TCP, port **8090**, source **Anywhere-IPv4** (our course keeps the network simple; in a company you would allow only your office or a load balancer).

![Port 8090](screenshots/39-inbound-8090.png)

```bash
sudo docker run -d --name course-site -p 8090:8080 -e SITE_VERSION=1.0.12 devsecops-course-site:1.0.12
sudo docker ps            # Up 42 seconds (healthy)
```

![Healthy](screenshots/40-container-healthy.png)

Open `http://<jenkins-elastic-ip>:8090` in the browser: our course site, served from the image the pipeline built and tested. The build info on the page reads `local · v1.0.12`.

![Site](screenshots/41-site-from-the-image.png)

Remove it again. This was only to see it working; later in the course it runs on Kubernetes.

```bash
sudo docker rm -f course-site
```

---

## 12. Stop both servers

EC2 console, select both servers, **Instance state**, **Stop instance**. The Elastic IPs stay, so next time everything has the same address.

![Stopping](screenshots/42-servers-stopping.png)

---

## 🛠️ Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| `permission denied while trying to connect to the Docker daemon socket` in a Jenkins build | the `jenkins` user is not in the `docker` group, or Jenkins was not restarted | `sudo usermod -aG docker jenkins` then `sudo systemctl restart jenkins` |
| `df` still shows 8G after modifying the volume | only the EBS volume grew | `sudo growpart /dev/nvme0n1 1` then `sudo xfs_growfs -d /` |
| Hadolint red with DL3007 / DL3002 | `latest` tag, or the last `USER` is root | pin the image (version and digest), end with `USER 10001:10001` |
| Hadolint never reports DL3002 for a file without any `USER` line | Hadolint only sees an explicit `USER root`; a missing `USER` means root too | our smoke test checks `id -u` in the running container, so root fails either way |
| Stage View shows the skipped stages red, a few ms each | Stage View marks every stage after a failure; they did not run | open the build's **Stages** page: skipped stages are grey there |
| `git branch -d` warns "not yet merged to HEAD" | squash merge put a new commit on main | the remote branch has the commits, so it is safe; git deletes it |

---

## ➡️ Next

Part 11: Trivy. We scan the image for vulnerabilities, and only an image that passes gets pushed to Docker Hub (`sarvar04/devsecops-course-site`), from main only.

All code is in this repo, and every step is in the Dev.to article. Links are in the video description. Questions? Comment on the video.
