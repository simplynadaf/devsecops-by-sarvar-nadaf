# 📦 Nexus Repository: every tested jar gets a home

> Part 9 of **DevSecOps by Sarvar Nadaf**. Our pipeline builds a jar on every push, but Jenkins keeps only the last 20 builds. Today the jar that passed every stage gets a permanent, versioned home in **Nexus Repository Community Edition 3.99.3**: snapshots from branches, releases from main, published by a Jenkins user that can do nothing else. On the way we hit two real limits and fix them on screen: the 4 GiB server runs out of memory the moment Nexus starts, and the Jenkins disk is almost full.

| | |
|---|---|
| ⏱️ Time | about 27 minutes (watch at 1.5x or 2x if you like) |
| 💰 Cost | Jenkins on a t3.medium ($0.0448 per hour) plus the tools server, a t3.large from this part on ($0.0896 per hour), in ap-south-1, only while they run. Growing the tools disk from 30 to 50 GiB adds about $1.82 a month (gp3, $0.0912 per GB-month). Nexus Community Edition is free. Stop both servers when you finish |
| 🎯 Result | ten stages: `SCM Checkout, Gitleaks Secret Scan, Semgrep SAST Scan, Set Version, OWASP Dependency Check, Unit Tests & Coverage, SonarQube SAST Analysis, SonarQube Quality Gate, Maven Build, Nexus Publish`. Branches publish a timestamped snapshot, main publishes a release `1.0.<build>` that can never be overwritten |
| 🧰 Needs | the state from [part 8](../08-dependency-check/README.md): OWASP Dependency-Check on main, both servers with their Elastic IPs |
| 🎬 Video | in the [course playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA), direct link added on release day |
| ✍️ Article | on [Dev.to](https://dev.to/sarvar_04), link added on release day |
| 🌐 Course page | [devsecops.sarvarnadaf.com/parts/nexus-artifacts](https://devsecops.sarvarnadaf.com/parts/nexus-artifacts/) |

**Measured in the recorded run (31 Dec 2026):** Nexus Repository CE 3.99.3, Jenkins 2.580.3 LTS, SonarQube 26.12. On the t3.medium tools server (3.7 GiB) SonarQube used 2.02 GiB; Nexus with its default settings was killed by the Linux kernel ("Out of memory: Killed process java") within seconds. In my two test runs the same command froze the whole server instead. After the change to t3.large (7.6 GiB): Nexus 1.90 GiB, SonarQube 1.97 GiB, 3.7 GiB still available. The tools disk grew from 30 to 50 GiB online, with no reboot. The Jenkins disk had 1.4 GB free (84%) before we cleaned old workspaces, 3.7 GB (55%) after. Branch build #1: all ten stages green, Nexus Publish 10.0 s, snapshot `1.0.1-20261231.051135-1`. Pull request #8 squash merged, main build #9 published release **1.0.9**. SHA-1 of the jar in Jenkins and in Nexus: both `24a138de3da0d853053eba5ea25d7aae48a198f8`. Uploading 1.0.9 again by hand: refused.

---

## 📸 Proof from the recording

Every screenshot in this lesson is a frame from the real recorded run, nothing staged.

| | |
|---|---|
| ![Killed](screenshots/14-kernel-oom-kill.png)<br><sub>4 GiB server: the kernel kills Nexus, out of memory</sub> | ![Both fit](screenshots/19-both-fit.png)<br><sub>t3.large: Nexus and SonarQube both fit</sub> |
| ![Ten stages](screenshots/45-main-ten-stages.png)<br><sub>main build #9: ten stages green</sub> | ![Release](screenshots/46-release-1-0-9.png)<br><sub>Release 1.0.9 in maven-releases</sub> |
| ![Same SHA-1](screenshots/48-sha1-identical.png)<br><sub>The same SHA-1 in Jenkins and Nexus</sub> | ![Refused](screenshots/49-redeploy-refused.png)<br><sub>Re-uploading a release: refused</sub> |

---

## 📁 What's in this folder

| File | What it is |
|---|---|
| [`code/nexus-publish-stage.groovy`](code/nexus-publish-stage.groovy) | the Nexus Publish stage to paste after Maven Build |
| [`code/pom-additions.xml`](code/pom-additions.xml) | what we add to `app/pom.xml`: two properties, `distributionManagement`, the flatten plugin |
| [`code/maven-settings.xml`](code/maven-settings.xml) | `ci/maven-settings.xml`: the Nexus login, read from environment variables |
| [`code/Jenkinsfile`](code/Jenkinsfile) | the full Jenkinsfile after this part, ten stages |
| [`screenshots/`](screenshots/) | 50 screenshots from the recorded run, one per step |

🎬 Watch the video, then follow the steps below. Every command is here, in the same order as on screen.

---

## 🧠 The words you need first

| Word | What it means |
|---|---|
| **Artifact** | the file a build produces. Here: `devsecops-course-site.jar` |
| **Artifact repository** | a server that stores artifacts with their version, for good. Nexus, JFrog Artifactory and AWS CodeArtifact are examples |
| **Release** | a fixed version like `1.0.9`. In Nexus it can never be replaced |
| **Snapshot** | a work in progress version like `1.0.1-SNAPSHOT`. Every upload gets its own timestamp and build number |
| **Hosted / proxy / group** | Nexus repository types: hosted stores your own files, proxy caches a public one (Maven Central), group joins several under one URL |
| **Least privilege** | give a user only the permissions its job needs. Our Jenkins user can add and read jars in two repositories, nothing else |
| **OOM killer** | when Linux runs out of memory and there is no swap, the kernel kills the biggest process to keep the server alive |

**Why not keep the jar in Jenkins?** Our Jenkinsfile keeps 20 builds (`buildDiscarder(logRotator(numToKeepStr: '20'))`). Build 21 deletes build 1 and its jar. Jenkins is a build server, not a storage system. An artifact repository keeps every tested version, with a version number other teams and later deployments can rely on.

![Keep 20 builds](screenshots/03-keep-20-builds.png)

---

## 1. Where Nexus runs, and check the server first

Start both servers and log in to Jenkins. main from part 8, nine stages, is where we left off.

![Where we left off](screenshots/01-where-we-left-off.png)

Nexus goes on the SonarQube server: many teams run tools like these on one shared tools server. Before adding anything to a server, look at what is free. EC2 console, select `sonarqube-server`, **Connect**, **EC2 Instance Connect**, **Connect**:

```bash
df -h /
free -h
sudo docker stats --no-stream --format "table {{.Name}}\t{{.MemUsage}}"
```

Measured: 30 GiB disk with 26 GB free, 3.7 GiB of memory, and SonarQube already using **2.02 GiB** of it.

![Memory before](screenshots/05-memory-before.png)
![SonarQube memory](screenshots/06-sonarqube-memory.png)

---

## 2. Grow the disk from 30 to 50 GiB, online

Nexus stores every jar forever, so its disk only grows. Grow it before it hurts. No downtime needed.

1. EC2 console, instance `sonarqube-server`, tab **Storage**, click the volume ID.
2. Select the volume, **Actions**, **Modify volume**, **Size (GiB)** `50`, **Modify**, confirm.

![Modify volume](screenshots/07-modify-volume-50.png)

The volume shows `modifying`, then `optimizing`. The server keeps running. Now the gotcha: the **disk** is bigger, but the **partition** and the **filesystem** are not yet.

```bash
lsblk        # nvme0n1 50G, but nvme0n1p1 still 30G
df -h /      # still 30G
```

![lsblk](screenshots/08-lsblk-disk-vs-partition.png)

Grow the partition, then the XFS filesystem (Amazon Linux 2023 uses XFS):

```bash
sudo growpart /dev/nvme0n1 1     # CHANGED: partition=1 ... new: size=...
sudo xfs_growfs -d /             # data blocks changed from ... to ...
df -h /                          # 50G
```

![50G](screenshots/10-df-50g.png)

You can modify the same volume again only after 6 hours, so pick the size once.

---

## 3. Open port 8081

EC2, **Security Groups**, `sonarqube-sg`, **Edit inbound rules**, **Add rule**: Custom TCP, port `8081`, source Anywhere-IPv4 (same as the rest of this course, to keep it simple), description `Nexus UI and API`, **Save rules**.

![8081](screenshots/11-inbound-8081.png)

---

## 4. Nexus with default settings: a real out of memory problem

This is the run command from the official Nexus Docker docs, pinned to 3.99.3:

```bash
sudo docker run -d -p 8081:8081 --name nexus -v nexus-data:/nexus-data sonatype/nexus3:3.99.3
free -h -s 5
```

By default Nexus 3.99.3 sizes itself to about 2.7 GB of heap plus 2.7 GB of direct memory. SonarQube already uses 2 GiB of our 3.7 GiB. In the recording, within seconds:

```bash
sudo docker ps -a --format "table {{.Names}}\t{{.Status}}"   # nexus   Exited (137)
sudo dmesg -T | grep -i 'killed process'                      # Out of memory: Killed process ... (java)
```

![Exited 137](screenshots/13-exited-137.png)
![OOM kill](screenshots/14-kernel-oom-kill.png)

Exit code 137 means the process was killed (128 + signal 9). `dmesg` shows who did it: the Linux kernel's OOM killer, because the server has no swap. In my test runs the same command sometimes **froze the whole server** instead: the terminal stopped, SonarQube stopped loading, and the EC2 status checks still said 2/2 passed. Same cause, different symptom. Watch memory, not only status checks.

**The real issue:** 4 GiB is not enough for SonarQube and Nexus together. Sonatype's documented minimum host for Nexus is 8 GB of RAM, and heap plus direct memory should stay within about two thirds of it.

---

## 5. The fix: t3.large

Same server, same disk, same Elastic IP:

1. **Instance state**, **Stop instance** (wait for `stopped`).
2. **Actions**, **Instance settings**, **Change instance type**, `t3.large` (2 vCPU, 8 GiB), **Change instance type**.
3. **Instance state**, **Start instance**, connect again.

![t3.large](screenshots/15-t3-large.png)

```bash
free -h        # 7.6Gi
sudo docker ps -a --format "table {{.Names}}\t{{.Status}}"   # sonarqube and sonar-db Up again (restart policy), nexus Exited
```

SonarQube came back by itself because it was started with a restart policy. Our first Nexus had none, so it stayed down. Remove it and its half set up data, and start Nexus properly sized:

```bash
sudo docker rm -f nexus && sudo docker volume rm nexus-data
sudo docker run -d --name nexus --restart unless-stopped -p 8081:8081 \
  -e INSTALL4J_ADD_VM_PARAMS="-Xms2g -Xmx2g -XX:MaxDirectMemorySize=2g" \
  -v nexus-data:/nexus-data sonatype/nexus3:3.99.3
until curl -s -o /dev/null -w '%{http_code}' localhost:8081/service/rest/v1/status | grep -q 200; do sleep 5; done; echo Nexus is up
free -h
sudo docker stats --no-stream --format "table {{.Name}}\t{{.MemUsage}}"
```

Measured: Nexus 1.90 GiB, SonarQube 1.97 GiB, 3.7 GiB still available.

![Both fit](screenshots/19-both-fit.png)

---

## 6. First login and the setup wizard

```bash
sudo docker exec nexus cat /nexus-data/admin.password; echo
```

This one-time password is deleted when you set your own. Open `http://<tools-server-ip>:8081`, log in as `admin` with it, **Get Started**:

1. **Set an admin password** (Nexus signs you out after this; log in again with the new one).
2. Welcome, **Next**. Accept the **EULA**, **Next**.
3. **Disable anonymous access** (nobody downloads without logging in), **Next**.
4. **Required base telemetry**: new in 3.99, tick "I understand this requirement and its impact", **Next**. If telemetry cannot be sent for 30 days, the instance becomes read only.
5. Public address: keep the default, **Finish**.

![Anonymous off](screenshots/21-wizard-anonymous-off.png)
![Telemetry](screenshots/22-wizard-telemetry.png)

I'm not hiding the demo passwords and IPs in this video because I delete everything right after recording, so they won't work. Create your own and use your own, and never share yours.

---

## 7. Releases vs snapshots

**Settings, Repositories.** Nexus comes with `maven-central` (a proxy that caches libraries from the internet), `maven-public` (a group of all of them), `maven-releases` and `maven-snapshots` (hosted, for our own jars).

Open `maven-releases`: **Version Policy: Release**, **Deployment Policy: Disable redeploy**. Once a version is in here, nobody can replace it. That's the whole point. Snapshots allow redeploy, because they are work in progress.

![Repositories](screenshots/23-repositories.png)
![Disable redeploy](screenshots/25-disable-redeploy.png)

---

## 8. A Nexus user for Jenkins, least privilege

**Settings, Roles, Create Role**: ID and name `jenkins-deployer`, **Edit Privileges**, filter and select exactly these six:

```
nx-repository-view-maven2-maven-releases-add
nx-repository-view-maven2-maven-releases-edit
nx-repository-view-maven2-maven-releases-read
nx-repository-view-maven2-maven-snapshots-add
nx-repository-view-maven2-maven-snapshots-edit
nx-repository-view-maven2-maven-snapshots-read
```

![6 privileges](screenshots/26-role-6-privileges.png)

**Settings, Users, Create Local User**: ID `jenkins`, a password, and only the role `jenkins-deployer`. This user can publish and read jars in two repositories. It cannot delete anything or change any setting.

![User jenkins](screenshots/27-user-jenkins.png)

---

## 9. Jenkins: the credential and NEXUS_URL

**Manage Jenkins, Credentials, System, Global credentials, Add Credentials**: Username with password, username `jenkins`, the password from step 8, ID `nexus-deployer`.

![Credential](screenshots/28-jenkins-credential.png)

**Manage Jenkins, System, Global properties, Environment variables**: name `NEXUS_URL`, value `http://<tools-server-ip>:8081`, **Save**.

![NEXUS_URL](screenshots/29-nexus-url-property.png)

---

## 10. On the Jenkins server: pull, branch, and a disk check

EC2 Instance Connect to `jenkins-server`:

```bash
cd devsecops-by-sarvar-nadaf
git switch main && git pull
git branch -d feat/dependency-check
git switch -c feat/nexus
```

Before building a new branch, check the Jenkins disk:

```bash
df -h /                                                        # 8.0G, 1.4G free, 84%
sudo du -sh /var/lib/jenkins/workspace/* | grep -v @tmp
```

![Jenkins disk](screenshots/30-jenkins-disk.png)

Jenkins keeps a workspace folder for every branch and pull request it ever built (the newer ones about 500 MB each) and never deletes them, even after the branch is merged and gone. Jenkins warns under 2 GiB free and takes the built-in node offline under 1 GiB (Manage Jenkins, Nodes, Free Disk Space). This part adds two more workspaces, so clean the old ones first. Their branches are merged and deleted, nothing is lost, main stays:

```bash
sudo bash -c 'cd /var/lib/jenkins/workspace && rm -rf *PR-* *_feat_* *_fix_*'
sudo ls /var/lib/jenkins/workspace
df -h /                                                        # 3.7G free, 55%
```

![After cleanup](screenshots/32-disk-after-cleanup.png)

---

## 11. The code: pom.xml, settings.xml, .gitignore and the stage

All of it is in [`code/`](code/). In `app/pom.xml` ([`pom-additions.xml`](code/pom-additions.xml)):

- `nexus.url`: Jenkins passes the real address with `-Dnexus.url=...`
- `project.build.outputTimestamp`: makes the build **reproducible**. Without it, `mvn deploy` rebuilds the jar with new timestamps inside, and the file in Nexus would not be byte for byte the file we tested
- `distributionManagement`: where `mvn deploy` publishes. A version ending in `-SNAPSHOT` goes to `maven-snapshots`, anything else to `maven-releases`
- `flatten-maven-plugin` 1.10.2: writes the real version instead of `${revision}` into the published pom, so other projects can use the jar

![distributionManagement](screenshots/34-distribution-management.png)

`ci/maven-settings.xml` holds the login for both repositories, read from environment variables, never written in the repo:

```xml
<server>
  <id>nexus-releases</id>
  <username>${env.NEXUS_USER}</username>
  <password>${env.NEXUS_PASS}</password>
</server>
```

![settings.xml](screenshots/36-maven-settings.png)

Add `.flattened-pom.xml` to `.gitignore` (the flatten plugin writes it). Then the stage after Maven Build ([`nexus-publish-stage.groovy`](code/nexus-publish-stage.groovy)):

```groovy
stage('Nexus Publish') {
  steps {
    dir('app') {
      withCredentials([usernamePassword(credentialsId: 'nexus-deployer', usernameVariable: 'NEXUS_USER', passwordVariable: 'NEXUS_PASS')]) {
        sh './mvnw -B -s ../ci/maven-settings.xml deploy -DskipTests -Drevision=$APP_VERSION -Dnexus.url=$NEXUS_URL'
      }
    }
  }
}
```

The tests already ran in Unit Tests & Coverage, so `-DskipTests`. No `-ntp` here, so the log shows every `Uploaded to nexus-...` line.

![Ten stages](screenshots/38-ten-stages.png)

```bash
git add -A && git status --short
git commit -m "ci: publish to Nexus (snapshots from branches, releases from main), reproducible jar"
git push -u origin feat/nexus
```

---

## 12. Branch build: a snapshot

The push triggers the branch build. All ten stages green, Nexus Publish took 10.0 s, and the console shows `Uploaded to nexus-snapshots: .../devsecops-course-site-1.0.1-20261231.051135-1.jar`.

![Published](screenshots/40-branch-build-published.png)

In Nexus, **Browse, maven-snapshots**, `com/sarvarnadaf/devsecops-course-site/1.0.1-SNAPSHOT`: every upload gets a timestamp and a build number.

![Snapshot](screenshots/41-snapshot-in-nexus.png)

---

## 13. Pull request #8, merge, and a release

GitHub, **Compare & pull request**, fill in What / Why / How it was tested, **Create pull request**. Both checks green, **Squash and merge**, delete the branch.

![Checks green](screenshots/43-checks-green.png)

main build #9 runs all ten stages. On main the version has no `-SNAPSHOT`, so it publishes **release 1.0.9** to `maven-releases`. Nexus even shows other teams the `<dependency>` snippet to use it.

![Release](screenshots/46-release-1-0-9.png)
![Snippet](screenshots/47-dependency-snippet.png)

Is it really the jar we tested? Compare the checksums:

```bash
sudo sha1sum /var/lib/jenkins/workspace/devsecops_main*/app/target/devsecops-course-site.jar
curl -s -u jenkins:<password> http://<tools-server-ip>:8081/repository/maven-releases/com/sarvarnadaf/devsecops-course-site/1.0.9/devsecops-course-site-1.0.9.jar.sha1; echo
```

Both print `24a138de3da0d853053eba5ea25d7aae48a198f8`.

![Identical](screenshots/48-sha1-identical.png)

---

## 14. Break it: re-upload a release

A teammate thinks release 1.0.9 needs a quick fix, rebuilds the jar on their laptop and uploads it by hand: **Upload, maven-releases**, group `com.sarvarnadaf`, artifact `devsecops-course-site`, version `1.0.9`, the jar, **Upload Component**:

```
Upload failed: maven-releases/com/sarvarnadaf/devsecops-course-site/1.0.9/devsecops-course-site-1.0.9.jar - cannot be updated as asset already exists and redeploy is not allowed
```

![Refused](screenshots/49-redeploy-refused.png)

Exactly what we want. If a release could change, nobody would know which jar is running in production. Got a fix? Make a new version. Our pipeline does that for us: every main build gets a new number.

---

## 15. Stop both servers

EC2, select `jenkins-server` and `sonarqube-server`, **Instance state**, **Stop instance**. Elastic IPs and disks stay. While stopped you still pay a little for the EBS disks and the public IPv4 addresses, but not for the instances.

---

## 🛠️ Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| Nexus container `Exited (137)`, `dmesg`: Out of memory, Killed process java | 4 GiB server, SonarQube already uses 2 GiB, Nexus defaults to about 2.7 GB heap + 2.7 GB direct memory | t3.large (8 GiB) and `-Xms2g -Xmx2g -XX:MaxDirectMemorySize=2g` |
| The whole server freezes, terminal and SonarQube stop answering, status checks still 2/2 | same as above, memory ran out before the OOM killer acted | stop the instance (took about 4 minutes in my tests), then the same fix |
| `df` still shows 30G after modifying the volume | only the EBS volume grew | `sudo growpart /dev/nvme0n1 1` then `sudo xfs_growfs -d /` |
| `mvn deploy` publishes a jar with a different SHA-1 than the tested one | the jar is repackaged with new timestamps | `project.build.outputTimestamp` in the pom (reproducible build) |
| Re-upload refused: "redeploy is not allowed" | releases are immutable in `maven-releases` | make a new version, never overwrite |
| Jenkins disk almost full, builds may stop | old branch and PR workspaces are never deleted | delete merged branch workspaces; Jenkins takes the node offline under 1 GiB free |
| Nexus signs you out in the setup wizard | changing the admin password ends the session | log in again with the new password, the wizard continues |

---

## 📸 More screenshots from the recording

| | |
|---|---|
| ![Jar inside jenkins](screenshots/02-jar-inside-jenkins.png)<br><sub>Jar inside jenkins</sub> | ![Disk before](screenshots/04-disk-before.png)<br><sub>Disk before</sub> |
| ![Df still 30G](screenshots/09-df-still-30g.png)<br><sub>Df still 30G</sub> | ![Nexus default run](screenshots/12-nexus-default-run.png)<br><sub>Nexus default run</sub> |
| ![8gib after](screenshots/16-8gib-after.png)<br><sub>8gib after</sub> | ![Nexus right sized](screenshots/17-nexus-right-sized.png)<br><sub>Nexus right sized</sub> |
| ![Nexus is up](screenshots/18-nexus-is-up.png)<br><sub>Nexus is up</sub> | ![First admin password](screenshots/20-first-admin-password.png)<br><sub>First admin password</sub> |
| ![Version policy release](screenshots/24-version-policy-release.png)<br><sub>Version policy release</sub> | ![Workspaces](screenshots/31-workspaces.png)<br><sub>Workspaces</sub> |
| ![Pom properties](screenshots/33-pom-properties.png)<br><sub>Pom properties</sub> | ![Flatten plugin](screenshots/35-flatten-plugin.png)<br><sub>Flatten plugin</sub> |
| ![Nexus publish stage](screenshots/37-nexus-publish-stage.png)<br><sub>Nexus publish stage</sub> | ![Push](screenshots/39-push.png)<br><sub>Push</sub> |
| ![Compare pr](screenshots/42-compare-pr.png)<br><sub>Compare pr</sub> | ![Merged](screenshots/44-merged.png)<br><sub>Merged</sub> |
| ![Servers stopping](screenshots/50-servers-stopping.png)<br><sub>Servers stopping</sub> |   |

---

## ➡️ Next

Part 10: Docker. We package the app as an image and lint the Dockerfile with Hadolint. Before that part I grow the Jenkins disk, because images need space.

All code is in this repo, and every step is in the Dev.to article. Links are in the video description. Questions? Comment on the video.
