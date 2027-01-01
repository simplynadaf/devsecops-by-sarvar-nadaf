# 🧪 Unit testing with JUnit, Mockito and JaCoCo

> Part 5 of **DevSecOps by Sarvar Nadaf**. We write a plain unit test with Mockito, run one test on its own, and let Jenkins show JaCoCo coverage per file and per build with the Coverage plugin. The break: someone deletes a security header "for a partner iframe", and a test we already had stops the build.

| | |
|---|---|
| ⏱️ Time | about 20 minutes to follow along (the video is 12) |
| 💰 Cost | the Jenkins server, t3.medium in ap-south-1: $0.0448 per hour, plus $0.005 per hour for the Elastic IP; stop the server when done |
| 🎯 Result | a Unit tests stage, 31 tests on every build, coverage charts in Jenkins, a failing test that blocks a risky change |
| 🧰 Needs | the server and pipeline from [Maven build and versioning](../04-maven/README.md): main runs Checkout, Secret scan, Version, Build |
| 🎬 Video | in the [course playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA), direct link added on release day |
| ✍️ Article | on [Dev.to](https://dev.to/sarvar_04), link added on release day |
| 🌐 Course page | [devsecops.sarvarnadaf.com/parts/unit-testing](https://devsecops.sarvarnadaf.com/parts/unit-testing/) |

**Measured in the recorded run (27 Dec 2026, JUnit 5, Mockito, JaCoCo 0.8.14, Coverage plugin on Jenkins 2.580.3):** the Coverage plugin installed without a restart; the new unit test ran alone with `Tests run: 1, Failures: 0` and `Time elapsed: 3.168 s` (most of it is Mockito attaching to the JVM); branch build #1 passed with 94.74% line and 92.59% branch coverage; with the header line deleted, branch build #2 failed in **Unit tests** with 1 of 31 tests red and **Build** skipped; after `git revert`, build #3 passed; after pull request #4, `main` build #5 `v1.0.5` passed with five stages.

> 🔐 I blur only my AWS account details and passwords. The server IP is visible on purpose: create your own.

## 📸 Proof from the recording

Every screenshot in this lesson is a frame from the real recorded run, nothing staged.

| | |
|---|---|
| ![The new Mockito test alone: 1 run, 0 failures](screenshots/06-test-passes.png)<br><sub>The new Mockito test alone: 1 run, 0 failures</sub> | ![Coverage in Jenkins: line 94.74%, branch 92.59%](screenshots/10-coverage.png)<br><sub>Coverage in Jenkins: line 94.74%, branch 92.59%</sub> |
| ![One header line removed: the build stops at the tests](screenshots/12-build-skipped.png)<br><sub>One header line removed: the build stops at the tests</sub> | ![1 failed, 30 passed: the test we already had caught it](screenshots/13-header-test-fails.png)<br><sub>1 failed, 30 passed: the test we already had caught it</sub> |
| ![After git revert: green again](screenshots/15-green-again.png)<br><sub>After git revert: green again</sub> | ![main after PR #4: five stages, v1.0.5](screenshots/18-main-five-stages.png)<br><sub>main after PR #4: five stages, v1.0.5</sub> |

---

## 📁 What's in this folder

| File | What it is |
|---|---|
| [`code/ContentControllerUnitTest.java`](code/ContentControllerUnitTest.java) | the plain Mockito unit test |
| [`code/Jenkinsfile`](code/Jenkinsfile) | the full Jenkinsfile after this part, with the Unit tests stage |
| [`screenshots/`](screenshots/) | 19 screenshots from the recorded run (27 Dec 2026), one per step |

> ✅ Every step was tested many times on a separate test repo and test pipeline before recording. The only break is the one made on purpose.

![Line 94.74%, branch 92.59%](screenshots/10-coverage.png)

---

## 🧠 The words you need first

| Word | What it means |
|---|---|
| **Unit test** | tests one class on its own, with fakes for what it needs. Runs in milliseconds |
| **Mock (Mockito)** | a fake object that returns what the test tells it to, so the test checks only our class |
| **JUnit 5** | the standard test framework for Java. Jenkins reads its results after every build |
| **Code coverage** | how much of the code the tests run. **Line** coverage counts lines, **branch** coverage counts each side of every `if` |
| **JaCoCo** | the tool that measures coverage for Java. The Coverage plugin shows it in Jenkins per build and per file |
| **git revert** | a new commit that undoes an old one. History stays honest, nobody force pushes `main` |

**Unit test or Spring test?**

| | Unit test | Spring test (what we had) |
|---|---|---|
| Starts | one class, with fakes for what it needs | the Spring application context |
| Speed | milliseconds once the JVM is up | seconds |
| Catches | logic bugs in one class | wiring, configuration, HTTP behaviour |

You want both. Many fast unit tests at the bottom, fewer slower tests above them.

## 1. Where we left off, and the Coverage plugin

Start the server (same Elastic IP), log in to Jenkins: main runs four stages from part 4.

![Where we left off](screenshots/01-where-we-left-off.png)

**Manage Jenkins, Plugins, Available plugins**, search **Coverage**, install, no restart needed. It reads JaCoCo's XML report and draws charts per file, per package and across builds.

![Coverage plugin installed](screenshots/02-coverage-plugin.png)

## 2. Pull main, new branch

**EC2 Instance Connect**:

```bash
cd devsecops-by-sarvar-nadaf
git status
git switch main && git pull
git branch -d feat/maven-build      # the squash merge warning is expected
git switch -c feat/unit-tests
```

![Pull main, new branch](screenshots/03-pull-and-branch.png)

## 3. A test we already have

```bash
sed -n 34,41p app/src/test/java/com/sarvarnadaf/devsecops/web/SiteWebTest.java
```

```java
@Test
void everyResponseCarriesSecurityHeaders() {
    assertThat(mvc.get().uri("/curriculum"))
            .hasHeader("X-Content-Type-Options", "nosniff")
            .hasHeader("X-Frame-Options", "DENY")
            .hasHeader("Referrer-Policy", "strict-origin-when-cross-origin")
            .hasHeader("Content-Security-Policy", SecurityHeadersFilter.CSP);
}
```

![The security headers test](screenshots/04-existing-test.png)

`X-Frame-Options: DENY` stops other sites from loading ours inside a hidden frame, which is how clickjacking works. Remember this test.

## 4. A plain Mockito unit test

```bash
nano app/src/test/java/com/sarvarnadaf/devsecops/api/ContentControllerUnitTest.java
```

Content (imports are in [`code/ContentControllerUnitTest.java`](code/ContentControllerUnitTest.java)):

```java
/** A plain unit test: no Spring, no web server. Mockito stands in for the ContentService. */
@ExtendWith(MockitoExtension.class)
class ContentControllerUnitTest {

    @Mock
    private ContentService content;

    private final Term sast = new Term("SAST", "Scanning source code for security bugs");
    private final Faq free = new Faq("Is it free?", "Yes, every tool is open source");

    @Test
    void glossaryAndFaqComeFromTheContent() {
        when(content.all()).thenReturn(new CourseContent(null, List.of(), List.of(), List.of(), null,
                List.of(sast), List.of(free)));
        ContentController api = new ContentController(content, null);

        assertThat(api.glossary()).containsExactly(sast);
        assertThat(api.faq()).containsExactly(free);
        verify(content, times(2)).all();
    }
}
```

![The new unit test](screenshots/05-mockito-test.png)

`@Mock` creates a fake `ContentService`. `when(...).thenReturn(...)` says what the fake returns. `verify` checks the controller really asked it, twice. No Spring, no web server, no files.

Run just this test:

```bash
cd app && ./mvnw -B -ntp test -Dtest=ContentControllerUnitTest
```

```text
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3.168 s
BUILD SUCCESS
```

![One test, zero failures](screenshots/06-test-passes.png)

The warning above the result is Mockito attaching its agent to the JVM. That, not our test, is most of the 3 seconds.

## 5. A Unit tests stage in Jenkins

JaCoCo was already in the pom (with an 80% line minimum, `coverage.minimum`). A new **Unit tests** stage goes between Version and Build (full file: [`code/Jenkinsfile`](code/Jenkinsfile)):

```bash
cd ..
nano Jenkinsfile
git --no-pager diff Jenkinsfile
```

```groovy
    stage('Unit tests') {
      // JUnit 5 + Mockito, then JaCoCo; the 80% line coverage gate is in the pom, so Maven fails the build below it
      steps {
        dir('app') {
          sh './mvnw -B -ntp clean verify -Drevision=$APP_VERSION'
        }
      }
      post {
        always {
          junit 'app/target/surefire-reports/*.xml'
          // Coverage plugin: JaCoCo numbers as charts, per file, and a trend across builds
          recordCoverage(tools: [[parser: 'JACOCO', pattern: 'app/target/site/jacoco/jacoco.xml']],
                         sourceDirectories: [[path: 'app/src/main/java']])
        }
      }
    }
```

![The Unit tests stage](screenshots/07-unit-tests-stage.png)

```bash
git add -A && git status --short
git commit -m "test: a Mockito unit test and a Unit tests stage"
git push -u origin feat/unit-tests
```

![Push](screenshots/08-push.png)

Branch build #1: **Unit tests**, then **Build**.

![Unit tests, then Build](screenshots/09-unit-tests-then-build.png)

The build page gets a **Coverage** link: line 94.74%, branch 92.59%.

![Coverage per metric](screenshots/10-coverage.png)

## 6. Break it on purpose

A teammate wants the site inside a partner's iframe. ```bash
nano app/src/main/java/com/sarvarnadaf/devsecops/web/SecurityHeadersFilter.java
```

They delete one line:

```java
response.setHeader("X-Frame-Options", "DENY");
```

```bash
git commit -am "fix: allow the site in a partner iframe"
git push
```

![Just one line](screenshots/11-header-removed.png)

Red. **Unit tests** failed, so **Build** was skipped:

![The build stops at the test stage](screenshots/12-build-skipped.png)

The test report says exactly why: 1 failed, 30 passed, and the failing test is the one from step 3.

![1 failed, 30 passed](screenshots/13-header-test-fails.png)

The test did its job: a security header cannot disappear quietly. If the partner really needs framing, the right change is `Content-Security-Policy: frame-ancestors` with that one partner, reviewed, with the test updated in the same pull request.

## 7. Fix it with a revert

```bash
git revert --no-edit HEAD
git --no-pager log --oneline -3
git push
```

`git revert` adds a new commit that undoes the bad one. History stays honest, and nobody needs a force push.

![A new commit that undoes it](screenshots/14-git-revert.png)

![Green again](screenshots/15-green-again.png)

## 8. Pull request #4 and main

Compare and pull request, fill the template, wait for the checks, **Squash and merge**, **Delete branch**. `main` build #5 `v1.0.5` passes with five stages: Checkout, Secret scan, Version, Unit tests, Build.

| | |
|---|---|
| ![Compare & pull request](screenshots/16-pull-request.png) | ![Checks passed, squash merged](screenshots/17-checks-and-merge.png) |

![main with five stages](screenshots/18-main-five-stages.png)

Tested before it is built:

![Tested before it is built](screenshots/19-proof.png)

## 9. Stop the server

EC2 console, **Instance state, Stop instance**.

---

## 🛠️ Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| Coverage plugin install says "Failed to dynamically deploy" | it needs a newer version of an already loaded plugin (echarts-api, prism-api) | update those first and restart Jenkins (`sudo systemctl restart jenkins`), then install Coverage |
| `No tests were executed` with `-Dtest=` | class name typo | the simple class name, no `.java` |
| Coverage page is empty | `jacoco.xml` not generated | JaCoCo's `report` goal must run in `verify`; build with `verify`, not `test` |
| Build fails with a coverage message | line coverage under `coverage.minimum` | add tests; do not lower the gate to make a build green |

---

**Next:** [SonarQube and the Quality Gate](../06-sonarqube/README.md) · **Previous:** [Maven build and versioning](../04-maven/README.md) · **All parts:** [course README](../README.md)

---

## ➡️ Next

[Part 6: SonarQube and the Quality Gate](../06-sonarqube/README.md).

All code is in this repo, and every step is in the Dev.to article. Links are in the video description. Questions? Comment on the video.
