<div align="center">

<img src="images/cover.png" alt="DevSecOps by Sarvar Nadaf: ship secure software, from commit to prod" width="100%">

# 🛡️ DevSecOps by Sarvar Nadaf

### A free, hands-on course: build a production-grade DevSecOps pipeline on AWS with open-source tools, from the first commit to a canary release in prod.

[![Java 21](https://img.shields.io/badge/Java-21-4fe3c1?style=flat-square&logo=openjdk&logoColor=white&labelColor=0b0e14)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot 4.2](https://img.shields.io/badge/Spring_Boot-4.2.1-4fe3c1?style=flat-square&logo=springboot&logoColor=white&labelColor=0b0e14)](https://spring.io/projects/spring-boot)
[![Jenkins](https://img.shields.io/badge/CI-Jenkins-6f9bff?style=flat-square&logo=jenkins&logoColor=white&labelColor=0b0e14)](https://www.jenkins.io)
[![Amazon EKS](https://img.shields.io/badge/Deploy-Amazon_EKS-f2b34a?style=flat-square&logo=amazoneks&logoColor=white&labelColor=0b0e14)](https://aws.amazon.com/eks/)
[![Region](https://img.shields.io/badge/Region-ap--south--1-f2b34a?style=flat-square&logo=amazonwebservices&logoColor=white&labelColor=0b0e14)](https://aws.amazon.com/about-aws/global-infrastructure/regions_az/)
[![Coverage](https://img.shields.io/badge/coverage-86.0%25-4fe3c1?style=flat-square&labelColor=0b0e14)](#-production-choices)
[![License: MIT](https://img.shields.io/badge/License-MIT-6f9bff?style=flat-square&labelColor=0b0e14)](LICENSE)

[![Course site](https://img.shields.io/badge/Course_site-devsecops.sarvarnadaf.com-4fe3c1?style=flat-square&logo=googlechrome&logoColor=white&labelColor=0b0e14)](https://devsecops.sarvarnadaf.com)
[![YouTube](https://img.shields.io/badge/YouTube-@sarvar--nadaf-f2626a?style=flat-square&logo=youtube&logoColor=white&labelColor=0b0e14)](https://www.youtube.com/@sarvar-nadaf)
[![Playlist](https://img.shields.io/badge/Playlist-watch_in_order-f2626a?style=flat-square&logo=youtube&logoColor=white&labelColor=0b0e14)](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA)
[![Dev.to](https://img.shields.io/badge/Dev.to-sarvar__04-e9edf4?style=flat-square&logo=devdotto&logoColor=white&labelColor=0b0e14)](https://dev.to/sarvar_04)
[![LinkedIn](https://img.shields.io/badge/LinkedIn-sarvar04-6f9bff?style=flat-square&logo=linkedin&logoColor=white&labelColor=0b0e14)](https://www.linkedin.com/in/sarvar04/)
[![GitHub](https://img.shields.io/badge/GitHub-simplynadaf-e9edf4?style=flat-square&logo=github&logoColor=white&labelColor=0b0e14)](https://github.com/simplynadaf)

[![GitHub stars](https://img.shields.io/github/stars/simplynadaf/devsecops-by-sarvar-nadaf?style=social)](https://github.com/simplynadaf/devsecops-by-sarvar-nadaf/stargazers)
[![GitHub forks](https://img.shields.io/github/forks/simplynadaf/devsecops-by-sarvar-nadaf?style=social)](https://github.com/simplynadaf/devsecops-by-sarvar-nadaf/network/members)

> ### 30 parts, 38 open source tools, 14 pipeline stages, 3 environments. Every part adds to one real pipeline, breaks something on purpose, and fixes it on screen.

| 🧩 | 🛠️ | 🧪 | 🌍 |
|:---:|:---:|:---:|:---:|
| **30 parts** | **38 tools** | **33 tests** | **3 environments** |
| <sub>part 00 to part 29, in pipeline order</sub> | <sub>each with a page: what, why, gate, config, errors</sub> | <sub>JUnit 5 + Mockito, 86.0% line coverage, gate at 80%</sub> | <sub>dev, preprod, prod on one EKS cluster</sub> |

[What It Is](#-what-it-is) · [Follow Along](#-follow-along-part-by-part) · [How It Works](#-how-it-works) · [Curriculum](#-the-curriculum) · [Getting Started](#-getting-started) · [Production Choices](#-production-choices) · [Troubleshooting](#-troubleshooting) · [FAQ](#-faq) · [Series](#-video-article-and-series)

</div>

---

<img src="images/banners/01-what-it-is.png" alt="What It Is" width="100%">

## 🤔 What It Is

Two things in one repo:

| | |
|---|---|
| 🎓 **A course** | A beginner-friendly series that builds a real DevSecOps pipeline on AWS with open-source tools: Jenkins, Gitleaks, SonarQube, OWASP Dependency-Check, Trivy, Cosign, Terraform, Helm, Kyverno, Argo CD, Prometheus and more. |
| 🌐 **The app it ships** | The course website itself: a Spring Boot site with a JSON API. Every part adds a page here, and that change travels through every pipeline stage before it goes live. |

**What is in the repo today**

| Path | What it holds |
|---|---|
| `app/` | Spring Boot 4.2.1 site on Java 21, Maven wrapper, 33 unit and web tests |
| `app/src/main/resources/content/` | All course content as JSON: parts, tools, stages, environments, glossary, FAQ |
| `app/src/main/resources/static/` | The front end: no framework, no build step, strict Content-Security-Policy |
| `00-course-intro/`, `01-jenkins-on-aws/`, ... | One folder per part: the step by step lesson (`README.md`), its code (`code/`) and screenshots from the recorded run (`screenshots/`) |
| `Jenkinsfile` | The pipeline. It starts small and grows one stage per part |
| `cosign.pub` | The public key that verifies our signed images (part 12) |
| `docs/` | Brand source for the cover and banners |

---

<img src="images/banners/03-how-it-works.png" alt="How It Works" width="100%">

## 🧠 How It Works

```mermaid
flowchart LR
    A[content/*.json] -->|loaded once at start-up| B[ContentLoader]
    B --> C{ContentValidator}
    C -->|invalid: refuse to boot| X[startup fails]
    C -->|valid| D[ContentService]
    D --> E["/api/* JSON"]
    D --> F["/sitemap.xml + robots.txt"]
    E --> G[Front end: app.js router]
    G --> H[Browser]
    I[SITE_ENVIRONMENT, SITE_VERSION, SITE_COMMIT] --> E
```

**The key design decision: content is data, and bad data never boots.** All course text lives in JSON. At start-up the app checks that ids are unique, slugs are valid, every part status is known, and every tool a part or stage mentions really exists. If anything is wrong it refuses to start, with every problem listed at once. The same checks run in the unit tests, so a typo fails the build long before it reaches prod.

**One image, three environments.** The site reads `SITE_ENVIRONMENT`, `SITE_VERSION` and `SITE_COMMIT` from environment variables and shows them in the top bar and footer, so you can see the same image moving from dev to preprod to prod.

| Layer | Choice |
|---|---|
| Runtime | Java 21, Spring Boot 4.2.1 (web MVC, actuator, validation), virtual threads |
| API | Read-only JSON, RFC 9457 problem details for 404s, 5-minute cache on detail pages |
| Front end | Plain HTML, CSS and JavaScript; History API routing; no inline scripts or styles |
| Tests | JUnit 5, Mockito, Spring `MockMvcTester`, JaCoCo line-coverage gate at 80% |
| Build | Maven wrapper (`./mvnw`), so Jenkins needs only a JDK |

---

## 🧭 Follow Along, Part by Part

Each part folder is a complete lesson: every step and command from the video, the code, the errors we hit, and screenshots from the recorded run. Start at part 00, and watch every part in order in the [📺 course playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA).

| Part | Lesson | Watch and read | What you build |
|---|---|---|---|
| 00 | [`00-course-intro`](00-course-intro/README.md) | [▶️ Video](https://youtu.be/uqAq9QpGdjE) · [✍️ Article](https://dev.to/aws-builders/devsecops-full-course-on-aws-the-plan-the-tools-and-a-safe-budget-1c6p) | The whole pipeline in one picture, the course website, what it costs, root MFA and a $10 budget alert |
| 01 | [`01-jenkins-on-aws`](01-jenkins-on-aws/README.md) | [▶️ Video](https://youtu.be/GKTMiUWnqIE) · [✍️ Article](https://dev.to/aws-builders/install-jenkins-on-ec2-amazon-linux-2023-with-user-data-4ie5) | Jenkins LTS on EC2 with one user data script; break port 8080 and fix it |
| 02 | [`02-git-webhooks`](02-git-webhooks/README.md) | [📺 Playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA) | A private repo to Jenkins: GitHub App, Elastic IP, webhook (405 on purpose), deploy key, PR #1 |
| 03 | [`03-gitleaks`](03-gitleaks/README.md) | [📺 Playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA) | A Secret scan stage with Gitleaks, a fake key that fails the build, a pre-commit hook, PR #2 |
| 04 | [`04-maven`](04-maven/README.md) | [📺 Playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA) | CI friendly versions, Version and Build stages, the jar archived, PR #3, release v1.0.4 |
| 05 | [`05-unit-tests`](05-unit-tests/README.md) | [📺 Playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA) | A Mockito unit test, a Unit tests stage with JUnit and JaCoCo coverage in Jenkins, a removed security header fails a test, git revert, PR #4 |
| 06 | [`06-sonarqube`](06-sonarqube/README.md) | [📺 Playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA) | SonarQube 26.12 + PostgreSQL on its own EC2, our own profile and DevSecOps Quality Gate, the gate fails the pipeline, fix and tune, clear stage names, PR #5 |
| 07 | [`07-semgrep`](07-semgrep/README.md) | [📺 Playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA) | Semgrep 1.190.0 as its own stage after Gitleaks, the community Java rules plus our own rule, findings in Jenkins with Warnings NG, SQL injection fails the pipeline in seconds, prepared statement + test, PR #6 |
| 08 | [`08-dependency-check`](08-dependency-check/README.md) | [📺 Playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA) | OWASP Dependency-Check 13.1.0 (SCA) as its own stage after Set Version, a free NVD API key as a Jenkins secret, every vulnerability by severity in Jenkins, Log4Shell (Log4j 2.14.1) fails the pipeline, upgrade to 2.26.1, PR #7 |
| 09 | [`09-nexus`](09-nexus/README.md) | [📺 Playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA) | Nexus Repository CE 3.99.3 on the tools server: disk grown 30 to 50 GiB online, a real out of memory kill on 4 GiB fixed with a t3.large, releases vs snapshots, a least-privilege Jenkins user, the Nexus Publish stage, release 1.0.9 with the same SHA-1 as Jenkins, PR #8 |
| 10 | [`10-docker`](10-docker/README.md) | [📺 Playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA) | Docker 25 on the Jenkins server (disk grown 8 to 30 GiB online), a multi-stage Dockerfile pinned by digest with a non-root user and a health check, Hadolint 2.20.0 that catches `latest` and `USER root`, a hardened container smoke test, image 1.0.12 running our site, PR #9 |
| 11 | [`11-trivy`](11-trivy/README.md) | [📺 Playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA) | Docker Hub repository and a scoped token made live, Trivy 0.77.0 pinned by SHA-256 with its temp folder on the disk, a CycloneDX S Bom on every build, the gate stops 2 fixable HIGH in our own base image, Ubuntu's fixed packages, release 1.0.13 pushed to Docker Hub from main |
| 12 | [`12-cosign`](12-cosign/README.md) | [📺 Playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA) | A fresh Docker Hub token made live, Cosign 3.1.7 pinned by SHA-256, a key pair with the private key only in Jenkins (encrypted, never in a log), main signs every image it pushes by digest and the next stage verifies it with `cosign.pub`, release 1.0.14 signed |
| 13 | [`13-terraform-checkov`](13-terraform-checkov/README.md) | [📺 Playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA) | A least-privilege IAM role for Terraform, state in S3 with native locking, a VPC, a private EKS 1.37 cluster on spot nodes, a database server and an SSM jump box from official modules pinned by commit, Checkov IaC Scan with our own rule, apply 71, destroy 71 |

---

<img src="images/banners/04-curriculum.png" alt="The Curriculum" width="100%">

## 🗺️ The Curriculum

| Module | Parts |
|---|---|
| **Foundations** | [00 Course intro and a safe AWS setup](00-course-intro/README.md) |
| **CI foundations** | [01 Jenkins on AWS with user data](01-jenkins-on-aws/README.md) · [02 A private GitHub repo, Jenkins and webhooks](02-git-webhooks/README.md) · [03 Stop leaked secrets with Gitleaks](03-gitleaks/README.md) |
| **Build and code quality** | [04 Maven build, versioning and releases](04-maven/README.md) · [05 Unit testing with JUnit, Mockito and JaCoCo](05-unit-tests/README.md) · [06 SonarQube and the Quality Gate](06-sonarqube/README.md) · [07 Semgrep: find security bugs in our own code](07-semgrep/README.md) · [08 OWASP Dependency-Check: every library, checked](08-dependency-check/README.md) · [09 Nexus Repository: every tested jar gets a home](09-nexus/README.md) |
| **Containers and supply chain** | [10 Docker images done right, with Hadolint](10-docker/README.md) · [11 Trivy image scanning, then Docker Hub](11-trivy/README.md) · [12 Signing images with Cosign](12-cosign/README.md) |
| **Platform and environments** | [13 Terraform and Checkov: EKS as code](13-terraform-checkov/README.md) · 14 Secrets and least privilege · 15 Helm and dev, preprod, prod · 16 Deploy to EKS from Jenkins |
| **Testing a running app** | 17 Playwright end-to-end tests · 18 Load testing with k6 · 19 OWASP ZAP security scan |
| **Guard rails and runtime security** | 20 Kyverno: only signed images run · 21 Falco: runtime security with alerts to Telegram · 22 Kubescape and Prowler: cluster and AWS posture |
| **Production and GitOps** | 23 Argo CD: GitOps promotion to prod · 24 Canary releases with Argo Rollouts · 25 Monitoring: Prometheus, Grafana, Loki and Telegram · 26 Database changes across environments · 27 DefectDojo: every finding in one dashboard |
| **Capstone** | 28 The full pipeline, end to end · 29 Teardown to $0, and the site goes static |

Parts with a link are recorded; the rest follow in order. Live status on [the course site](https://devsecops.sarvarnadaf.com/curriculum).

Every part has a planned failure (a leaked key, a failed Quality Gate, a critical CVE, an unsigned image) that we read and fix together.

---

<img src="images/banners/05-getting-started.png" alt="Getting Started" width="100%">

## 🚀 Getting Started

**Prerequisites:** Java 21, or just Docker. The Maven wrapper downloads Maven for you.

1. Clone and build (runs all 33 tests and the coverage gate):

   ```bash
   git clone https://github.com/simplynadaf/devsecops-by-sarvar-nadaf.git
   cd devsecops-by-sarvar-nadaf/app
   ./mvnw clean verify
   ```

   Expected: `BUILD SUCCESS`, and a coverage report in `target/site/jacoco/index.html`.

2. Run it:

   ```bash
   SITE_ENVIRONMENT=dev java -jar target/devsecops-course-site.jar
   ```

   Open http://localhost:8080. The badge in the top bar says `DEV`.

3. Or with Docker only, no Java on your machine:

   ```bash
   docker run --rm -v "$PWD":/src -w /src eclipse-temurin:21-jdk ./mvnw -B verify
   ```

**Settings** (same image everywhere, values from the environment):

| Variable | Example | Used for |
|---|---|---|
| `SITE_ENVIRONMENT` | `dev`, `preprod`, `prod` | top-bar badge; only `prod` lets search engines in |
| `SITE_VERSION` | `0.1.0` | footer and About page |
| `SITE_COMMIT` | Git SHA | footer and About page |
| `SITE_BASE_URL` | `https://devsecops.sarvarnadaf.com` | sitemap and robots.txt |

**API**

| Endpoint | Returns |
|---|---|
| `GET /api/course`, `/api/modules`, `/api/parts/{slug}` | course, modules with parts, one part |
| `GET /api/tools`, `/api/tools/{id}` | all tools, one tool plus the parts that teach it |
| `GET /api/stages`, `/api/environments` | pipeline stages, environment comparison |
| `GET /api/glossary`, `/api/faq`, `/api/search?q=` | glossary, FAQ, search |
| `GET /api/site`, `/actuator/health` | environment, version, commit; liveness and readiness |

**Project tree**

```
.
├── app/
│   ├── mvnw, pom.xml
│   └── src/
│       ├── main/java/com/sarvarnadaf/devsecops/{api,content,web}/
│       ├── main/resources/{content,static}/
│       └── test/java/...                  33 tests
├── 00-course-intro/                      lesson README (the plan, costs, root MFA, budget alert)
├── 01-jenkins-on-aws/                     lesson README, code/install-jenkins.sh, screenshots/
├── 02-git-webhooks/                       lesson README, code/Jenkinsfile, screenshots/
├── 03-gitleaks/                           lesson README, code/ (stage, pre-commit hook), screenshots/
├── 04-maven/                              lesson README, code/ (stages, pom changes), screenshots/
├── 05-unit-tests/                         lesson README, code/ (unit test, Jenkinsfile), screenshots/
├── 06-sonarqube/                          lesson README, code/ (stages, practice code, solution), screenshots/
├── 07-semgrep/                            lesson README, code/ (stage, rule, vulnerable and fixed code, test), screenshots/
├── 08-dependency-check/                  lesson README, code/ (stage, Jenkinsfile, vulnerable and fixed Log4j), screenshots/
├── 09-nexus/                             lesson README, code/ (Nexus Publish stage, pom additions, settings.xml, Jenkinsfile), screenshots/
├── 10-docker/                            lesson README, code/ (Dockerfile, .dockerignore, Hadolint and Docker stages, teammate's broken Dockerfile, Jenkinsfile), screenshots/
├── 11-trivy/                             lesson README, code/ (Trivy and Docker Hub Push stages, Dockerfile, Jenkinsfile), screenshots/
├── 12-cosign/                            lesson README, code/ (the two Cosign stages, Jenkinsfile), screenshots/
├── 13-terraform-checkov/                 lesson README, code/ (Checkov stage, Jenkinsfile), screenshots/
├── infra/                                 Terraform: VPC, private EKS, database server, jump box, IAM policy, our Checkov rule (part 13)
├── Jenkinsfile
├── cosign.pub                             the public key that verifies our signed images (part 12)
├── docs/                                  brand.html, render.py
└── images/                                cover and section banners
```

**Teardown:** nothing to tear down locally; stop the process. Each AWS part has its own clean-up box.

---

<img src="images/banners/06-production-choices.png" alt="Production Choices" width="100%">

## 🏭 Production Choices

| Choice | Why | How it is checked |
|---|---|---|
| Content validated at start-up | A broken release should fail in CI, not in front of users | `ContentValidatorTest` covers every rule; the app refuses to boot on bad content |
| Strict Content-Security-Policy, no inline code | Blocks injected scripts and styles; OWASP ZAP checks these headers later in the course | `SiteWebTest` asserts every header and that the CSP has no `unsafe-inline` |
| `robots.txt` per environment | dev and preprod must never show up in Google | `SeoControllerTest`: prod allows crawlers, every other environment blocks all |
| Coverage gate at 80% | Untested code cannot ship by accident | JaCoCo `check` fails `mvn verify` below 0.80 (now 86.0% line coverage) |
| No em or en dashes in content | House style for the whole course | `NoEmDashTest` scans content, HTML, JS and CSS |
| 404 page is the app shell | Unknown URLs get the branded 404, not a server error page | A test keeps `error/404.html` identical to `index.html` |
| Accessibility | Beginners use screen readers and keyboards too | axe-core: 0 WCAG 2 AA violations on all 10 page types |
| Responsive | Many learners watch and follow on a phone | No horizontal overflow at 12 sizes, 360 px to 2560 px |

---

<img src="images/banners/07-troubleshooting.png" alt="Troubleshooting" width="100%">

## 🐛 Troubleshooting

Every row below happened while building this repo.

| Symptom | Cause | Fix |
|---|---|---|
| `No qualifying bean of type 'SiteProperties'` in `@WebMvcTest` | Web slice tests do not scan `@ConfigurationProperties` records | Add `@EnableConfigurationProperties(SiteProperties.class)` to the test class |
| `Failed to instantiate ContentService: No default constructor found` | The class has two constructors and Spring could not pick one | Mark the main constructor `@Autowired` |
| Page looks unstyled in places, console shows CSP errors | `style-src 'self'` blocks inline `style="..."` attributes | Move every inline style into a CSS class |
| Unknown URL shows "Whitelabel Error Page" | No error page for 404 | Add `static/error/404.html` and set `server.error.whitelabel.enabled: false` |
| Web manifest ignored by the browser | Served as `application/octet-stream` with `X-Content-Type-Options: nosniff` | Map `webmanifest` to `application/manifest+json` in `application.yml` |
| Tool pages wider than a phone screen | A grid column of `1fr` grew to fit the code block | Use `minmax(0, 1fr)` so long code scrolls inside its box |
| `target/` owned by root after a Docker build | The Maven container ran as root | Run it with `-u $(id -u):$(id -g)` |

---

<img src="images/banners/08-faq.png" alt="FAQ" width="100%">

## ❓ FAQ

<details>
<summary><b>Is the course free?</b></summary>

Yes. Videos, articles and code are free. You only pay AWS for what you run, and every part has a cost and clean-up box.
</details>

<details>
<summary><b>How much will AWS cost me?</b></summary>

The Jenkins parts use one small EC2 instance that you stop after each session. The EKS parts cost more: the cluster itself is billed per hour on top of the worker nodes (see [Amazon EKS pricing](https://aws.amazon.com/eks/pricing/)), so you create it, follow the part, and destroy it with Terraform.
</details>

<details>
<summary><b>Why ap-south-1 (Mumbai)?</b></summary>

A fresh region used only for this course, so nothing collides with other work and teardown is easy to verify.
</details>

<details>
<summary><b>Why Jenkins and not GitHub Actions?</b></summary>

Jenkins is still what many companies run, and running it yourself teaches how CI really works. GitHub Actions in this repo only guards the repo itself (tests and secret scan on every pull request).
</details>

<details>
<summary><b>Is Terraform open source?</b></summary>

Not any more: since 2023 it uses the Business Source License. OpenTofu is the open-source fork and can replace it in the Terraform part.
</details>

---

<img src="images/banners/09-series.png" alt="Video, Article and Series" width="100%">

## 🎬 Video, Article and Series

| | |
|---|---|
| 🎥 Videos | One per part, in order, in the [📺 course playlist](https://www.youtube.com/playlist?list=PLDPH6lhuRNGA) on [YouTube @sarvar-nadaf](https://www.youtube.com/@sarvar-nadaf). Start with [part 00](https://youtu.be/uqAq9QpGdjE) |
| ✍️ Articles | One per part on [Dev.to](https://dev.to/sarvar_04), every step and command with screenshots. Start with [part 00](https://dev.to/aws-builders/devsecops-full-course-on-aws-the-plan-the-tools-and-a-safe-budget-1c6p) |
| 📘 Lessons | One folder per part in this repo, see [Follow Along](#-follow-along-part-by-part) |
| 🌐 Course site | [devsecops.sarvarnadaf.com](https://devsecops.sarvarnadaf.com): curriculum, progress tracker, tool pages |

**Other builds by Sarvar**

| Build | Repo |
|---|---|
| RAG agent with n8n and Amazon Bedrock | [n8n-bedrock-rag-agent-on-aws](https://github.com/simplynadaf/n8n-bedrock-rag-agent-on-aws) |
| Chat agent with n8n and Amazon Bedrock | [n8n-bedrock-chat-agent-on-aws](https://github.com/simplynadaf/n8n-bedrock-chat-agent-on-aws) |
| Ops agent with n8n and Amazon Bedrock | [n8n-bedrock-ops-agent-on-aws](https://github.com/simplynadaf/n8n-bedrock-ops-agent-on-aws) |
| AWS audit agent with Strands and Novita | [strands-novita-aws-audit-agent](https://github.com/simplynadaf/strands-novita-aws-audit-agent) |

---

## 🤝 Contributing

Ideas, fixes and new tool pages are welcome. Open an issue first for anything big. Course content lives in `app/src/main/resources/content/*.json`; run `./mvnw verify` before a pull request, because the build checks the content too.

## 📝 License

[MIT](LICENSE) © 2026 Sarvar Nadaf

## ⭐ Star History

[![Star History Chart](https://api.star-history.com/svg?repos=simplynadaf/devsecops-by-sarvar-nadaf&type=Date)](https://star-history.com/#simplynadaf/devsecops-by-sarvar-nadaf&Date)

---

<div align="center">

### Sarvar Nadaf
**Cloud Architect at Deloitte · AWS Community Builder**

[![Website](https://img.shields.io/badge/Website-sarvarnadaf.com-4fe3c1?style=flat-square&logo=googlechrome&logoColor=white&labelColor=0b0e14)](https://sarvarnadaf.com)
[![YouTube](https://img.shields.io/badge/YouTube-@sarvar--nadaf-f2626a?style=flat-square&logo=youtube&logoColor=white&labelColor=0b0e14)](https://www.youtube.com/@sarvar-nadaf)
[![Dev.to](https://img.shields.io/badge/Dev.to-sarvar__04-e9edf4?style=flat-square&logo=devdotto&logoColor=white&labelColor=0b0e14)](https://dev.to/sarvar_04)
[![LinkedIn](https://img.shields.io/badge/LinkedIn-sarvar04-6f9bff?style=flat-square&logo=linkedin&logoColor=white&labelColor=0b0e14)](https://www.linkedin.com/in/sarvar04/)
[![X](https://img.shields.io/badge/X-@SarvarN__04-e9edf4?style=flat-square&logo=x&logoColor=white&labelColor=0b0e14)](https://x.com/SarvarN_04)
[![Instagram](https://img.shields.io/badge/Instagram-@buildwithsarvar-f2b34a?style=flat-square&logo=instagram&logoColor=white&labelColor=0b0e14)](https://www.instagram.com/buildwithsarvar/)
[![Facebook](https://img.shields.io/badge/Facebook-buildwithsarvar-6f9bff?style=flat-square&logo=facebook&logoColor=white&labelColor=0b0e14)](https://www.facebook.com/61597673197019/)
[![GitHub](https://img.shields.io/badge/GitHub-simplynadaf-e9edf4?style=flat-square&logo=github&logoColor=white&labelColor=0b0e14)](https://github.com/simplynadaf)
[![AWS Builder](https://img.shields.io/badge/AWS_Builder-@sarvar-f2b34a?style=flat-square&logo=amazonwebservices&logoColor=white&labelColor=0b0e14)](https://builder.aws.com/community/@sarvar)

⭐ If this helps you learn, star the repo so more beginners find it.

</div>
