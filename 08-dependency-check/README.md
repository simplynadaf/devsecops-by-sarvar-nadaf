# 📦 OWASP Dependency-Check: every library we use, checked for known vulnerabilities

> Part 8 of **DevSecOps by Sarvar Nadaf**. Gitleaks, Semgrep and SonarQube read the code we write. But most of the code inside our app is not ours: Spring, Jackson, Tomcat, and every library they pull in. Today **OWASP Dependency-Check** checks all of them against the NVD, the public list of known vulnerabilities. It gets its own stage, a free NVD API key stored as a Jenkins secret, and a Jenkins plugin that shows every vulnerability by severity. Then a teammate adds Log4j 2.14.1, the famous Log4Shell version, and the pipeline goes red before the tests even start. We upgrade, go green, and merge.

| | |
|---|---|
| ⏱️ Time | about 13 minutes (watch at 1.5x or 2x if you like) |
| 💰 Cost | the two t3.medium servers from part 6 (Jenkins and SonarQube) in ap-south-1, $0.0448 per hour each while they run. The NVD API key and Dependency-Check are free. Stop both servers when you finish |
| 🎯 Result | `SCM Checkout, Gitleaks Secret Scan, Semgrep SAST Scan, Set Version, OWASP Dependency Check, Unit Tests & Coverage, SonarQube SAST Analysis, SonarQube Quality Gate, Maven Build` on every build. A library with a CVSS score of 7 or more stops the pipeline before the tests, SonarQube and the build |
| 🧰 Needs | the state from [part 7](../07-semgrep/README.md): Semgrep on main, both servers with their Elastic IPs, and a free [NVD API key](https://nvd.nist.gov/developers/request-an-api-key) |
| 🎬 Video | in the [course playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA), direct link added on release day |
| ✍️ Article | on [Dev.to](https://dev.to/sarvar_04), link added on release day |
| 🌐 Course page | [devsecops.sarvarnadaf.com/parts/owasp-dependency-check](https://devsecops.sarvarnadaf.com/parts/owasp-dependency-check/) |

**Measured in the recorded run (30 Dec 2026):** dependency-check-maven 13.1.0, OWASP Dependency-Check Jenkins plugin 5.7.0, Jenkins 2.580.3 LTS. Branch build #1: green; the first NVD download took 4 min 40 s for 456,348 records (the whole stage 6 min 24 s), 0 known vulnerabilities. Build #2 with Log4j 2.14.1: red at OWASP Dependency Check in 23 s, 9 vulnerabilities (2 Critical, 7 Medium), 5 with a CVSS score of 7 or more, and none of the later stages ran. Build #3 with Log4j 2.26.1: green, the stage took 22 s. Pull request #7 squash merged, main build #8 (v1.0.8) green with all nine stages. The NVD key never appeared in any build log.

---

## 📸 Proof from the recording

Every screenshot in this lesson is a frame from the real recorded run, nothing staged.

| | |
|---|---|
| ![The stage](screenshots/14-nine-stages.png)<br><sub>Nine stages, OWASP Dependency Check after Set Version</sub> | ![Red at Dependency-Check](screenshots/20-red-at-dependency-check.png)<br><sub>Build #2: red at OWASP Dependency Check, nothing after it ran</sub> |
| ![Severity distribution](screenshots/22-severity-distribution.png)<br><sub>Every vulnerability by severity, inside Jenkins</sub> | ![Console](screenshots/21-console-cvss.png)<br><sub>The console: Log4Shell, CVE-2021-44228, CVSS 10.0</sub> |
| ![Trend](screenshots/27-trend-spike-then-zero.png)<br><sub>Build #3 after the upgrade: the trend spikes, then drops to zero</sub> | ![main with nine stages](screenshots/33-nine-stages-main.png)<br><sub>main build #8 after PR #7: all nine stages green</sub> |

---

## 📁 What's in this folder

| File | What it is |
|---|---|
| [`code/dependency-check-stage.groovy`](code/dependency-check-stage.groovy) | the OWASP Dependency Check stage to paste after Set Version |
| [`code/Jenkinsfile`](code/Jenkinsfile) | the full Jenkinsfile after this part, nine stages |
| [`code/log4j-vulnerable.xml`](code/log4j-vulnerable.xml) | the teammate's dependency, Log4j 2.14.1 (do not use) |
| [`code/log4j-fixed.xml`](code/log4j-fixed.xml) | the fix, Log4j 2.26.1 |
| [`screenshots/`](screenshots/) | 34 screenshots from the recorded run, one per step |

🎬 Watch the video, then follow the steps below. Every command is here, in the same order as on screen.

---

## 🧠 The words you need first

| Word | What it means |
|---|---|
| **Dependency** | a library our app uses, like Spring or Log4j. A **transitive** dependency is one a library pulls in by itself |
| **SCA** | Software Composition Analysis: checking the libraries you use, not the code you write |
| **CVE** | Common Vulnerabilities and Exposures: one public ID per known vulnerability, like `CVE-2021-44228` |
| **NVD** | the National Vulnerability Database, run by NIST in the US: every CVE with its scores and details |
| **CVSS** | the Common Vulnerability Scoring System: a score from 0 to 10. 7.0 to 8.9 is High, 9.0 to 10 is Critical |
| **NVD API key** | a free key from NIST that lets Dependency-Check download the NVD quickly instead of slowly |
| **OWASP Dependency-Check** | an open source SCA tool from OWASP: it finds every library, matches it to CVEs, and writes a report |
| **Log4Shell** | `CVE-2021-44228`, a CVSS 10.0 remote code execution bug in Log4j 2.14.1 and older. In December 2021 teams everywhere spent weeks patching it |

**Why another scanner?** Gitleaks looks for secrets, Semgrep and SonarQube read our own code. None of them knows that a library version has a published vulnerability. That is exactly what SCA does.

---

## 1. Get a free NVD API key

Dependency-Check downloads its data from the NVD. Without a key that download is very slow: in my testing the first try **failed** (NVD answered `429 Too Many Requests`), and a slowed-down second try took **48 minutes**. With a key it took about **4 minutes**.

1. Open [nvd.nist.gov/developers/request-an-api-key](https://nvd.nist.gov/developers/request-an-api-key).
2. Type your organization name and your email, pick the organization type, accept the terms, submit.
3. NIST emails you an activation link. Open it, confirm your email, and the page shows your key.

It is free and takes two minutes. Treat the key like a password: it goes into Jenkins as a secret, never into the Jenkinsfile or the repo.

![NVD](screenshots/02-nvd.png)

---

## 2. The OWASP Dependency-Check plugin

Start both servers (same Elastic IPs as last time) and log in to Jenkins. main from part 7, eight stages, is where we left off.

![Where we left off](screenshots/01-where-we-left-off.png)

**Manage Jenkins, Plugins, Available plugins**, search `dependency-check`, tick **OWASP Dependency-Check**, Install. No restart needed. The plugin only shows the results; the scan itself runs through Maven, so there is nothing to install on the server.

| | |
|---|---|
| ![Dependency-Check plugin](screenshots/03-dependency-check-plugin.png) | ![Installed](screenshots/04-plugin-installed.png) |

---

## 3. The NVD key as a Jenkins secret

**Manage Jenkins, Credentials, System, Global credentials, Add Credentials**:

| Field | Value |
|---|---|
| Kind | Secret text |
| Secret | your NVD API key (Jenkins shows dots) |
| ID | `nvd-api-key` |
| Description | `NVD API key for OWASP Dependency-Check` |

![Credential](screenshots/05-nvd-key-credential.png)

---

## 4. Disk check, pull, new branch

EC2 console, select `jenkins-server`, **Connect**, **Connect**. The NVD database takes about 250 MB on the server:

```bash
df -h /
```

In the recording: `8.0G` size, `2.8G` available. Plenty.

![Disk](screenshots/06-disk-space.png)

```bash
cd devsecops-by-sarvar-nadaf
git switch main && git pull
git branch -d feat/semgrep            # merged in part 7
git switch -c feat/dependency-check
```

| | |
|---|---|
| ![Pull main](screenshots/07-pull-main.png) | ![New branch](screenshots/08-new-branch.png) |

---

## 5. The OWASP Dependency Check stage

```bash
nano Jenkinsfile
```

Paste the stage right **above** `stage('Unit Tests & Coverage')`, so a bad library fails the build before the slower stages ([`code/dependency-check-stage.groovy`](code/dependency-check-stage.groovy)):

```groovy
    stage('OWASP Dependency Check') {
      // SCA: every library we use, and every library they pull in, checked against the NVD list of known vulnerabilities.
      // The NVD data is cached in Jenkins home and shared by every branch; the API key comes from a Jenkins credential.
      // failBuildOnCVSS=7: any High or Critical vulnerability fails this stage
      steps {
        dir('app') {
          withCredentials([string(credentialsId: 'nvd-api-key', variable: 'NVD_API_KEY')]) {
            sh '''./mvnw -B -ntp org.owasp:dependency-check-maven:13.1.0:check -Drevision=$APP_VERSION \
                 -DnvdApiKeyEnvironmentVariable=NVD_API_KEY -DdataDirectory=$JENKINS_HOME/dependency-check-data \
                 -DfailBuildOnCVSS=7 -Dformats=HTML,XML'''
          }
        }
      }
      post {
        // OWASP Dependency-Check plugin: every vulnerable library by severity, per build, plus a trend
        always {
          dependencyCheckPublisher pattern: 'app/target/dependency-check-report.xml'
          archiveArtifacts artifacts: 'app/target/dependency-check-report.html', allowEmptyArchive: true
        }
      }
    }
```

What each part does:

| Line | Why |
|---|---|
| `dependency-check-maven:13.1.0:check` | the official Maven plugin, pinned. It runs through `./mvnw`, nothing to install |
| `withCredentials(... 'nvd-api-key' ...)` | Jenkins hands the key to this step only, and masks it in the log |
| `-DnvdApiKeyEnvironmentVariable=NVD_API_KEY` | the plugin reads the key from the environment, so it is never on the command line. The `sh '''...'''` is single quoted, so Groovy never sees the key either |
| `-DdataDirectory=$JENKINS_HOME/dependency-check-data` | one NVD copy for every branch, kept between builds. Only the first build downloads it all |
| `-DfailBuildOnCVSS=7` | any vulnerability with a CVSS score of 7 or more (High or Critical) fails the stage |
| `dependencyCheckPublisher` in `post { always` | the plugin shows the report even when the stage is red, which is when you need it |

| | |
|---|---|
| ![Pinned](screenshots/09-stage-pinned.png) | ![Key](screenshots/10-stage-key.png) |
| ![Data directory](screenshots/11-stage-data-dir.png) | ![CVSS 7](screenshots/12-stage-cvss-7.png) |
| ![Report even when red](screenshots/13-stage-report.png) | |

```bash
grep -n "stage('" Jenkinsfile
```

![Nine stages](screenshots/14-nine-stages.png)

```bash
git add -A && git status --short
git commit -m "ci: OWASP Dependency-Check with the NVD key from Jenkins credentials"
git push -u origin feat/dependency-check
```

![Push](screenshots/15-push.png)

---

## 6. First build: the NVD download, then green

The first build downloads the whole NVD: 456,348 records in 4 min 40 s in the recording. The video skips most of it. Later builds only fetch the updates.

![NVD download](screenshots/16-nvd-download.png)

Branch build #1: green, **0** known vulnerabilities in our libraries.

![First build green](screenshots/17-first-build-green.png)

> 🧪 **From my testing:** without a key, the first download failed after 2.5 minutes with `NVD Returned Status Code: 429`. With `-DnvdApiDelay=12000` it finished, after 48 minutes. Get the key.

---

## 7. A teammate adds Log4j 2.14.1

A teammate needs audit logging and adds Log4j to `app/pom.xml`, right after the `spring-boot-starter-validation` dependency:

```bash
nano app/pom.xml
```

```xml
        <dependency>
            <groupId>org.apache.logging.log4j</groupId>
            <artifactId>log4j-core</artifactId>
            <version>2.14.1</version>
        </dependency>
```

![Log4j 2.14.1](screenshots/18-log4j-2-14-1.png)

```bash
git add -A && git status --short
git commit -m "feat: Log4j for audit logging"
git push
```

![Push](screenshots/19-push-break.png)

---

## 8. Red at OWASP Dependency Check

Build #2 fails at **OWASP Dependency Check** after 23 s. Unit Tests & Coverage, both SonarQube stages and Maven Build never ran.

![Red at Dependency-Check](screenshots/20-red-at-dependency-check.png)

The console says why:

```text
[ERROR] One or more dependencies were identified with vulnerabilities that have a CVSS score greater than or equal to '7.0':
[ERROR] log4j-core-2.14.1.jar (pkg:maven/org.apache.logging.log4j/log4j-core@2.14.1, ...): CVE-2021-44832(8.5), CVE-2021-44228(10.0), CVE-2026-34480(7.5), CVE-2021-45046(9.0), CVE-2026-34479(7.5)
```

![Console](screenshots/21-console-cvss.png)

On the build page, **Dependency-Check**: the severity bar (2 Critical in red, 7 Medium in amber), then every vulnerability with its library, CVE, severity and weakness. Click a row for the description, the scores and links to read more.

| | |
|---|---|
| ![Severity distribution](screenshots/22-severity-distribution.png) | ![Critical first](screenshots/23-critical-first.png) |

![Details](screenshots/24-vulnerability-details.png)

**Five fail the gate, but only two say Critical?** A CVE can have scores from different CVSS versions. The page groups by the NVD's main severity, while `failBuildOnCVSS` looks at the highest score of any version. For example `CVE-2021-44832` is Medium in CVSS v3 (6.6) but 8.5 in CVSS v2. Same CVEs, two ways to look at them.

> 💡 The archived `dependency-check-report.html` lists all 58 dependencies we scanned (27 unique). Download it from the build's artifacts and open it locally: inside Jenkins it looks broken, because Jenkins blocks the report's styles for safety.

---

## 9. The fix: upgrade to Log4j 2.26.1

Log4j 2.26.1 is the latest stable 2.x version, with no known High or Critical vulnerabilities at the time of recording. There is also a 3.0.0 beta, but it is a beta and still had known vulnerabilities in my testing, so we stay on the stable line.

```bash
nano app/pom.xml        # change 2.14.1 to 2.26.1
```

![Log4j 2.26.1](screenshots/25-log4j-2-26-1.png)

```bash
git add -A && git status --short
git commit -m "fix: Log4j 2.26.1, no known High or Critical vulnerabilities"
git push
```

![Push](screenshots/26-push-fix.png)

Build #3: all green, the stage took 22 s. The Dependency-Check Trend on the branch page shows the spike from build #2 and the drop back to zero.

![Trend](screenshots/27-trend-spike-then-zero.png)

---

## 10. Pull request #7, squash merge, main

Open the pull request from the GitHub banner, fill the template, Create. The checks pass (GitHub Actions and Jenkins), **Squash and merge**, the branch is deleted.

| | |
|---|---|
| ![Compare & pull request](screenshots/28-compare-pr.png) | ![Pull request #7](screenshots/29-pull-request.png) |
| ![Checks green](screenshots/30-checks-green.png) | ![Merged](screenshots/31-merged.png) |

main build #8 (v1.0.8), all green:

| SCM Checkout | Gitleaks Secret Scan | Semgrep SAST Scan | Set Version | OWASP Dependency Check | Unit Tests & Coverage | SonarQube SAST Analysis | SonarQube Quality Gate | Maven Build |
|---|---|---|---|---|---|---|---|---|
| 3 s | 2 s | 8 s | 0.1 s | 21 s | 32 s | 21 s | 1 s | 10 s |

![main green](screenshots/32-main-green.png)

Read it like a sentence: check out, scan for secrets, scan our code, set the version, check our libraries, test, let SonarQube judge it, and only then build.

![Nine stages on main](screenshots/33-nine-stages-main.png)

### Stop both servers

EC2 console, select `jenkins-server` and `sonarqube-server`, **Instance state, Stop instance**. The Elastic IPs stay.

![Both servers stopping](screenshots/34-servers-stopping.png)

---

## 🏠 Homework

1. Add `commons-text` version `1.9` (Text4Shell, `CVE-2022-42889`) to the pom, push, and read the Dependency-Check page. Then upgrade it to the latest version.
2. Download `dependency-check-report.html` from a build's artifacts and find the 27 unique libraries we use. How many did you know about?

---

## 🛠️ Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| `NVD Returned Status Code: 429` on the first build | no NVD API key, so NVD rate limits the download | get a free key (step 1) and store it as the `nvd-api-key` credential |
| `An NVD API Key was not provided` warning | the env var name does not match | `withCredentials(... variable: 'NVD_API_KEY')` and `-DnvdApiKeyEnvironmentVariable=NVD_API_KEY` must use the same name |
| Every build downloads the whole NVD again | the data directory is inside the workspace, or the workspace is wiped | `-DdataDirectory=$JENKINS_HOME/dependency-check-data` |
| A stack trace and `Findings exceed configured thresholds` in the log | thresholds with `stopBuild: true` on `dependencyCheckPublisher` | keep the gate in Maven (`-DfailBuildOnCVSS=7`), publish without `stopBuild` |
| The HTML report in Jenkins looks broken | Jenkins' Content Security Policy blocks its styles | download it and open it locally, or use the plugin's Dependency-Check page |
| A finding that does not apply to you (false positive) | the library was matched to the wrong product | add a suppression file with the reason (`-DsuppressionFile=...`), reviewed like code |

---

## ➡️ Next

Part 9: **Nexus**, a proper home for the jar we build.

📺 Video and ✍️ article links are in the YouTube description. Questions? Comment on the video.

All code is in this repo, and every step is in the Dev.to article. Links are in the video description. Questions? Comment on the video.
