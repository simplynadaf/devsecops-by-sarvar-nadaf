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

