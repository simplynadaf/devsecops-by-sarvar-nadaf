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
