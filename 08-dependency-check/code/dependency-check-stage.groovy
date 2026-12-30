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
