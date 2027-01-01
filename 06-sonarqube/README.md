# 🔍 SonarQube and the Quality Gate: a reviewer that reads every line, and a gate that can stop the pipeline

> Part 6 of **DevSecOps by Sarvar Nadaf**. Until now our pipeline checked secrets, ran unit tests and built the jar. Nobody read the code itself. Today SonarQube gets its own server, set up the way real teams do it, and Jenkins sends it every build. Then we add our own quality gate, watch it fail the pipeline, fix the security issues, tune the gate to a level the team can actually meet, and merge. Our stage names also get a makeover, live.

| | |
|---|---|
| ⏱️ Time | about 30 minutes (a long one, watch at 1.5x or 2x if you like) |
| 💰 Cost | two t3.medium servers in ap-south-1 (Jenkins from part 1 and the new SonarQube server), $0.0448 per hour each, plus a 30 GiB gp3 disk. Stop both when you are done |
| 🎯 Result | `SCM Checkout, Gitleaks Secret Scan, Set Version, Unit Tests & Coverage, SonarQube SAST Analysis, SonarQube Quality Gate, Maven Build` on every build. A failed gate stops the pipeline before the jar is built |
| 🧰 Needs | the state from [part 5](../05-unit-tests/README.md): unit tests and JaCoCo coverage on main, the clone on the Jenkins server |
| 🎬 Video | in the [course playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA), direct link added on release day |
| ✍️ Article | on [Dev.to](https://dev.to/sarvar_04), link added on release day |
| 🌐 Course page | [devsecops.sarvarnadaf.com/parts/sonarqube-quality-gate](https://devsecops.sarvarnadaf.com/parts/sonarqube-quality-gate/) |

**Measured in the recorded run:** SonarQube Community Build 26.12.0.136340 with PostgreSQL 18 (Docker), Jenkins 2.580.3 LTS, SonarQube Scanner plugin 2.19.1, sonar-maven-plugin 5.9.0.7382, Java 21. First analysis: 4 bugs, 3 vulnerabilities, 13 code smells, 83.3% coverage, 3.9% duplications, 32 unit tests. Our strict gate failed build #2 on 4 conditions, and Maven Build never ran. After the fix and a tuned gate: build #3 passed with 0 vulnerabilities and security rating A. Pull request #5 squash merged, main build #6 green with all seven stages (Unit Tests & Coverage 29 s, SonarQube SAST Analysis 21 s, Quality Gate 202 ms).

---

## 📸 Proof from the recording

Every screenshot in this lesson is a frame from the real recorded run on 29 Dec 2026, nothing staged.

| | |
|---|---|
| ![SonarQube status UP](screenshots/10-status-up.png)<br><sub>SonarQube 26.12.0.136340 says UP</sub> | ![Dashboard, first analysis](screenshots/26-dashboard.png)<br><sub>First analysis: 4 bugs, 3 vulnerabilities, 13 code smells, 83.3% coverage</sub> |
| ![Gate failed in Stage View](screenshots/31-gate-failed.png)<br><sub>Build #2: the gate fails, Maven Build never runs</sub> | ![4 conditions failed](screenshots/33-failed-conditions.png)<br><sub>SonarQube: 4 conditions failed</sub> |
| ![Gate passed](screenshots/36-gate-passed.png)<br><sub>Build #3: passed, 0 vulnerabilities, security A</sub> | ![main with seven stages](screenshots/39-main-seven-stages.png)<br><sub>main build #6 after PR #5: all seven stages green</sub> |

---

## 📁 What's in this folder

| File | What it is |
|---|---|
| [`code/sonarqube-stages.groovy`](code/sonarqube-stages.groovy) | the two SonarQube stages to paste before Maven Build |
| [`code/Jenkinsfile`](code/Jenkinsfile) | the full Jenkinsfile after this part, with the new stage names |
| [`code/SonarPractice.java`](code/SonarPractice.java) | the practice class with mistakes on purpose (weak crypto, copy and paste, messy code) |
| [`code/SonarPracticeTest.java`](code/SonarPracticeTest.java) | one test for it, so coverage has something to measure |
| [`code/solutions/SonarPractice.java`](code/solutions/SonarPractice.java) | homework solution: every finding fixed |
| [`screenshots/`](screenshots/) | 41 screenshots from the recorded run, one per step |

🎬 Watch the video, then follow the steps below. Every command is here, in the same order as on screen.

> 🔐 **About the visible tokens and passwords.** The SonarQube token, the webhook secret and the passwords you see are demo values. I deleted them right after recording, so they do not work. Create your own and never share yours.

---

## 🧠 The words you need first

| Word | What it means |
|---|---|
| **SAST** | Static Application Security Testing: reading the source code to find problems, without running it |
| **Bug** | code that will probably break or do the wrong thing at runtime (Reliability rating) |
| **Vulnerability** | code an attacker could use, like a weak cipher (Security rating) |
| **Code smell** | it works, but it is hard to read or change. Tomorrow's bugs (Maintainability rating) |
| **Security hotspot** | code a human should review for security. In this version SonarQube reports these findings as vulnerabilities instead, so the hotspot count shows 0 and "Deprecated" |
| **Coverage** | how much code the unit tests run. SonarQube reads it from the JaCoCo report of part 5 |
| **Duplications** | copy pasted blocks. Fix one copy, forget the other, and you have a bug |
| **Accepted issue** | an issue the team reviewed and decided to keep, with a written reason |
| **Ratings A to E** | A is best. Reliability D means at least one critical bug, Security D at least one critical vulnerability |
| **Quality profile** | the list of rules SonarQube checks for a language |
| **Quality gate** | a set of conditions. Break one and the gate fails, and our pipeline stops |
| **New code vs overall code** | new code is what changed since a reference point; overall code is the whole project |

---

## 1. A new EC2 server for SonarQube

SonarQube runs Elasticsearch inside it, plus a database, so it gets its own server. Never put it on the Jenkins server.

**EC2 console, Launch instances:**

| Setting | Value | Why |
|---|---|---|
| Name | `sonarqube-server` | |
| AMI | Amazon Linux 2023 | same as Jenkins |
| Instance type | `t3.medium` (2 vCPU, 4 GiB) | 2 GiB is too small for Elasticsearch plus a database |
| Key pair | proceed without a key pair | we connect with EC2 Instance Connect in the browser |
| Security group | new: `sonarqube-sg`, SSH 22 and Custom TCP **9000** from anywhere | 9000 is the SonarQube web port. (Course rule: open to keep it simple. In a real team, allow only your VPN and the Jenkins server) |
| Storage | **30 GiB** gp3 | search indexes and the database grow with every analysis. 8 GiB fills up |

![Launch summary](screenshots/01-launch-summary.png)

| | |
|---|---|
| ![Port 9000 in the security group](screenshots/02-port-9000.png) | ![30 GiB of storage](screenshots/03-disk-30gib.png) |

### Elastic IP

Jenkins will call SonarQube by IP and SonarQube calls Jenkins back, so the IP must not change after a stop and start. **EC2, Elastic IPs, Allocate, then Actions, Associate** to `sonarqube-server`.

![Elastic IP associated](screenshots/04-eip-associate.png)

> ⚠️ When you associate, double check you picked the SonarQube server. Associating to the Jenkins server would replace Jenkins' own Elastic IP.

---

## 2. Kernel setting, Docker, PostgreSQL and SonarQube

Connect with **EC2 Instance Connect**.

### 2.1 Memory maps for Elasticsearch

```bash
echo "vm.max_map_count=524288" | sudo tee /etc/sysctl.d/99-sonarqube.conf
sudo sysctl --system | grep max_map
```

Expected: `vm.max_map_count = 524288`. SonarQube does not start without it. The file in `/etc/sysctl.d/` makes it survive a reboot.

![vm.max_map_count](screenshots/05-max-map-count.png)

### 2.2 Docker

```bash
sudo dnf install -y docker
sudo systemctl enable --now docker && systemctl is-active docker
```

Expected: `active`. Real teams run SonarQube from the official image: the same version everywhere and easy upgrades.

![Docker active](screenshots/06-docker-active.png)

### 2.3 Network and volumes

```bash
sudo docker network create sonarnet
for v in sonarqube_data sonarqube_extensions sonarqube_logs postgres_data; do sudo docker volume create $v; done
```

Named volumes keep the data when a container is replaced during an upgrade.

![Network and volumes](screenshots/07-network-volumes.png)

### 2.4 PostgreSQL 18

SonarQube's built in H2 database is for tests only. Production needs a real database.

```bash
sudo docker run -d --name sonar-db --network sonarnet --restart unless-stopped \
  -e POSTGRES_USER=sonar -e POSTGRES_PASSWORD=SonarDb-Demo-2026 -e POSTGRES_DB=sonarqube \
  -v postgres_data:/var/lib/postgresql postgres:18-alpine
```

> PostgreSQL 18 images keep data under `/var/lib/postgresql` (not `.../data` like older versions).

![PostgreSQL running](screenshots/08-postgres.png)

### 2.5 SonarQube Community Build, pinned

```bash
sudo docker run -d --name sonarqube --network sonarnet --restart unless-stopped -p 9000:9000 \
  --ulimit nofile=131072:131072 --ulimit nproc=8192:8192 \
  -e SONAR_JDBC_URL=jdbc:postgresql://sonar-db:5432/sonarqube \
  -e SONAR_JDBC_USERNAME=sonar -e SONAR_JDBC_PASSWORD=SonarDb-Demo-2026 \
  -v sonarqube_data:/opt/sonarqube/data -v sonarqube_extensions:/opt/sonarqube/extensions \
  -v sonarqube_logs:/opt/sonarqube/logs sonarqube:26.12.0.136340-community
```

| Part | Why |
|---|---|
| `sonarqube:26.12.0.136340-community` | an exact version, never `latest`. Upgrades happen when you decide |
| `--ulimit nofile / nproc` | file and process limits Elasticsearch needs |
| `SONAR_JDBC_*` | the database address and login; `sonar-db` resolves inside `sonarnet` |
| `--restart unless-stopped` | comes back after a reboot |

![SonarQube image pinned](screenshots/09-sonarqube-pinned.png)

### 2.6 Wait until it is UP

```bash
until curl -s localhost:9000/api/system/status | grep -q UP; do sleep 5; done; curl -s localhost:9000/api/system/status; echo
```

Expected: `{"id":"...","version":"26.12.0.136340","status":"UP"}`. The first start takes a minute or two while it creates the database tables.

![Status UP](screenshots/10-status-up.png)

---

## 3. SonarQube setup, like a real team

Open `http://<SONARQUBE_ELASTIC_IP>:9000`, log in with `admin` / `admin`, and set a new password right away.

![First login](screenshots/11-first-login.png)

### 3.1 Standard Experience

**Administration, Configuration, General Settings, Mode: Standard Experience, Save.** SonarQube has two modes. MQR (the new one) groups issues by software qualities. Standard uses the classic words every team uses: bugs, vulnerabilities, code smells. We use Standard for learning.

![Standard Experience](screenshots/12-standard-mode.png)

### 3.2 Private projects by default

**Administration, Projects, Management, Default visibility of new projects: Private.** Code is private in real teams.

![Private by default](screenshots/13-private-default.png)

### 3.3 Our own quality profile

**Quality Profiles, Create, Extend an existing quality profile:** language Java, parent **Sonar way comprehensive**, name **`DevSecOps Java Profile`**. Then the profile's menu, **Set as Default**.

Extending, not copying: you can turn rules on or off in your profile, and you still get SonarQube's rule updates from the parent.

![DevSecOps Java Profile as default](screenshots/14-quality-profile.png)

### 3.4 The project

**Projects, Create project, Local project:**

| Field | Value |
|---|---|
| Display name | `DevSecOps by Sarvar Nadaf` (the same name our app has in Maven) |
| Project key | `devsecops-course-site` (the Jenkinsfile uses this key) |
| Main branch | `main` |
| New code | follows the instance's default (previous version) |

SonarQube offers a Jenkins tutorial here. We do the same steps by hand so you understand each one.

![Project created](screenshots/15-project.png)

### 3.5 A project analysis token

**My Account, Security, Generate Tokens:** name `jenkins`, type **Project Analysis Token**, project `DevSecOps by Sarvar Nadaf`, expires in **30 days**, Generate, copy it.

A project token can only analyse this one project. If it leaks, the damage is small, and it expires on its own.

![Token generated](screenshots/16-token.png)

### 3.6 Webhook back to Jenkins

**Administration, Configuration, Webhooks, Create:**

| Field | Value |
|---|---|
| Name | `jenkins` |
| URL | `http://<JENKINS_ELASTIC_IP>:8080/sonarqube-webhook/` |
| Secret | a random string (Jenkins checks it, so only our SonarQube can report a result) |

When an analysis finishes, SonarQube calls this URL with the quality gate result. That is what the Quality Gate stage waits for. Use Jenkins' public Elastic IP: SonarQube refuses webhooks to private addresses.

![Webhook](screenshots/17-webhook.png)

---

## 4. Jenkins: plugin, credentials, server

Log in to Jenkins (start the server first, same Elastic IP as last time).

### 4.1 SonarQube Scanner plugin

**Manage Jenkins, Plugins, Available plugins**, search `SonarQube Scanner`, Install. No restart needed.

![SonarQube Scanner plugin installed](screenshots/18-scanner-plugin.png)

### 4.2 Two credentials

**Manage Jenkins, Credentials, System, Global, Add credentials**, kind **Secret text**, twice:

| ID | Secret |
|---|---|
| `sonarqube-token` | the token from 3.5 |
| `sonarqube-webhook-secret` | the webhook secret from 3.6 |

The token lives in Jenkins, never in the Jenkinsfile.

![Credentials](screenshots/19-credentials.png)

### 4.3 The SonarQube server

**Manage Jenkins, System, SonarQube servers:** tick **Environment variables**, Add SonarQube:

| Field | Value |
|---|---|
| Name | `sonarqube` (the Jenkinsfile uses this name) |
| Server URL | `http://<SONARQUBE_ELASTIC_IP>:9000` |
| Server authentication token | `sonarqube-token` |
| Advanced, Webhook Secret | `sonarqube-webhook-secret` |

Save.

![SonarQube server in Jenkins](screenshots/20-sonar-server.png)

---

## 5. Code: clearer stage names, two new stages, practice code

EC2 Instance Connect to the **Jenkins** server:

```bash
cd devsecops-by-sarvar-nadaf
git switch main && git pull
git branch -d feat/unit-tests          # the squash merge warning is expected
git switch -c feat/sonarqube
```

### 5.1 Rename the stages, live

"Version", version of what? A stage name should say which tool runs and what it does, so someone new can read the pipeline like a sentence.

```bash
grep -n "stage('" Jenkinsfile
nano Jenkinsfile
```

| Before | After |
|---|---|
| Checkout | **SCM Checkout** |
| Secret scan | **Gitleaks Secret Scan** |
| Version | **Set Version** |
| Unit tests | **Unit Tests & Coverage** |
| Build | **Maven Build** |

In nano: `Ctrl+\` (replace), type the old name, Enter, the new name, Enter, `A` (all).

![Renamed stages](screenshots/21-rename-stages.png)

### 5.2 The two SonarQube stages

Paste [`code/sonarqube-stages.groovy`](code/sonarqube-stages.groovy) right **before** `stage('Maven Build')`:

```groovy
    stage('SonarQube SAST Analysis') {
      // SonarQube reads the code, the test results and the JaCoCo coverage from the stage above
      steps {
        dir('app') {
          withSonarQubeEnv('sonarqube') {
            sh './mvnw -B -ntp org.sonarsource.scanner.maven:sonar-maven-plugin:5.9.0.7382:sonar -Dsonar.projectKey=devsecops-course-site -Drevision=$APP_VERSION'
          }
        }
      }
    }

    stage('SonarQube Quality Gate') {
      // wait for SonarQube's verdict (sent by its webhook); a failed gate stops the pipeline here
      steps {
        timeout(time: 5, unit: 'MINUTES') {
          waitForQualityGate abortPipeline: true
        }
      }
    }
```

| Line | What it does |
|---|---|
| `withSonarQubeEnv('sonarqube')` | loads the server URL and token we saved in Jenkins. No secret in the file |
| `sonar-maven-plugin:5.9.0.7382:sonar` | the scanner, pinned. It reads code, `target/surefire-reports` and the JaCoCo XML |
| `-Drevision=$APP_VERSION` | SonarQube shows the same version as the Jenkins build |
| `waitForQualityGate abortPipeline: true` | waits for the webhook; a failed gate fails the build |
| `timeout 5 minutes` | never hang forever if the webhook does not arrive |

Why before Maven Build? Don't spend time packaging code that fails the gate.

```bash
grep -n "stage('" Jenkinsfile
```

![Seven stages](screenshots/22-new-stages.png)

### 5.3 Practice code with mistakes on purpose

Our app is pretty clean, so the dashboard would be mostly zeros. A small practice class has planted mistakes so every measure has something to show. Nothing in the app calls it.

```bash
mkdir -p app/src/main/java/com/sarvarnadaf/devsecops/practice app/src/test/java/com/sarvarnadaf/devsecops/practice
nano app/src/main/java/com/sarvarnadaf/devsecops/practice/SonarPractice.java
nano app/src/test/java/com/sarvarnadaf/devsecops/practice/SonarPracticeTest.java
```

Content: [`code/SonarPractice.java`](code/SonarPractice.java) and [`code/SonarPracticeTest.java`](code/SonarPracticeTest.java).

![Practice code](screenshots/23-practice-code.png)

### 5.4 Commit and push

```bash
git add -A && git status --short
git commit -m "ci: SonarQube analysis and quality gate, clearer stage names"
git push -u origin feat/sonarqube
```

The pre-commit Gitleaks hook from part 3 runs first: `no leaks found`.

![Push](screenshots/24-push.png)

---

## 6. First analysis: why did the gate pass?

Branch build #1 is green and the **SonarQube Quality Gate** stage passed. Hmm. That is the default gate, **Sonar way**: it only checks **new code**, and on the very first analysis nothing is new yet. So everything passes. We fix that in step 8.

![First build, gate passed](screenshots/25-first-gate-passed.png)

---

## 7. Reading the dashboard

Click the SonarQube link on the build page, then **Overall Code**.

![Dashboard](screenshots/26-dashboard.png)

| Measure | First analysis | What it tells you |
|---|---|---|
| Bugs | 4, rating D | runtime problems; integer division losing decimals is one |
| Vulnerabilities | 3, rating D | the DES cipher and TLS 1.0 |
| Code Smells | 13, rating A | messy code; the fix effort is small, so still A |
| Accepted issues | 0 (1 after step 7.2) | reviewed and kept, with a reason |
| Coverage | 83.3% | from JaCoCo, same report as part 5 |
| Duplications | 3.9% | the copy pasted `priceWithTax` |
| Security Hotspots | 0, Deprecated | reported as vulnerabilities in this version, nothing is hidden |

Also worth a click: **Code** (files with issues, coverage and duplications per folder), **Activity** (history with a graph), **Rules** (every rule with a bad and a good example), **Quality Profiles** (our profile is the DEFAULT).

### 7.1 Unit tests inside SonarQube

**Measures, Coverage, Unit tests: 32.** Every test from our pipeline.

![32 unit tests](screenshots/27-unit-tests.png)

### 7.2 Accept a false positive

**Issues**, the "unbound template variable" issue: we checked, it is fine in our app. Don't ignore it silently. Status, **Accept**, write the reason, Change status. Bugs go from 4 to 3, Accepted issues 1.

![Accept an issue with a reason](screenshots/28-accept-issue.png)

---

## 8. Our own gate: DevSecOps Quality Gate

**Quality Gates, Create**, name **`DevSecOps Quality Gate`**. It starts with SonarQube's four rules for new code. Add four on **overall code** (Add Condition, On Overall Code):

| Metric | Fails when |
|---|---|
| Coverage | is less than 85% |
| Reliability Rating | is worse than A |
| Security Rating | is worse than A |
| Duplicated Lines (%) | is greater than 3% |

![DevSecOps Quality Gate](screenshots/29-quality-gate.png)

Then the project, **Project Settings, Quality Gate, Always use a specific Quality Gate: DevSecOps Quality Gate**, Save.

![Assign the gate](screenshots/30-assign-gate.png)

### 8.1 Run it again: red

**Build Now** on `feat/sonarqube`. Build #2: **SonarQube Quality Gate** fails and **Maven Build** never runs.

![Gate failed in Stage View](screenshots/31-gate-failed.png)

The console says why:

```
SonarQube task '...' completed. Quality gate is 'ERROR'
ERROR: Pipeline aborted due to quality gate failure: ERROR
```

![Pipeline aborted](screenshots/32-console-aborted.png)

And SonarQube: **4 conditions failed**: reliability, security, coverage and duplications.

![4 conditions failed](screenshots/33-failed-conditions.png)

---

## 9. Fix what matters, tune the rest

Real life: fix the most important problem first, and agree a realistic gate with the team.

### 9.1 Security first

```bash
nano app/src/main/java/com/sarvarnadaf/devsecops/practice/SonarPractice.java
```

| Before | After |
|---|---|
| `Cipher.getInstance("DES")` | `Cipher.getInstance("AES/GCM/NoPadding")` |
| `SSLContext.getInstance("TLSv1")` | `SSLContext.getInstance("TLSv1.3")` |

![Strong crypto](screenshots/34-fix-crypto.png)

### 9.2 A gate the team can pass

A gate nobody can pass gets switched off. Keep security strict, set the rest to where the team is today, then raise it step by step:

| Metric | Strict | Tuned |
|---|---|---|
| Security Rating | worse than A | **worse than A** (unchanged) |
| Reliability Rating | worse than A | worse than D |
| Coverage | less than 85% | less than 80% |
| Duplicated Lines (%) | greater than 3% | greater than 5% |

![Tuned gate](screenshots/35-tuned-gate.png)

```bash
git commit -am "fix: strong cipher (AES/GCM) and TLS 1.3 in the practice code"
git push
```

Build #3: green. SonarQube: **Passed**, vulnerabilities 0, security A. The bugs and smells are still there on purpose: they are your homework.

![Gate passed](screenshots/36-gate-passed.png)

---

## 10. Pull request #5, squash merge, main

Open the pull request from the GitHub banner, fill the template, Create. The PR build runs all seven stages, the checks pass, **Squash and merge**, **Delete branch**.

| | |
|---|---|
| ![Pull request #5](screenshots/37-pull-request.png) | ![Merged](screenshots/38-merged.png) |

main build #6, all green:

| SCM Checkout | Gitleaks Secret Scan | Set Version | Unit Tests & Coverage | SonarQube SAST Analysis | SonarQube Quality Gate | Maven Build |
|---|---|---|---|---|---|---|
| 1 s | 1 s | 173 ms | 29 s | 21 s | 202 ms | 10 s |

![main with seven stages](screenshots/39-main-seven-stages.png)

Read it like a sentence: check out the code, scan for secrets, set the version, run the tests, let SonarQube read the code, pass its gate, then build.

![Read it like a sentence](screenshots/40-proof.png)

### Stop both servers

EC2 console, select `jenkins-server` and `sonarqube-server`, **Instance state, Stop instance**. The Elastic IPs stay, so next time everything has the same address. (An Elastic IP on a stopped instance is billed per hour, so release it when you finish the course.)

![Both servers stopping](screenshots/41-servers-stopped.png)

---

## 🏠 Homework

Fix the remaining 3 bugs and 13 code smells in `SonarPractice.java`, push, and watch the numbers drop. Then raise the gate back to reliability A. The solution is in [`code/solutions/SonarPractice.java`](code/solutions/SonarPractice.java).

---

## 🛠️ Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| SonarQube container exits, log says `max virtual memory areas vm.max_map_count [65530] is too low` | the kernel setting is missing | step 2.1 |
| Quality Gate stage waits until the 5 minute timeout | the webhook did not reach Jenkins | URL must be Jenkins' **public** IP with `/sonarqube-webhook/` and the trailing slash; port 8080 open in Jenkins' security group; same secret on both sides |
| The gate passes on the very first analysis | Sonar way only checks new code | your own gate with overall code conditions (step 8) |
| PostgreSQL 18 container keeps restarting with an old volume | 18 expects data under `/var/lib/postgresql` | mount the volume there, not at `.../data` |
| Security Hotspots shows 0 and "Deprecated" | Standard Experience in this version reports them as vulnerabilities | nothing to fix, read the Vulnerabilities card |

---

## ➡️ Next

[Part 7](../07-semgrep/README.md): **Semgrep**, a second pair of eyes on our own code, with security rules written by the community.

📺 Video and ✍️ article links are in the YouTube description. Questions? Comment on the video.

All code is in this repo, and every step is in the Dev.to article. Links are in the video description. Questions? Comment on the video.
