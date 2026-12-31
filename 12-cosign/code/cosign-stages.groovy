    stage('Cosign Image Signing') {
      // only main: sign the exact image we just pushed, by its digest (a tag can move, a digest cannot)
      when { branch 'main' }
      environment {
        COSIGN_VERSION = '3.1.7'
        COSIGN_SHA256  = '51c91de4d1a42872db0067b48518175e8cb08f6c1d53c21bdc8cb1c552f53afe'
        IMAGE_REPO     = 'sarvar04/devsecops-course-site'
      }
      steps {
        withCredentials([
          usernamePassword(credentialsId: 'dockerhub', usernameVariable: 'DOCKERHUB_USER', passwordVariable: 'DOCKERHUB_TOKEN'),
          string(credentialsId: 'cosign-private-key', variable: 'COSIGN_KEY_B64'),
          string(credentialsId: 'cosign-password', variable: 'COSIGN_PASSWORD')
        ]) {
          sh '''
            set -eu
            mkdir -p .tools
            curl -fsSL -o .tools/cosign "https://github.com/sigstore/cosign/releases/download/v${COSIGN_VERSION}/cosign-linux-amd64"
            echo "${COSIGN_SHA256}  .tools/cosign" | sha256sum -c -
            chmod +x .tools/cosign
            # the digest the registry gave our image when Docker Hub Push uploaded it
            IMAGE_DIGEST=$(docker inspect --format '{{index .RepoDigests 0}}' ${IMAGE_REPO}:${APP_VERSION})
            echo "$IMAGE_DIGEST" > image-digest.txt
            echo "$DOCKERHUB_TOKEN" | docker login -u "$DOCKERHUB_USER" --password-stdin
            # the private key only lives in memory, never in a file. set +x: Jenkins prints every command,
            # and it would print the decoded key (it only masks the stored, base64 form)
            set +x
            export COSIGN_KEY="$(echo "$COSIGN_KEY_B64" | base64 -d)"
            set -x
            .tools/cosign sign --yes --key env://COSIGN_KEY "$IMAGE_DIGEST"
          '''
        }
      }
      post {
        always { sh 'docker logout' }
      }
    }

    stage('Cosign Signature Verify') {
      // check it the way anyone who pulls our image can: public key from the repo, image by digest
      when { branch 'main' }
      steps {
        sh '.tools/cosign verify --key cosign.pub "$(cat image-digest.txt)"'
      }
      post {
        success { archiveArtifacts artifacts: 'image-digest.txt' }
      }
    }
