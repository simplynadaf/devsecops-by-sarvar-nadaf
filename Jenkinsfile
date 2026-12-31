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
  }

  post {
    success { echo "Build ${env.BUILD_NUMBER} passed" }
    failure { echo "Build ${env.BUILD_NUMBER} failed" }
  }
}
