    stage('Checkov IaC Scan') {
      // Checkov reads our Terraform, and the modules it uses, before anything exists in AWS.
      // Pinned by image digest. Our own rule lives in infra/checkov-policies. Any failed check fails this stage
      environment {
        CHECKOV_IMAGE = 'bridgecrew/checkov:3.4.20@sha256:1c5f618d66e66483f015ece1beded362239ab77ac9de6841a3c89c44b2dadfb3'
      }
      steps {
        sh '''
          set -eu
          docker run --rm --user "$(id -u):$(id -g)" -e HOME=/tmp -v "$PWD:/src" -w /src "$CHECKOV_IMAGE" \
            -d infra --framework terraform --download-external-modules true \
            --external-checks-dir infra/checkov-policies --compact --quiet \
            -o cli -o junitxml --output-file-path console,checkov-junit.xml
        '''
      }
      post {
        // every check as a test result in Jenkins: passed, failed, and skipped with its reason
        always { junit allowEmptyResults: true, testResults: 'checkov-junit.xml' }
      }
    }
