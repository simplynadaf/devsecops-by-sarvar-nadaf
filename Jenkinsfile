// The course pipeline. It starts small and grows one stage per part.
pipeline {
  agent any

  options {
    timestamps()
    disableConcurrentBuilds()
    buildDiscarder(logRotator(numToKeepStr: '20'))
    timeout(time: 30, unit: 'MINUTES')
    skipDefaultCheckout()   // our Checkout stage does it once
  }

  stages {
    stage('SCM Checkout') {
      steps { checkout scm }
    }

    stage('Gitleaks Secret Scan') {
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

    stage('Hadolint Dockerfile Lint') {
      // Hadolint reads our Dockerfile before anything is built: unpinned images, root users, bad shell habits.
      // Pinned version + pinned SHA-256, like Gitleaks. Any warning or error fails this stage
      environment {
        HADOLINT_VERSION = '2.20.0'
        HADOLINT_SHA256  = 'dd80566ef40c34262073b2a01cef83e1d7c7aabafcc389723cc8e2d8a1688c3a'
      }
      steps {
        sh '''
          set -eu
          mkdir -p .tools
          curl -fsSL -o .tools/hadolint "https://github.com/hadolint/hadolint/releases/download/v${HADOLINT_VERSION}/hadolint-linux-x86_64"
          echo "${HADOLINT_SHA256}  .tools/hadolint" | sha256sum -c -
          chmod +x .tools/hadolint
          .tools/hadolint --no-fail -f json app/Dockerfile > hadolint.json
          .tools/hadolint --no-color --failure-threshold warning app/Dockerfile
        '''
      }
      post {
        // Warnings Next Generation plugin: every Hadolint finding with its rule and line, per build
        always { recordIssues(enabledForFailure: true, tools: [hadoLint(pattern: 'hadolint.json')]) }
      }
    }

    stage('Checkov IaC Scan') {
      // Checkov reads our Terraform, and the modules it uses, before anything exists in AWS.
      // Pinned by image digest. Our own rule lives in infra/checkov-policies. Any failed check fails this stage
      environment {
        CHECKOV_IMAGE = 'bridgecrew/checkov:3.4.20@sha256:1c5f618d66e66483f015ece1beded362239ab77ac9de6841a3c89c44b2dadfb3'
      }
      steps {
        sh '''
          set -eu
          docker run --rm --user "$(id -u):$(id -g)" -e HOME=/tmp -v "$PWD:/src" -w /src "$CHECKOV_IMAGE" \
            -d infra --framework terraform --download-external-modules true \
            --external-checks-dir infra/checkov-policies --compact --quiet \
            -o cli -o junitxml --output-file-path console,checkov-junit.xml
        '''
      }
      post {
        // every check as a test result in Jenkins: passed, failed, and skipped with its reason
        always { junit allowEmptyResults: true, testResults: 'checkov-junit.xml' }
      }
    }

    stage('Set Version') {
      // main = a release candidate, 1.0.<build>. Branches and pull requests = snapshots nobody ships.
      steps {
        script {
          env.APP_VERSION = env.BRANCH_NAME == 'main' ? "1.0.${env.BUILD_NUMBER}" : "1.0.${env.BUILD_NUMBER}-SNAPSHOT"
          currentBuild.displayName = "#${env.BUILD_NUMBER} v${env.APP_VERSION}"
        }
      }
    }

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

    stage('Unit Tests & Coverage') {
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

    stage('Maven Build') {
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

    stage('Nexus Publish') {
      // the tested jar gets a home. main = a release 1.0.<build> in maven-releases, which can never be overwritten.
      // Branches and pull requests = snapshots in maven-snapshots. Maven picks the repository from the version.
      // NEXUS_URL is a Jenkins global property; the login comes from the nexus-deployer credential, never from the repo.
      // No -ntp here, so the log shows every "Uploaded to nexus-..." line
      steps {
        dir('app') {
          withCredentials([usernamePassword(credentialsId: 'nexus-deployer', usernameVariable: 'NEXUS_USER', passwordVariable: 'NEXUS_PASS')]) {
            sh './mvnw -B -s ../ci/maven-settings.xml deploy -DskipTests -Drevision=$APP_VERSION -Dnexus.url=$NEXUS_URL'
          }
        }
      }
    }

    stage('Docker Image Build') {
      // the image is built from the jar that passed every stage above, tagged with the same version as in Nexus
      steps {
        dir('app') {
          sh '''
            set -eu
            docker build -t devsecops-course-site:${APP_VERSION} \
              --label org.opencontainers.image.version=${APP_VERSION} \
              --label org.opencontainers.image.revision=$(git rev-parse HEAD) .
            docker image ls devsecops-course-site
          '''
        }
      }
    }

    stage('Container Smoke Test') {
      // start the image the way production will: read-only filesystem, no Linux capabilities, no privilege escalation.
      // It must answer as ready within 60 seconds, serve the home page, and run as a user that is not root
      steps {
        sh '''
          set -eu
          set +x   # print only our own messages, not every command
          name="smoke-${BUILD_NUMBER}-$$"
          trap 'docker rm -f "$name" >/dev/null 2>&1 || true' EXIT
          docker run -d --name "$name" --read-only --tmpfs /tmp --cap-drop ALL \
            --security-opt no-new-privileges -e SITE_VERSION=${APP_VERSION} devsecops-course-site:${APP_VERSION}
          for i in $(seq 1 60); do
            if docker exec "$name" curl -fs http://localhost:8080/actuator/health/readiness; then echo; echo "Ready after ${i}s"; break; fi
            if [ "$i" = 60 ]; then echo "Not ready after 60s"; docker logs "$name" | tail -50; exit 1; fi
            sleep 1
          done
          docker exec "$name" curl -fsS -o /dev/null -w 'Home page: HTTP %{http_code}\\n' http://localhost:8080/
          uid=$(docker exec "$name" id -u)
          echo "Runs as user id: $uid"
          if [ "$uid" = 0 ]; then echo "The container runs as root. Fix the USER in the Dockerfile"; exit 1; fi
          docker stats --no-stream --format 'Memory: {{.MemUsage}}' "$name"
        '''
      }
    }

    stage('Trivy Image Scan') {
      // Trivy checks every package in the image (Ubuntu and Java libraries) against known vulnerabilities.
      // Pinned version + pinned SHA-256: in March 2026 attackers published a fake Trivy release (CVE-2026-33634)
      environment {
        TRIVY_VERSION = '0.77.0'
        TRIVY_SHA256  = 'c9504e6ff8184b91e8e7266c84ad8538f76347f1e5488e07cb083855883cd9a6'
      }
      steps {
        sh '''
          set -eu
          mkdir -p .tools
          # /tmp is a small RAM disk on Amazon Linux 2023: Trivy's Java DB does not fit there
          mkdir -p .tools/tmp && export TMPDIR="$PWD/.tools/tmp"
          curl -fsSL -o .tools/trivy.tgz "https://github.com/aquasecurity/trivy/releases/download/v${TRIVY_VERSION}/trivy_${TRIVY_VERSION}_Linux-64bit.tar.gz"
          echo "${TRIVY_SHA256}  .tools/trivy.tgz" | sha256sum -c -
          tar -xzf .tools/trivy.tgz -C .tools trivy
          # the full result (every package, every severity) for Jenkins, and an SBOM made from it
          .tools/trivy image --no-progress --scanners vuln --list-all-pkgs --format json --output trivy.json devsecops-course-site:${APP_VERSION}
          .tools/trivy convert --format cyclonedx --output sbom.cdx.json trivy.json
          # the gate: any HIGH or CRITICAL vulnerability that already has a fix fails the build (same database, cached: about a second)
          .tools/trivy image --no-progress --scanners vuln --severity HIGH,CRITICAL --ignore-unfixed --exit-code 1 devsecops-course-site:${APP_VERSION}
        '''
      }
      post {
        always {
          // every finding in Jenkins with its severity, and the SBOM kept with the build
          recordIssues(enabledForFailure: true, tools: [trivy(pattern: 'trivy.json')])
          archiveArtifacts artifacts: 'sbom.cdx.json, trivy.json', allowEmptyArchive: true
        }
      }
    }

    stage('Docker Hub Push') {
      // only main pushes, and only an image that passed every stage above, including Trivy
      when { branch 'main' }
      environment { IMAGE_REPO = 'sarvar04/devsecops-course-site' }
      steps {
        withCredentials([usernamePassword(credentialsId: 'dockerhub', usernameVariable: 'DOCKERHUB_USER', passwordVariable: 'DOCKERHUB_TOKEN')]) {
          sh '''
            set -eu
            echo "$DOCKERHUB_TOKEN" | docker login -u "$DOCKERHUB_USER" --password-stdin
            docker tag devsecops-course-site:${APP_VERSION} ${IMAGE_REPO}:${APP_VERSION}
            docker tag devsecops-course-site:${APP_VERSION} ${IMAGE_REPO}:latest
            docker push ${IMAGE_REPO}:${APP_VERSION}
            docker push ${IMAGE_REPO}:latest
          '''
        }
      }
      post {
        always { sh 'docker logout' }   // never leave the token on the build server
      }
    }

    stage('Cosign Image Signing') {
      // only main: sign the exact image we just pushed, by its digest (a tag can move, a digest cannot)
      when { branch 'main' }
      environment {
        COSIGN_VERSION = '3.1.7'
        COSIGN_SHA256  = '51c91de4d1a42872db0067b48518175e8cb08f6c1d53c21bdc8cb1c552f53afe'
        IMAGE_REPO     = 'sarvar04/devsecops-course-site'
      }
      steps {
        withCredentials([
          usernamePassword(credentialsId: 'dockerhub', usernameVariable: 'DOCKERHUB_USER', passwordVariable: 'DOCKERHUB_TOKEN'),
          string(credentialsId: 'cosign-private-key', variable: 'COSIGN_KEY_B64'),
          string(credentialsId: 'cosign-password', variable: 'COSIGN_PASSWORD')
        ]) {
          sh '''
            set -eu
            mkdir -p .tools
            curl -fsSL -o .tools/cosign "https://github.com/sigstore/cosign/releases/download/v${COSIGN_VERSION}/cosign-linux-amd64"
            echo "${COSIGN_SHA256}  .tools/cosign" | sha256sum -c -
            chmod +x .tools/cosign
            # the digest the registry gave our image when Docker Hub Push uploaded it
            IMAGE_DIGEST=$(docker inspect --format '{{index .RepoDigests 0}}' ${IMAGE_REPO}:${APP_VERSION})
            echo "$IMAGE_DIGEST" > image-digest.txt
            echo "$DOCKERHUB_TOKEN" | docker login -u "$DOCKERHUB_USER" --password-stdin
            # the private key only lives in memory, never in a file. set +x: Jenkins prints every command,
            # and it would print the decoded key (it only masks the stored, base64 form)
            set +x
            export COSIGN_KEY="$(echo "$COSIGN_KEY_B64" | base64 -d)"
            set -x
            .tools/cosign sign --yes --key env://COSIGN_KEY "$IMAGE_DIGEST"
          '''
        }
      }
      post {
        always { sh 'docker logout' }
      }
    }

    stage('Cosign Signature Verify') {
      // check it the way anyone who pulls our image can: public key from the repo, image by digest
      when { branch 'main' }
      steps {
        sh '.tools/cosign verify --key cosign.pub "$(cat image-digest.txt)"'
      }
      post {
        success { archiveArtifacts artifacts: 'image-digest.txt' }
      }
    }
  }

  post {
    success { echo "Build ${env.BUILD_NUMBER} passed" }
    failure { echo "Build ${env.BUILD_NUMBER} failed" }
  }
}
