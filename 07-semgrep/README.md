# 🛡️ Semgrep SAST: find security bugs in our own code, in seconds

> Part 7 of **DevSecOps by Sarvar Nadaf**. SonarQube already reads our code for overall quality. Today a second pair of eyes joins the pipeline: **Semgrep Community Edition**, a fast open source scanner focused on security patterns. It gets its own stage right after Gitleaks, runs the community Java rules plus a rule we write ourselves, and shows every finding inside Jenkins. Then a teammate adds a small search feature with a classic SQL injection in it, and the pipeline goes red in seconds. We fix it with a prepared statement, prove it with a unit test, and merge.

| | |
|---|---|
| ⏱️ Time | about 18 minutes (watch at 1.5x or 2x if you like) |
| 💰 Cost | the two t3.medium servers from part 6 (Jenkins and SonarQube) in ap-south-1, $0.0448 per hour each while they run. Stop both when you finish |
| 🎯 Result | `SCM Checkout, Gitleaks Secret Scan, Semgrep SAST Scan, Set Version, Unit Tests & Coverage, SonarQube SAST Analysis, SonarQube Quality Gate, Maven Build` on every build. A blocking Semgrep finding stops the pipeline before the tests, SonarQube and the build |
| 🧰 Needs | the state from [part 6](../06-sonarqube/README.md): SonarQube and its quality gate on main, both servers with their Elastic IPs |
| 🎬 Video | in the [course playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA), direct link added on release day |
| ✍️ Article | on [Dev.to](https://dev.to/sarvar_04), link added on release day |
| 🌐 Course page | [devsecops.sarvarnadaf.com/parts/semgrep-sast](https://devsecops.sarvarnadaf.com/parts/semgrep-sast/) |

**Measured in the recorded run (30 Dec 2026):** Semgrep Community Edition 1.190.0 in a Python 3.11.18 virtualenv, Jenkins 2.580.3 LTS, Warnings Next Generation plugin 13.10629. Branch build #1: green, 0 findings (Semgrep stage 30 s, most of it the first install). Build #2 with the SQL injection: red at Semgrep SAST Scan in 7 s, `61 rules`, `15 files`, `1 finding (1 blocking)`, and none of the later stages ran. Build #3 with the fix: green, Semgrep 5 s with the cached install. Pull request #6 squash merged, main build #7 (v1.0.7) green with all eight stages.

---

## 📸 Proof from the recording

Every screenshot in this lesson is a frame from the real recorded run, nothing staged.

| | |
|---|---|
| ![Our own rule](screenshots/07-our-rule.png)<br><sub>Our own Semgrep rule: it looks like the code it finds</sub> | ![The new stage](screenshots/12-eight-stages.png)<br><sub>Eight stages, Semgrep right after Gitleaks</sub> |
| ![Red at Semgrep](screenshots/17-red-at-semgrep.png)<br><sub>Build #2: red at Semgrep SAST Scan, nothing after it ran</sub> | ![The finding in Jenkins](screenshots/20-finding-source.png)<br><sub>The finding inside Jenkins, with the line and why it is dangerous</sub> |
| ![All green](screenshots/24-all-green.png)<br><sub>Build #3 after the fix: all green</sub> | ![main with eight stages](screenshots/30-eight-stages-main.png)<br><sub>main build #7 after PR #6: all eight stages green</sub> |

---

## 📁 What's in this folder

| File | What it is |
|---|---|
| [`code/semgrep-stage.groovy`](code/semgrep-stage.groovy) | the Semgrep SAST Scan stage to paste after Gitleaks Secret Scan |
| [`code/Jenkinsfile`](code/Jenkinsfile) | the full Jenkinsfile after this part, eight stages |
| [`code/devsecops-rules.yml`](code/devsecops-rules.yml) | our own rule, saved as `.semgrep/devsecops-rules.yml` in the repo |
| [`code/PartSearch-vulnerable.java`](code/PartSearch-vulnerable.java) | the title search with SQL injection, exactly as the teammate wrote it |
| [`code/PartSearch.java`](code/PartSearch.java) | the fixed version with a prepared statement |
| [`code/PartSearchTest.java`](code/PartSearchTest.java) | the unit test that proves an attack string stays data |
| [`screenshots/`](screenshots/) | 31 screenshots from the recorded run, one per step |

🎬 Watch the video, then follow the steps below. Every command is here, in the same order as on screen.

---

## 🧠 The words you need first

| Word | What it means |
|---|---|
| **SAST** | Static Application Security Testing: reading the source code to find security problems, without running it |
| **Semgrep** | an open source SAST tool. Its rules look like the code they find, so anyone on the team can read and write one |
| **Rule** | one pattern to look for, with a message and a severity |
| **Rule set** | a group of rules. `p/java` is the community Java set from the Semgrep Registry |
| **Finding** | a place in our code where a rule matched |
| **Blocking finding** | a finding that makes `semgrep scan --error` exit with code 1, which fails the Jenkins stage |
| **SARIF** | a standard JSON format for scanner results. Jenkins reads it to show the findings |
| **SQL injection** | user input glued into an SQL string, so an attacker can change the query itself |
| **Prepared statement** | SQL with a `?` placeholder; the value is sent separately as data and can never change the query |

**Why another tool when we have SonarQube?** SonarQube is great at overall quality: bugs, smells, coverage, duplications. Semgrep focuses on security patterns, it is fast, and its rules are short enough for any developer to write. A lot of real teams run both.

---

## 1. Warnings Next Generation plugin

Start both servers (same Elastic IPs as last time) and log in to Jenkins. main build #6 from part 6 is where we left off.

![Where we left off](screenshots/01-where-we-left-off.png)

**Manage Jenkins, Plugins, Available plugins**, search `warnings`, tick **Warnings**, Install. No restart needed.

| | |
|---|---|
| ![Warnings plugin](screenshots/02-warnings-ng-plugin.png) | ![Installed](screenshots/03-plugin-installed.png) |

> 🧪 **From my testing:** on a Jenkins with older plugins, this install can fail with "Failed to dynamically deploy this plugin". The Warnings plugin needed a newer **Plugin Utilities API**. If you see that, update Plugin Utilities API first (Plugins, Updates), restart Jenkins, then install Warnings again.

---

## 2. Python 3.11 on the Jenkins server

Semgrep needs Python 3.10 or newer, and Amazon Linux 2023 ships Python 3.9. EC2 console, select `jenkins-server`, **Connect**, **Connect**:

```bash
sudo dnf install -y python3.11
python3.11 --version
```

Expected: `Python 3.11.18` (or newer). One package, from Amazon's own repository.

![Python 3.11](screenshots/04-python-311.png)

Then pull main and start a branch:

```bash
cd devsecops-by-sarvar-nadaf
git switch main && git pull
git branch -d feat/sonarqube          # merged in part 6
git switch -c feat/semgrep
```

| | |
|---|---|
| ![Pull main](screenshots/05-pull-main.png) | ![New branch](screenshots/06-new-branch.png) |

---

## 3. Our own Semgrep rule

Real teams write rules for the mistakes they keep seeing. This one: never use `java.util.Random` for anything secret, it is predictable.

```bash
mkdir -p .semgrep
nano .semgrep/devsecops-rules.yml
```

```yaml
# Our own Semgrep rules. A rule looks like the code it finds.
rules:
  - id: no-insecure-random
    languages: [java]
    severity: ERROR
    message: java.util.Random is predictable. Use java.security.SecureRandom for tokens, passwords and keys.
    pattern: new java.util.Random(...)
```

The `pattern` looks just like Java. `severity: ERROR` makes it blocking.

![Our rule](screenshots/07-our-rule.png)

---

## 4. Never commit the tools folder

The pipeline installs Semgrep into `.tools/` in the workspace. In my testing, `git add -A` happily staged that folder (hundreds of megabytes) when I ran Semgrep in a clone. Tell git to ignore it, and the report file too:

```bash
nano .gitignore
```

Add at the end:

```gitignore

# tools downloaded by the pipeline and their reports
.tools/
semgrep.sarif
```

![.gitignore](screenshots/08-gitignore.png)

---

## 5. The Semgrep SAST Scan stage

Right after Gitleaks, because fast checks go first: a bad commit should fail in seconds, before the tests and the build.

```bash
nano Jenkinsfile
```

Paste [`code/semgrep-stage.groovy`](code/semgrep-stage.groovy) just before `stage('Set Version')`:

```groovy
    stage('Semgrep SAST Scan') {
      // Semgrep Community Edition, pinned, in a cached virtualenv: the community Java rules plus our own rules.
      // --error: a blocking finding fails this stage, so insecure code never reaches the tests, SonarQube or the build
      environment {
        SEMGREP_VERSION      = '1.190.0'
        SEMGREP_SEND_METRICS = 'off'
      }
      steps {
        sh '''
          set -eu
          if [ "$(.tools/semgrep/bin/semgrep --version 2>/dev/null)" != "$SEMGREP_VERSION" ]; then
            rm -rf .tools/semgrep
            python3.11 -m venv .tools/semgrep
            .tools/semgrep/bin/pip install -q --disable-pip-version-check "semgrep==${SEMGREP_VERSION}"
          fi
          .tools/semgrep/bin/semgrep scan --config p/java --config .semgrep/devsecops-rules.yml \
            --metrics=off --error --sarif-output=semgrep.sarif app/src
        '''
      }
      post {
        // Warnings Next Generation plugin: every finding with file, line and rule, per build
        always { recordIssues(enabledForFailure: true, tools: [sarif(id: 'semgrep', name: 'Semgrep', pattern: 'semgrep.sarif')]) }
      }
    }
```

| Line | Why |
|---|---|
| `SEMGREP_VERSION = '1.190.0'` | pinned, so a new Semgrep release never changes our results by surprise |
| the `if` block | installs Semgrep once into `.tools/semgrep`; later builds in the same workspace reuse it |
| `--config p/java --config .semgrep/devsecops-rules.yml` | the community Java rules plus our own rule |
| `--metrics=off` | no usage data sent anywhere |
| `--error` | exit code 1 on a blocking finding, so the stage fails |
| `--sarif-output=semgrep.sarif` | the report for the Warnings plugin |
| `enabledForFailure: true` | show the findings even when the build fails, which is exactly when you need them |

| | | |
|---|---|---|
| ![Pinned](screenshots/09-stage-pinned.png) | ![--error](screenshots/10-stage-scan-error.png) | ![Report on failure](screenshots/11-stage-report.png) |

Save, and check the order:

```bash
grep -n "stage('" Jenkinsfile
```

![Eight stages](screenshots/12-eight-stages.png)

Commit and push:

```bash
git add -A && git status --short
git commit -m "ci: Semgrep SAST scan with the community Java rules and our own rule"
git push -u origin feat/semgrep
```

![Push](screenshots/13-push.png)

---

## 6. First scan: green

Branch build #1 is green. Semgrep SAST Scan took 30 s, most of it the first install, and found **0** issues in our code.

![First scan, 0 findings](screenshots/14-first-scan-green.png)

---

## 7. A teammate adds SQL injection

A new feature: search course parts by title. Look at how the SQL is built: the title is glued right into the query.

```bash
nano app/src/main/java/com/sarvarnadaf/devsecops/practice/PartSearch.java
```

The full file is [`code/PartSearch-vulnerable.java`](code/PartSearch-vulnerable.java). The dangerous lines:

```java
        try (Statement st = db.createStatement();
             ResultSet rs = st.executeQuery("SELECT slug FROM parts WHERE title = '" + title + "'")) {
```

Type `x' OR '1'='1` as the title and the query becomes `... WHERE title = 'x' OR '1'='1'`: every row comes back. The attacker changed the query itself.

![SQL injection](screenshots/15-sql-injection.png)

```bash
git add -A && git status --short
git commit -m "feat: search course parts by title"
git push
```

![Push](screenshots/16-push-break.png)

---

## 8. Red at Semgrep, in seconds

Build #2 fails at **Semgrep SAST Scan** after 7 s. Set Version, Unit Tests & Coverage, both SonarQube stages and Maven Build never ran.

![Red at Semgrep](screenshots/17-red-at-semgrep.png)

The console shows the rule, the line and **Blocking**:

```text
Findings: 1 (1 blocking)
Rules run: 61
Targets scanned: 15
...
java.lang.security.audit.formatted-sql-string.formatted-sql-string
   ❯❯❱ Blocking
   Detected a formatted string in a SQL statement. This could lead to SQL injection ...
   22┆ ResultSet rs = st.executeQuery("SELECT slug FROM parts WHERE title = '" + title + "'")
```

![Console](screenshots/18-console-blocking.png)

On the build page, **Semgrep Warnings**: one high severity finding, with the file and the line. Click it for the code, the line, why it is dangerous and links to OWASP.

| | |
|---|---|
| ![Semgrep page](screenshots/19-semgrep-page.png) | ![Finding in the source](screenshots/20-finding-source.png) |

---

## 9. The fix: a prepared statement, proven by a test

The classic fix: the SQL gets a `?`, and the title is sent separately as data. It can never change the query.

```java
        try (PreparedStatement st = db.prepareStatement("SELECT slug FROM parts WHERE title = ?")) {
            st.setString(1, title);
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    found.add(rs.getString("slug"));
                }
            }
        }
```

Also swap the `java.sql.Statement` import for `java.sql.PreparedStatement`. Full file: [`code/PartSearch.java`](code/PartSearch.java).

![Prepared statement](screenshots/21-prepared-statement.png)

And a unit test that passes a real attack string and checks it goes in as a parameter, never into the SQL ([`code/PartSearchTest.java`](code/PartSearchTest.java)):

```bash
nano app/src/test/java/com/sarvarnadaf/devsecops/practice/PartSearchTest.java
```

```java
        String attack = "x' OR '1'='1";
        when(db.prepareStatement("SELECT slug FROM parts WHERE title = ?")).thenReturn(st);
        ...
        assertThat(new PartSearch(db).byTitle(attack)).containsExactly("sonarqube-quality-gate");
        verify(st).setString(1, attack);
```

![Unit test](screenshots/22-unit-test.png)

```bash
git add -A && git status --short
git commit -m "fix: prepared statement for the title search, with a test"
git push
```

![Push](screenshots/23-push-fix.png)

Build #3: all green. Semgrep took 5 s with the cached install, and the SonarQube gate passed too, because the new code is covered by the test.

![All green](screenshots/24-all-green.png)

---

## 10. Pull request #6, squash merge, main

Open the pull request from the GitHub banner, fill the template, Create. The checks pass (GitHub Actions and Jenkins), **Squash and merge**, the branch is deleted.

| | |
|---|---|
| ![Compare & pull request](screenshots/25-compare-pr.png) | ![Pull request #6](screenshots/26-pull-request.png) |
| ![Checks green](screenshots/27-checks-green.png) | ![Merged](screenshots/28-merged.png) |

main build #7 (v1.0.7), all green:

| SCM Checkout | Gitleaks Secret Scan | Semgrep SAST Scan | Set Version | Unit Tests & Coverage | SonarQube SAST Analysis | SonarQube Quality Gate | Maven Build |
|---|---|---|---|---|---|---|---|
| 3 s | 1 s | 29 s | 183 ms | 31 s | 21 s | 192 ms | 10 s |

Semgrep took 29 s on main because it was the first install in main's workspace. The next main builds reuse it.

![main green](screenshots/29-main-green.png)

Read it like a sentence: check out, scan for secrets, scan for security bugs, set the version, test, let SonarQube judge it, and only then build.

![Eight stages on main](screenshots/30-eight-stages-main.png)

### Stop both servers

EC2 console, select `jenkins-server` and `sonarqube-server`, **Instance state, Stop instance**. The Elastic IPs stay.

![Both servers stopping](screenshots/31-servers-stopping.png)

---

## 🏠 Homework

1. Add `new java.util.Random()` somewhere in the practice package, push, and watch **our own rule** fail the build. Then switch to `java.security.SecureRandom` and push again.
2. Run Semgrep on your laptop before you push: `pip install semgrep==1.190.0` and the same `semgrep scan` command from the stage.

---

## 🛠️ Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| `python3.11: command not found` in the Semgrep stage | Amazon Linux 2023 ships Python 3.9; Semgrep needs 3.10+ | `sudo dnf install -y python3.11` on the Jenkins server |
| Warnings plugin: "Failed to dynamically deploy this plugin" | it needs a newer Plugin Utilities API than the one installed | update Plugin Utilities API, restart Jenkins, install Warnings again |
| No Semgrep page on a failed build | the Warnings plugin skips failed builds by default | `recordIssues(enabledForFailure: true, ...)` |
| `git status` shows `.tools/` with hundreds of files | the tool folder is not ignored | add `.tools/` and `semgrep.sarif` to `.gitignore` |
| A finding is a false positive | rules are patterns, not proof | add a `// nosemgrep: <rule-id>` comment on that line with the reason, so the next reviewer understands it |

---

## ➡️ Next

Part 8: **[OWASP Dependency-Check](../08-dependency-check/README.md)**. Our own code is only half the story: the libraries we use can have known vulnerabilities too.

📺 Video and ✍️ article links are in the YouTube description. Questions? Comment on the video.

All code is in this repo, and every step is in the Dev.to article. Links are in the video description. Questions? Comment on the video.
