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

    stage('Version') {
      // main = a release candidate, 1.0.<build>. Branches and pull requests = snapshots nobody ships.
      steps {
        script {
          env.APP_VERSION = env.BRANCH_NAME == 'main' ? "1.0.${env.BUILD_NUMBER}" : "1.0.${env.BUILD_NUMBER}-SNAPSHOT"
          currentBuild.displayName = "#${env.BUILD_NUMBER} v${env.APP_VERSION}"
        }
      }
    }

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
  }

  post {
    success { echo "Build ${env.BUILD_NUMBER} passed" }
    failure { echo "Build ${env.BUILD_NUMBER} failed" }
  }
}
