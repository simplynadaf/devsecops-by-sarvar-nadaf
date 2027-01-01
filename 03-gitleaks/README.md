# 🔐 Stop leaked secrets with Gitleaks: a Secret scan stage and a pre-commit hook

> Part 3 of **DevSecOps by Sarvar Nadaf**. The pipeline gets its first security gate. Gitleaks scans the whole git history in Jenkins, a (fake) AWS key fails the build on purpose, we fix it the right way, and a pre-commit hook stops the same key before the commit even exists.

| | |
|---|---|
| ⏱️ Time | about 20 minutes |
| 💰 Cost | the Jenkins server from part 2, t3.medium: $0.0448 per hour |
| 🎯 Result | every build runs `Checkout`, then `Secret scan`; a leaked key stops the build before anything else runs |
| 🧰 Needs | the state from [part 2](../02-git-webhooks/README.md): the `devsecops` Multibranch Pipeline, the webhook, the deploy key and the clone on the server |
| 🎬 Video | in the [course playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA), direct link added on release day |
| ✍️ Article | on [Dev.to](https://dev.to/sarvar_04), link added on release day |
| 🌐 Course page | [devsecops.sarvarnadaf.com/parts/gitleaks-secret-scanning](https://devsecops.sarvarnadaf.com/parts/gitleaks-secret-scanning/) |

**Measured in the recorded run:** Gitleaks 8.30.1, pinned by version and SHA-256. Clean history: `checksum OK`, `no leaks found`. With the fake key: `leaks found: 2` (rules `aws-access-token` and `generic-api-key`), the build failed at Secret scan. The pre-commit hook blocked the same key: `leaks found: 2`, no commit made. The pushed branch showed up in Jenkins 18 seconds after `git push`.

> 🔑 The AWS key in this lesson is fake: random characters that look like a key and work nowhere. Never test with a real one.

---

## 📸 Proof from the recording

Every screenshot in this lesson is a frame from the real recorded run, nothing staged.

| | |
|---|---|
| ![Clean history: checksum OK, no leaks found](screenshots/06-no-leaks-found.png)<br><sub>Clean history: checksum OK, no leaks found</sub> | ![A fake AWS key: the build stops at Secret scan](screenshots/09-stopped-at-the-gate.png)<br><sub>A fake AWS key: the build stops at Secret scan</sub> |
| ![Rule, file, line and commit, the secret itself REDACTED](screenshots/10-finding-redacted.png)<br><sub>Rule, file, line and commit, the secret itself REDACTED</sub> | ![Still on GitHub after the force push: rotate the key](screenshots/13-still-on-github.png)<br><sub>Still on GitHub after the force push: rotate the key</sub> |
| ![The pre-commit hook blocks the key before the commit exists](screenshots/16-blocked-before-commit.png)<br><sub>The pre-commit hook blocks the key before the commit exists</sub> | ![main after PR #2: Checkout, then Secret scan](screenshots/20-checkout-then-secret-scan.png)<br><sub>main after PR #2: Checkout, then Secret scan</sub> |

---

## 📁 What's in this folder

| File | What it is |
|---|---|
| [`code/secret-scan-stage.groovy`](code/secret-scan-stage.groovy) | the Secret scan stage to paste after Checkout |
| [`code/pre-commit`](code/pre-commit) | the Gitleaks pre-commit hook |
| [`code/Jenkinsfile`](code/Jenkinsfile) | the full Jenkinsfile after this part |
| [`screenshots/`](screenshots/) | screenshots from the recorded run, one per step |

🎬 Watch the video, then follow the steps below. Every command is here, in the same order as on screen.

---

## 🧠 The words you need first

| Word | What it means |
|---|---|
| **Secret** | anything that proves who you are: passwords, API keys, tokens, private keys |
| **Secret scanning** | searching code and its whole git history for secrets before anyone else finds them |
| **Gitleaks** | an open source secret scanner with hundreds of rules for real key formats, like AWS access keys |
| **Redact** | hide the secret in the report. We see where it is, never the value |
| **Pre-commit hook** | a script git runs before every commit. If it fails, the commit is never made |
| **Rotate** | delete the leaked key and create a new one. Once a key was pushed, assume it is burned |

---

## 1. Where we left off

Start the server (it keeps its Elastic IP), log in to Jenkins at `http://<elastic-ip>:8080`. On **devsecops, main**, Stage View shows one stage: **Checkout**.

![Where we left off: one Checkout stage](screenshots/01-where-we-left-off.png)

## 2. Pull main and start a branch

EC2, `jenkins-server`, **Connect, EC2 Instance Connect, Connect**:

```bash
cd devsecops-by-sarvar-nadaf
git status                          # still on last part's branch
git switch main && git pull
git branch -d fix/skip-double-checkout
git switch -c feat/gitleaks-secret-scan
```

`git branch -d` prints `warning: deleting branch ... that has been merged to 'refs/remotes/origin/...', but not yet merged to HEAD`. That is expected after a **squash merge**: main got one new commit, not this branch's commits. GitHub already deleted the remote branch, so it is safe.

![Squash merged branch warning](screenshots/02-squash-merged-branch.png)

## 3. Add the Secret scan stage

```bash
nano Jenkinsfile
```

Right after the `Checkout` stage, inside `stages { ... }`, paste:

```groovy
    stage('Secret scan') {
      // Gitleaks, pinned version + pinned SHA-256: if the download ever changes, the build stops
      environment {
        GITLEAKS_VERSION = '8.30.1'
        GITLEAKS_SHA256  = '551f6fc83ea457d62a0d98237cbad105af8d557003051f41f3e7ca7b3f2470eb'
      }
      steps {
        sh '''
          set -eu
          f="gitleaks_${GITLEAKS_VERSION}_linux_x64.tar.gz"
          mkdir -p .tools
          curl -fsSL -o ".tools/$f" "https://github.com/gitleaks/gitleaks/releases/download/v${GITLEAKS_VERSION}/$f"
          echo "${GITLEAKS_SHA256}  .tools/$f" | sha256sum -c -
          tar -xzf ".tools/$f" -C .tools gitleaks
          .tools/gitleaks git . --log-opts=HEAD --redact --no-banner --no-color -v \
            --report-format json --report-path gitleaks-report.json
        '''
      }
      post {
        always { archiveArtifacts artifacts: 'gitleaks-report.json', allowEmptyArchive: true }
      }
    }
```

What each part does:

| Line | Why |
|---|---|
| `GITLEAKS_VERSION` + `GITLEAKS_SHA256` | A pinned, verified tool. If the release file is ever swapped, `sha256sum -c` fails and the build stops (a supply chain check). |
| `gitleaks git . --log-opts=HEAD` | Scans **every commit** reachable from HEAD, not only the files you see today. A key deleted last week is still in history. |
| `--redact` | The secret is printed as `REDACTED`, so the Jenkins log does not leak it again. |
| `--report-format json --report-path` + `archiveArtifacts` | A JSON report kept with every build, also when it fails (`always`). |
| exit code | Gitleaks exits non-zero when it finds a leak, so the stage and the build fail. |

```bash
git --no-pager diff                 # one new stage, nothing else touched
```

| | |
|---|---|
| ![Pinned and verified](screenshots/03-pinned-and-verified.png) | ![Full history, redacted](screenshots/04-full-history-redacted.png) |
| <sub>Version and checksum pinned.</sub> | <sub>Whole history, secrets redacted in the log.</sub> |

## 4. Push: the branch builds, no leaks

```bash
git commit -am "ci: scan for secrets with Gitleaks"
git push -u origin feat/gitleaks-secret-scan
```

The webhook starts the branch build. Console Output: `.tools/gitleaks_8.30.1_linux_x64.tar.gz: OK`, then `no leaks found`. Stage View shows **Checkout**, then **Secret scan**.

| | |
|---|---|
| ![Push the branch](screenshots/05-push-branch.png) | ![No leaks found](screenshots/06-no-leaks-found.png) |
| <sub>Push, and watch Jenkins.</sub> | <sub>Checksum OK, no leaks found.</sub> |

![The new Secret scan stage](screenshots/07-secret-scan-stage.png)

## 5. Break it on purpose: a fake AWS key

A developer in a hurry wants to test S3 uploads and pastes keys into a config file:

```bash
nano app/src/main/resources/application-dev.yml
```

```yaml
aws:
  region: ap-south-1
  s3-bucket: course-uploads-dev
  access-key-id: AKIA<16 random letters and digits 2-7>
  secret-access-key: <40 random characters>
```

```bash
git add app/src/main/resources/application-dev.yml
git commit -m "feat: dev config for S3 uploads"
git push
```

Make up the values. Gitleaks only needs something that looks like a key. (Keys ending in `EXAMPLE`, like the ones in the AWS docs, are allowlisted by Gitleaks and will not trigger it.)

| | |
|---|---|
| ![A fake key in a config file](screenshots/08-fake-key.png) | ![Stopped at the gate](screenshots/09-stopped-at-the-gate.png) |
| <sub>Fake, works nowhere.</sub> | <sub>Secret scan failed, the build stopped.</sub> |

## 6. Read the finding

Console Output of the failed build:

```text
Finding:     access-key-id: REDACTED
Secret:      REDACTED
RuleID:      aws-access-token
File:        app/src/main/resources/application-dev.yml
Line:        4
Commit:      <sha>
Link:        https://github.com/<you>/devsecops-by-sarvar-nadaf/blob/<sha>/app/src/main/resources/application-dev.yml#L4
...
leaks found: 2
```

The rule, the file, the line and the commit, and the secret itself says `REDACTED`. The second finding is `generic-api-key` on the secret key line. The `Link` opens the commit on GitHub: the key is right there in the repo.

| | |
|---|---|
| ![The finding, redacted](screenshots/10-finding-redacted.png) | ![The key in the repo](screenshots/11-key-in-the-repo.png) |
| <sub>Rule, file, line, commit. Secret: REDACTED.</sub> | <sub>Gitleaks links straight to the commit.</sub> |

## 7. Fix it the right way

```bash
git reset --hard HEAD~1             # the bad commit is gone from our branch
git push --force-with-lease          # "(forced update)"
```

Force pushing is fine on **your own branch**, never on main. `--force-with-lease` only pushes if nobody else pushed in the meantime, so you cannot wipe out a teammate's work. The next build is green again.

![Forced update on our own branch](screenshots/12-force-with-lease.png)

### The key is still burned

Open the commit link again: GitHub says **This commit does not belong to any branch of this repository**, and still shows it. Anyone who saw it or copied the link has the key.

**Golden rule: once a key is pushed, it is burned. Rotate it.** On AWS: deactivate the key in IAM, create a new one, and check CloudTrail for anything the old key did. Better still, do not use access keys at all: use IAM roles.

![Still on GitHub](screenshots/13-still-on-github.png)

## 8. Stop it even earlier: a pre-commit hook

Jenkins catches leaks after the push. A pre-commit hook stops them before they leave the machine.

Install the same pinned Gitleaks on the server, with the same checksum check:

```bash
mkdir -p ~/bin && cd ~/bin
curl -fsSLO https://github.com/gitleaks/gitleaks/releases/download/v8.30.1/gitleaks_8.30.1_linux_x64.tar.gz
ls -lh
echo "551f6fc83ea457d62a0d98237cbad105af8d557003051f41f3e7ca7b3f2470eb  gitleaks_8.30.1_linux_x64.tar.gz" | sha256sum -c -
tar -xzf gitleaks_8.30.1_linux_x64.tar.gz gitleaks && rm gitleaks_8.30.1_linux_x64.tar.gz
cd ~/devsecops-by-sarvar-nadaf && gitleaks version        # 8.30.1 (~/bin is on PATH on Amazon Linux 2023)
```

Create the hook:

```bash
nano .git/hooks/pre-commit
```

```sh
#!/bin/sh
# Before every commit: scan only the staged changes for secrets
exec gitleaks git --pre-commit --redact --staged --verbose
```

```bash
chmod +x .git/hooks/pre-commit
```

Try the same mistake again (same file, same fake key), then `git add` and `git commit`: the hook prints the findings and `leaks found: 2`, and **no commit is made**. Clean up:

```bash
git restore --staged app/src/main/resources/application-dev.yml && rm app/src/main/resources/application-dev.yml
git status                           # nothing to commit, working tree clean
git log --oneline -2                 # just the one real change on the branch
```

| | |
|---|---|
| ![Install Gitleaks locally](screenshots/14-install-gitleaks-locally.png) | ![The pre-commit hook](screenshots/15-pre-commit-hook.png) |
| <sub>Same pinned version, same checksum.</sub> | <sub>Scans only what you are about to commit.</sub> |

![Blocked before the commit](screenshots/16-blocked-before-commit.png)

A hook in `.git/hooks` is local to one clone and is not pushed. In a team, share it with a tool such as the `pre-commit` framework, and keep the Jenkins stage as the gate nobody can skip.

## 9. Pull request #2 and squash merge

1. GitHub, **Compare & pull request**, a short what and why, **Create pull request**.
2. Checks: GitHub Actions plus Jenkins for the branch and for the pull request. Red check, no merge.
3. **Squash and merge, Confirm.** The branch is deleted automatically.
4. Jenkins builds main: Stage View shows **Checkout**, then **Secret scan**. Every change goes through this gate first from now on.

| | |
|---|---|
| ![Compare & pull request](screenshots/17-compare-pull-request.png) | ![All checks passed](screenshots/18-checks-passed.png) |
| <sub>GitHub offers the button for the pushed branch.</sub> | <sub>Actions + Jenkins (branch and PR).</sub> |
| ![Branch deleted](screenshots/19-branch-deleted.png) | ![Checkout, then Secret scan on main](screenshots/20-checkout-then-secret-scan.png) |
| <sub>One clean commit on main.</sub> | <sub>The gate is live on main.</sub> |

Stop the server when you are done: **Instance state, Stop instance**.

---

## 🛠️ Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| `sha256sum: WARNING: 1 computed checksum did NOT match` | Wrong version/checksum pair, or a changed download | Use the pair above; never "fix" it by deleting the check |
| `curl: (22) ... 404` | Typo in the version or file name | `gitleaks_8.30.1_linux_x64.tar.gz`, release tag `v8.30.1` |
| Secret scan fails on an old commit you already fixed | `--log-opts=HEAD` scans the whole history | Rotate the key; then rewrite history or add the finding's fingerprint to `.gitleaksignore` |
| Your test key is not found | It ends in `EXAMPLE` (allowlisted) | Use random characters |
| `git push` rejected: `GH013: Repository rule violations ... secret` | GitHub push protection (on by default for public repos) caught it first | Good: same lesson, rotate and remove it |
| `! [rejected] ... (stale info)` on `--force-with-lease` | Someone pushed to the branch in the meantime | `git fetch`, look at their change, then decide |
| The hook does nothing | Not executable, or `gitleaks` not on PATH | `chmod +x .git/hooks/pre-commit`, `which gitleaks` |

## ➡️ Next

[Part 4: Maven build and versioning](../04-maven/README.md). Every build gets a version, and Jenkins keeps the jar.

All code is in this repo, and every step is in the Dev.to article. Links are in the video description. Questions? Comment on the video.
