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
