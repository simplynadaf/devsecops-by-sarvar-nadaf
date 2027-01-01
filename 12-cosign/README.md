# ✍️ Cosign: sign the image, then prove it

> Part 12 of **DevSecOps by Sarvar Nadaf**. Last time Trivy scanned our image and main pushed it to Docker Hub. But anyone who pulls `sarvar04/devsecops-course-site` has no way to know that our pipeline built it, or that nobody swapped it on the way. Today **Cosign** signs the exact image we push, by its **digest**, with a private key that only Jenkins has. Then the pipeline, and anyone else, verifies it with our **public key**, which lives in the repo.

| | |
|---|---|
| ⏱️ Time | about 30 minutes (watch at 1.5x or 2x if you like) |
| 💰 Cost | Jenkins on a t3.medium ($0.0448 per hour) and the tools server on a t3.large ($0.0896 per hour), in ap-south-1, only while they run. Cosign is free and open source. Stop both servers when you finish |
| 🎯 Result | seventeen stages: the fifteen from part 11, then `Cosign Image Signing` and `Cosign Signature Verify`, both on main only. Every image main pushes is signed, and the signature sits next to it on Docker Hub |
| 🧰 Needs | the state from [part 11](../11-trivy/README.md): main pushes `sarvar04/devsecops-course-site:<version>` and `:latest` to Docker Hub. You also need a Docker Hub login, because we make a fresh access token today |
| 🎬 Video | on [YouTube @sarvar-nadaf](https://www.youtube.com/@sarvar-nadaf), link added on release day |
| ✍️ Article | on [Dev.to](https://dev.to/sarvar_04), link added on release day |
| 🌐 Course page | [devsecops.sarvarnadaf.com/parts/cosign-image-signing](https://devsecops.sarvarnadaf.com/parts/cosign-image-signing/) |

**Measured in the recorded run (1 Jan 2027):** Cosign v3.1.7, checked against its SHA-256 on the server and in every build. Before this part, `cosign verify` on `latest` (release 1.0.13) said `Error: no signatures found`. The key pair: `cosign.key` 653 bytes (encrypted with a password), `cosign.pub` 178 bytes. Branch build #1 on `feat/cosign`: green, with Docker Hub Push and both Cosign stages skipped because it is a branch. The pull request's own build: green, then squash merged. Main build #14 made release **1.0.14**: Trivy Image Scan 12.6 s, Docker Hub Push 18.3 s, Cosign Image Signing 13.7 s, Cosign Signature Verify 4.6 s. The signed digest: `sha256:5eb632eb2b913416c7e045f61f05e36e8a4e4dd6a99036f1121a7a3749bed5e2`. Then `cosign verify` from the terminal passed too, with the same public key.

---

## 📸 Proof from the recording

Every screenshot in this lesson is a frame from the real recorded run, nothing staged.

| | |
|---|---|
| ![Unsigned](screenshots/08-verify-unsigned-no-signatures.png)<br><sub>Before: `latest` has no signature</sub> | ![Sign the digest](screenshots/13-sign-the-digest.png)<br><sub>We sign the digest, not a tag</sub> |
| ![Skipped on branch](screenshots/20-cosign-skipped-on-branch.png)<br><sub>Branch build: Cosign skipped, only main signs</sub> | ![Main seventeen green](screenshots/25-main-seventeen-green.png)<br><sub>Main #14: all seventeen green</sub> |
| ![Pushing signature](screenshots/27-signature-pushed.png)<br><sub>The signature pushed to Docker Hub</sub> | ![Terminal verify](screenshots/29-terminal-verify-ok.png)<br><sub>Anyone can verify 1.0.14 with `cosign.pub`</sub> |

---

## 📁 What's in this folder

| File | What it is |
|---|---|
| [`code/cosign-stages.groovy`](code/cosign-stages.groovy) | the two Cosign stages, pasted after Docker Hub Push |
| [`code/Jenkinsfile`](code/Jenkinsfile) | the full Jenkinsfile after this part, seventeen stages |
| [`../cosign.pub`](../cosign.pub) | the public key at the root of the repo. The pipeline verifies with it, and so can you |
| [`screenshots/`](screenshots/) | 31 screenshots from the recorded run, one per step |

🎬 Watch the video, then follow the steps below. Every command is here, in the same order as on screen.

---

## 🧠 The words you need first

| Word | What it means |
|---|---|
| **Signature** | proof, made with a private key, that a specific thing came from you and was not changed |
| **Key pair** | two keys made together. The **private key** signs and must stay secret. The **public key** only verifies, so you can share it with everyone |
| **Digest** | the image's fingerprint: `sha256:` plus 64 hex characters, computed from its content. Change one byte and the digest changes. A tag like `latest` can move to another image; a digest cannot |
| **Cosign** | the Sigstore project's tool to sign and verify container images. It stores the signature in the same registry, next to the image |
| **Transparency log (Rekor)** | a public, append-only log of signatures run by Sigstore. Cosign 3 adds every signature there by default, so a signature cannot be quietly removed or back-dated |

**Why sign when we already scan?** Trivy tells us the image was clean when we built it. A signature tells whoever *runs* it that this is the image we built. Without it, someone with access to the registry could push a different image under our tag, and nobody would notice.

---

## 1. Where we left off

Main build #13, fifteen stages, all green. Main pushes the image to Docker Hub, but nobody can prove that our pipeline pushed it.

![Where we left off](screenshots/01-where-we-left-off.png)

On Docker Hub, `1.0.13` and `latest` are public, so anyone can pull them.

![Docker Hub tags](screenshots/02-docker-hub-unsigned-tags.png)

### A fresh Docker Hub token

I deleted last part's token right after that recording, so main can't push yet. In Docker Hub: **Account settings** > **Personal access tokens** > **Generate new token**. Description `jenkins-devsecops-course`, expiration **30 days**, access **Read & Write**.

![Token settings](screenshots/03-token-30-days-read-write.png)

Docker Hub shows the token only once, so copy it now.

![Token shown once](screenshots/04-token-shown-once.png)

> 🔐 You saw my token in the video. I'm not hiding it because I deleted it right after the recording. Make your own, and never share yours.

In Jenkins: **Manage Jenkins** > **Credentials** > **System** > **Global credentials** > **Add Credentials**, kind **Username with password**, username `sarvar04` (use yours), password = the token, ID `dockerhub`.

![Stored in Jenkins](screenshots/05-jenkins-credential-dockerhub.png)

---

## 2. Install Cosign on the Jenkins server, checksum first

Connect to `jenkins-server` with EC2 Instance Connect. Download the release, check its SHA-256 against the value published with the release, then install it:

```bash
curl -fsSLo cosign https://github.com/sigstore/cosign/releases/download/v3.1.7/cosign-linux-amd64
echo "51c91de4d1a42872db0067b48518175e8cb08f6c1d53c21bdc8cb1c552f53afe  cosign" | sha256sum -c -
sudo install -m 755 cosign /usr/local/bin/cosign && rm cosign
cosign version | grep GitVersion
```

Expected: `cosign: OK`, then `GitVersion: v3.1.7`. We need Cosign here only to make the keys and to check things by hand. The pipeline downloads its own pinned copy.

![Install and checksum](screenshots/06-cosign-install-checksum.png)

---

## 3. Generate the key pair

```bash
cd ~ && cosign generate-key-pair
```

Cosign asks for a password twice. That password encrypts the private key, so the file alone is useless to a thief. Then:

```bash
ls -l cosign.* && cat cosign.pub
```

```
-rw-------. 1 ec2-user ec2-user 653 Jan  1 22:38 cosign.key
-rw-r--r--. 1 ec2-user ec2-user 178 Jan  1 22:38 cosign.pub
-----BEGIN PUBLIC KEY-----
...
-----END PUBLIC KEY-----
```

![Key pair](screenshots/07-generate-key-pair.png)

> 🔐 You saw my key and its password in the video. I'm not hiding them because I delete them right after this recording, so they won't work. Create your own and use your own, and never share yours.

---

## 4. Today's image: no signature

```bash
cosign verify --key cosign.pub sarvar04/devsecops-course-site:latest > /dev/null
```

```
Error: no signatures found
```

That is the problem we fix today: nobody can tell who built this image.

![No signatures found](screenshots/08-verify-unsigned-no-signatures.png)

---

## 5. Private key and password as Jenkins credentials

A Jenkins **Secret text** holds one line, and the key file has several, so we store it as base64:

```bash
base64 -w0 cosign.key; echo
```

**Manage Jenkins** > **Credentials** > **System** > **Global credentials** > **Add Credentials**, kind **Secret text**, twice:

| ID | Secret | Description |
|---|---|---|
| `cosign-private-key` | the base64 line from above | Cosign private key, encrypted, base64 |
| `cosign-password` | the password you typed in step 3 | Password of the Cosign private key |

![Both credentials](screenshots/09-jenkins-credentials-key-password.png)

---

## 6. Remove the private key from the server

Jenkins has it now, so the file must go. `shred` overwrites it before deleting it:

```bash
shred -u cosign.key && ls cosign.*
```

Only `cosign.pub` is left.

![Shred](screenshots/10-shred-private-key.png)

---

## 7. Pull main, start a branch, add the public key

```bash
cd ~/devsecops-by-sarvar-nadaf
git switch main && git pull
git switch -c feat/cosign
cp ~/cosign.pub . && ls cosign.pub
```

![New branch and cosign.pub](screenshots/11-pull-new-branch-cosign-pub.png)

---

## 8. The two Cosign stages

Open the Jenkinsfile in nano and paste [`code/cosign-stages.groovy`](code/cosign-stages.groovy) right after the **Docker Hub Push** stage. Line by line:

**Pinned version and checksum.** The same rule as Trivy: a fixed version, checked on every build, so a changed download fails the build.

![Pinned](screenshots/12-cosign-pinned-sha256.png)

**Sign the digest, not a tag.** `docker inspect` gives us the digest Docker Hub returned when Docker Hub Push uploaded the image. We save it to `image-digest.txt` so the verify stage checks exactly the same image.

![Digest](screenshots/13-sign-the-digest.png)

**The private key stays in memory.** It's decoded into the variable `COSIGN_KEY`, never into a file. `set +x` matters: Jenkins prints every command it runs, and it masks only the stored base64 form, not the decoded key. I found this in my test pipeline, where the decoded key showed up in the log, so I added `set +x`.

![Key in memory](screenshots/14-key-in-memory-set-x.png)

**Sign it.** `cosign sign --yes --key env://COSIGN_KEY "$IMAGE_DIGEST"`. Cosign reads the password from `COSIGN_PASSWORD`, which Jenkins fills from the credential.

![Sign](screenshots/15-cosign-sign.png)

**Verify it like any user would.** The next stage verifies with `cosign.pub` from the repo, not with anything secret. If anyone can verify it, so can the pipeline.

![Verify stage](screenshots/16-cosign-verify-stage.png)

Both stages have `when { branch 'main' }`: only what main pushes gets signed. Check the count:

```bash
grep -n "stage('" Jenkinsfile
```

Seventeen stages, the last two are the new Cosign ones.

![Seventeen stages](screenshots/17-seventeen-stages.png)

---

## 9. Commit and push

```bash
git add -A && git status --short
git commit -m "ci: sign the pushed image with Cosign and verify it"
git push -u origin feat/cosign
```

![Push](screenshots/18-push.png)

---

## 10. The branch build, live

The branch build runs all fifteen checks, and it's green. Docker Hub Push and both Cosign stages are skipped, because this isn't main.

![Branch green](screenshots/19-branch-green.png)
![Skipped on the branch](screenshots/20-cosign-skipped-on-branch.png)

---

## 11. The pull request and the merge

**Compare & pull request**, create it, and the pull request's own build runs the full pipeline. When the checks are green: **Squash and merge**, then delete the branch.

![Compare and PR](screenshots/21-compare-pr.png)
![PR build green](screenshots/22-pr-build-green.png)
![Checks green](screenshots/23-checks-green.png)
![Merged](screenshots/24-merged-branch-deleted.png)

---

## 12. Main: push, sign, verify

Main build #14, seventeen stages, all green. It made release 1.0.14.

![Main seventeen green](screenshots/25-main-seventeen-green.png)

The Cosign Image Signing log: it signs `sarvar04/devsecops-course-site@sha256:5eb632eb…` and pushes the signature to Docker Hub. The long notice above that line is Sigstore's: with Cosign 3, the signature is also recorded in the public Rekor transparency log.

![Sign log](screenshots/26-signed-by-digest.png)
![Pushing signature](screenshots/27-signature-pushed.png)

The Cosign Signature Verify log:

```
The following checks were performed on each of these signatures:
  - The cosign claims were validated
  - Existence of the claims in the transparency log was verified offline
  - The signatures were verified against the specified public key
```

![Verify log](screenshots/28-verify-log.png)

---

## 13. Verify it yourself

Back in the terminal, with the same public key:

```bash
cd ~ && cosign verify --key cosign.pub sarvar04/devsecops-course-site:1.0.14 > /dev/null
```

The same three checks pass. Anyone with `cosign.pub` from our repo can run this command.

![Terminal verify](screenshots/29-terminal-verify-ok.png)

On Docker Hub, 1.0.14 is there. Cosign stored the signature next to it in the same repository.

![Docker Hub 1.0.14](screenshots/30-docker-hub-1-0-14.png)

---

## 14. Stop both servers

EC2 console, filter **Instance state = running**, select both servers, **Instance state**, **Stop instance**.

![Stopping](screenshots/31-servers-stopping.png)

---

## 🛠️ Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| The decoded private key printed in the Jenkins log | the `sh` step runs with `-x`, and Jenkins masks only the stored (base64) secret | `set +x` before decoding the key, `set -x` after |
| `Error: no signatures found` | the image was never signed, or you verify a different tag or digest than the one signed | sign by digest in the pipeline, and verify that exact image |
| `no matching attestations: ... transparency log certificate does not match` | verifying with a different public key than the one that signed | use the `cosign.pub` made together with the private key in Jenkins |
| The `Compare & pull request` banner offers another branch | GitHub shows the branch you pushed most recently, which may not be yours | check the branch name before you click; open the pull request from your branch |
| Docker Hub Push fails with `unauthorized` | the Docker Hub token expired or was deleted | make a new token and update the `dockerhub` credential in Jenkins |

---

## ➡️ Next

Part 13: Terraform and Checkov, and our own private Kubernetes cluster on AWS. We stop clicking servers together in the console and describe them as code, and Checkov scans that code for security mistakes before anything is created.

All code is in this repo, and every step is in the Dev.to article. Links are in the video description. Questions? Comment on the video.
