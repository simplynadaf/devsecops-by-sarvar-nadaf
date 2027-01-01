# 📦 Maven build and versioning: every build gets a version, Jenkins keeps the jar

> Part 4 of **DevSecOps by Sarvar Nadaf**. Until now the pipeline checked out and scanned the code but never built it. Today the app gets a real version that comes from the pipeline: SNAPSHOT on branches, a release candidate on main. Jenkins keeps the jar with a fingerprint, and we publish our first GitHub release. And yes, Maven breaks first.

| | |
|---|---|
| ⏱️ Time | about 20 minutes |
| 💰 Cost | the Jenkins server from part 2, t3.medium: $0.0448 per hour |
| 🎯 Result | `Checkout, Secret scan, Version, Build` on every build; branch builds named `#N vX.Y.N-SNAPSHOT`, main builds `#N vX.Y.N`; a GitHub release with the jar |
| 🧰 Needs | the state from [part 3](../03-gitleaks/README.md): the Secret scan stage on main, the clone and pre-commit hook on the server |
| 🎬 Video | in the [course playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA), direct link added on release day |
| ✍️ Article | on [Dev.to](https://dev.to/sarvar_04), link added on release day |
| 🌐 Course page | [devsecops.sarvarnadaf.com/parts/maven-build](https://devsecops.sarvarnadaf.com/parts/maven-build/) |

**Measured in the recorded run:** Maven 3.9.16 (wrapper), Java 21, Spring Boot 4.2.1, Jenkins 2.580.3 LTS. Without a default, Maven failed with `'version' must be a constant version but is '${revision}'`. With `1.0.0-SNAPSHOT` as the default: `BUILD SUCCESS`, and `/actuator/info` reported `1.0.0-SNAPSHOT`. Branch build `#1 v1.0.1-SNAPSHOT` with the jar archived; main after the merge `#4 v1.0.4`; GitHub release `v1.0.4` with `devsecops-course-site.jar` attached. The branch showed up in Jenkins 17 seconds after `git push`.

---

## 📸 Proof from the recording

Every screenshot in this lesson is a frame from the real recorded run, nothing staged.

| | |
|---|---|
| ![No default version: Maven refuses to build](screenshots/04-version-must-be-constant.png)<br><sub>No default version: Maven refuses to build</sub> | ![The jar reports its own version](screenshots/07-jar-knows-its-version.png)<br><sub>The jar reports its own version</sub> |
| ![Branch build #1 v1.0.1-SNAPSHOT](screenshots/12-branch-build.png)<br><sub>Branch build #1 v1.0.1-SNAPSHOT</sub> | ![The jar, kept with the build and fingerprinted](screenshots/13-jar-kept.png)<br><sub>The jar, kept with the build and fingerprinted</sub> |
| ![main after PR #3: four stages, v1.0.4](screenshots/17-main-four-stages.png)<br><sub>main after PR #3: four stages, v1.0.4</sub> | ![GitHub release v1.0.4 with the jar attached](screenshots/20-release-v1-0-4.png)<br><sub>GitHub release v1.0.4 with the jar attached</sub> |

---

## 📁 What's in this folder

| File | What it is |
|---|---|
| [`code/version-and-build-stages.groovy`](code/version-and-build-stages.groovy) | the Version and Build stages to paste after Secret scan |
| [`code/pom-version.xml`](code/pom-version.xml) | the two `pom.xml` changes (`${revision}` and its default) |
| [`code/Jenkinsfile`](code/Jenkinsfile) | the full Jenkinsfile after this part |
| [`screenshots/`](screenshots/) | screenshots from the recorded run, one per step |

🎬 Watch the video, then follow the steps below. Every command is here, in the same order as on screen.

---

## 🧠 The words you need first

| Word | What it means |
|---|---|
| **Maven** | the build tool for Java: it downloads libraries, compiles, runs tests and packages the jar |
| **Maven wrapper** | `./mvnw` downloads the exact Maven version the project pins, so every machine builds the same way |
| **SNAPSHOT vs release** | `1.0.1-SNAPSHOT` is work in progress that can change; `1.0.4` is a release that never changes |
| **CI friendly version** | the version comes from the pipeline (`${revision}`), not typed into `pom.xml` by hand |
| **Artifact** | what a build produces and keeps: here the jar. Jenkins **fingerprints** it to track where it went |
| **GitHub release** | a tagged version of the repo with files attached, for anyone to download |

---

## 1. Where we left off, pull and branch

Start the server, log in to Jenkins: main runs **Checkout** and **Secret scan**. Then EC2 Instance Connect:

```bash
cd devsecops-by-sarvar-nadaf
git status
git switch main && git pull
git branch -d feat/gitleaks-secret-scan      # the squash merge warning is expected (see part 3)
git switch -c feat/maven-build
```

![Where we left off](screenshots/01-where-we-left-off.png)

## 2. The Maven wrapper pins Maven

```bash
cd app && ls
cat .mvn/wrapper/maven-wrapper.properties
```

```properties
distributionUrl=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.16/apache-maven-3.9.16-bin.zip
```

`mvnw` downloads exactly this Maven version the first time it runs. Your laptop, mine and Jenkins all build with the same Maven, and Jenkins only needs Java installed. No more "works on my machine".

![The Maven wrapper pins Maven 3.9.16](screenshots/02-maven-wrapper-pinned.png)

## 3. A CI friendly version, and the planned break

The pom had `<version>0.1.0</version>`, typed by hand: every build says the same version, so you cannot tell two jars apart. Maven's **CI friendly versions** let the version come from outside:

```bash
nano pom.xml
```

```xml
    <version>${revision}</version>
```

Build it locally before pushing anything:

```bash
./mvnw -B -ntp clean package -DskipTests
```

| Flag | Meaning |
|---|---|
| `-B` | batch mode, no interactive output |
| `-ntp` | no transfer progress, so no pages of download lines |
| `clean package` | delete `target/`, then compile and build the jar |
| `-DskipTests` | only for today: tests get their own stage in part 5 |

It fails:

```text
[ERROR]   'version' must be a constant version but is '${revision}'. @ line 16, column 14
[INFO] BUILD FAILURE
```

We told Maven to use `revision` but never said what it is when nobody passes one.

| | |
|---|---|
| ![The version typed by hand](screenshots/03-version-typed-by-hand.png) | ![version must be a constant](screenshots/04-version-must-be-constant.png) |
| <sub>`${revision}` instead of `0.1.0`.</sub> | <sub>The planned break.</sub> |

## 4. The fix: a SNAPSHOT default

```bash
nano pom.xml
```

Right under `<java.version>21</java.version>` in `<properties>`:

```xml
        <!-- Our version. Jenkins sets it per build: -Drevision=1.0.BUILD_NUMBER -->
        <revision>1.0.0-SNAPSHOT</revision>
```

`SNAPSHOT` is Maven's word for work in progress, not a release. Build again:

```bash
./mvnw -B -ntp clean package -DskipTests      # BUILD SUCCESS, target/devsecops-course-site.jar
```

| | |
|---|---|
| ![The revision default](screenshots/05-revision-default.png) | ![Build success](screenshots/06-build-success.png) |
| <sub>A default for developers.</sub> | <sub>BUILD SUCCESS, and the jar in `target/`.</sub> |

## 5. The jar knows its version

```bash
java -jar target/devsecops-course-site.jar --server.port=9090 > /tmp/app.log 2>&1 &
sleep 15; curl -s localhost:9090/actuator/info; echo
kill %1
```

```json
{"build":{"artifact":"devsecops-course-site","name":"DevSecOps by Sarvar Nadaf","time":"...","version":"1.0.0-SNAPSHOT","group":"com.sarvarnadaf"}}
```

The version Maven used is baked into the jar (Spring Boot's `build-info`), so a running app can always tell you which build it is.

![The jar reports its version](screenshots/07-jar-knows-its-version.png)

## 6. Version and Build stages in Jenkins

```bash
cd .. && nano Jenkinsfile
```

Right after the `Secret scan` stage, add:

```groovy
    stage('Version') {
      // main = a release candidate, 1.0.<build>. Branches and pull requests = snapshots nobody ships.
      steps {
        script {
          env.APP_VERSION = env.BRANCH_NAME == 'main' ? "1.0.${env.BUILD_NUMBER}" : "1.0.${env.BUILD_NUMBER}-SNAPSHOT"
          currentBuild.displayName = "#${env.BUILD_NUMBER} v${env.APP_VERSION}"
        }
      }
    }

    stage('Build') {
      // compile and package the jar, stamped with our version
      steps {
        dir('app') {
          sh './mvnw -B -ntp clean package -DskipTests -Drevision=$APP_VERSION'
        }
      }
      post {
        // the jar is the thing we ship: keep it, with a fingerprint to trace it later
        success { archiveArtifacts artifacts: 'app/target/devsecops-course-site.jar', fingerprint: true }
      }
    }
```

| Piece | Why |
|---|---|
| `env.APP_VERSION` | main gets `1.0.<build number>`, every other branch the same with `-SNAPSHOT` |
| `currentBuild.displayName` | the version shows up as the build name in Jenkins |
| `-Drevision=$APP_VERSION` | how Jenkins hands the version to Maven (single quotes: the shell expands it) |
| `fingerprint: true` | Jenkins remembers the jar's checksum, so any jar can be traced back to the build that made it |

```bash
git --no-pager diff Jenkinsfile
git --no-pager diff --stat                     # 2 files changed: pom.xml and Jenkinsfile
```

| | |
|---|---|
| ![The Version stage](screenshots/08-version-stage.png) | ![The Build stage](screenshots/09-build-stage.png) |
| <sub>Release candidate on main, SNAPSHOT elsewhere.</sub> | <sub>The same Maven line, plus our version.</sub> |

![Archive the jar with a fingerprint](screenshots/10-archive-the-jar.png)

## 7. Push: a SNAPSHOT build with the jar

```bash
git commit -am "build: version every build and keep the jar"     # the Gitleaks hook runs first: no leaks found
git push -u origin feat/maven-build
```

The branch build is named `#1 v1.0.1-SNAPSHOT`, Stage View shows `Checkout, Secret scan, Version, Build`, and **Build Artifacts** has `devsecops-course-site.jar`.

| | |
|---|---|
| ![Commit and push](screenshots/11-push-branch.png) | ![The branch build](screenshots/12-branch-build.png) |
| <sub>The pre-commit hook from part 3 still guards every commit.</sub> | <sub>Four stages on the branch.</sub> |

![The jar, kept with the build](screenshots/13-jar-kept.png)

## 8. Pull request #3, squash merge, main builds a release candidate

1. GitHub, **Compare & pull request**, a short what and why, **Create pull request**.
2. Checks: GitHub Actions plus Jenkins (branch and pull request). **Squash and merge, Confirm.** The branch is deleted.
3. Jenkins builds main: `#4 v1.0.4`, no SNAPSHOT. This is the jar you could ship.

| | |
|---|---|
| ![Compare & pull request](screenshots/14-compare-pull-request.png) | ![All checks passed](screenshots/15-checks-passed.png) |
| ![Branch deleted](screenshots/16-branch-deleted.png) | ![main: four stages](screenshots/17-main-four-stages.png) |
| <sub>Merged, branch deleted.</sub> | <sub>main: `#4 v1.0.4`.</sub> |

## 9. Our first GitHub release

1. In Jenkins, main build `#4 v1.0.4`, **Build Artifacts**, download `devsecops-course-site.jar`: the exact file Jenkins built and fingerprinted.
2. GitHub, **Releases, Draft a new release** (Create a new release).
3. **Choose a tag:** type `v1.0.4`, **Create new tag on publish**, target `main`. A tag is a name pinned to one commit, forever.
4. A title (`v1.0.4`), a few notes, drag the jar into **Attach binaries**, **Publish release**.

Or with the GitHub CLI:

```bash
gh release create v1.0.4 devsecops-course-site.jar --target main --title "v1.0.4" --notes "First versioned release. Built by Jenkins on main as 1.0.4."
```

| | |
|---|---|
| ![The jar in main's artifacts](screenshots/18-main-artifacts.png) | ![New release](screenshots/19-new-release.png) |
| <sub>Download the jar Jenkins built.</sub> | <sub>Tag `v1.0.4` from main.</sub> |

![Release v1.0.4 with the jar](screenshots/20-release-v1-0-4.png)

One version, one commit, one artifact. Later in the course Nexus stores our builds and the pipeline publishes them for us.

Stop the server when you are done.

---

## 🛠️ Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| `'version' must be a constant version but is '${revision}'` | No default for `revision` | `<revision>1.0.0-SNAPSHOT</revision>` in `<properties>` |
| `./mvnw: Permission denied` | Executable bit lost (for example after a zip download) | `chmod +x app/mvnw`, then `git update-index --chmod=+x app/mvnw` |
| `JAVA_HOME is not defined correctly` | No JDK on the machine | Install Java 21 (the Jenkins server from part 1 has Corretto 21) |
| Every build in Jenkins has the same version | `-Drevision` missing, or double quotes ate `$APP_VERSION` | `sh './mvnw ... -Drevision=$APP_VERSION'` with single quotes |
| `Port 9090 already in use` when running the jar | The previous run is still in the background | `kill %1` or `pkill -f devsecops-course-site.jar` |
| `ERROR: No artifacts found that match the file pattern` | The build failed, or a different jar name | `archiveArtifacts` is in `post { success }`; check `app/target/` |
| `tag already exists` in the release form | That version was released before | Versions are never reused: build again for a new number |

## ➡️ Next

Part 5: unit tests and code coverage. A failing test stops the build before the jar is even made.

All code is in this repo, and every step is in the Dev.to article. Links are in the video description. Questions? Comment on the video.
