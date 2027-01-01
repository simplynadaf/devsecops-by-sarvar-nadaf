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
