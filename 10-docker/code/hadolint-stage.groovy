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
