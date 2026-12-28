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
    stage('Checkout') {
      steps { checkout scm }
    }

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
  }

  post {
    success { echo "Build ${env.BUILD_NUMBER} passed" }
    failure { echo "Build ${env.BUILD_NUMBER} failed" }
  }
}
