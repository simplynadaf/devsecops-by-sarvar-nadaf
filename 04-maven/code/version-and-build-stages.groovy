// Paste inside stages { ... }, right after the Secret scan stage (part 4)
    stage('Version') {
      // main = a release candidate, 1.0.<build>. Branches and pull requests = snapshots nobody ships.
      steps {
        script {
          env.APP_VERSION = env.BRANCH_NAME == 'main' ? "1.0.${env.BUILD_NUMBER}" : "1.0.${env.BUILD_NUMBER}-SNAPSHOT"
          currentBuild.displayName = "#${env.BUILD_NUMBER} v${env.APP_VERSION}"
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
