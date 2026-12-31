    stage('Docker Image Build') {
      // the image is built from the jar that passed every stage above, tagged with the same version as in Nexus
      steps {
        dir('app') {
          sh '''
            set -eu
            docker build -t devsecops-course-site:${APP_VERSION} \
              --label org.opencontainers.image.version=${APP_VERSION} \
              --label org.opencontainers.image.revision=$(git rev-parse HEAD) .
            docker image ls devsecops-course-site
          '''
        }
      }
    }

    stage('Container Smoke Test') {
      // start the image the way production will: read-only filesystem, no Linux capabilities, no privilege escalation.
      // It must answer as ready within 60 seconds, serve the home page, and run as a user that is not root
      steps {
        sh '''
          set -eu
          set +x   # print only our own messages, not every command
          name="smoke-${BUILD_NUMBER}-$$"
          trap 'docker rm -f "$name" >/dev/null 2>&1 || true' EXIT
          docker run -d --name "$name" --read-only --tmpfs /tmp --cap-drop ALL \
            --security-opt no-new-privileges -e SITE_VERSION=${APP_VERSION} devsecops-course-site:${APP_VERSION}
          for i in $(seq 1 60); do
            if docker exec "$name" curl -fs http://localhost:8080/actuator/health/readiness; then echo; echo "Ready after ${i}s"; break; fi
            if [ "$i" = 60 ]; then echo "Not ready after 60s"; docker logs "$name" | tail -50; exit 1; fi
            sleep 1
          done
          docker exec "$name" curl -fsS -o /dev/null -w 'Home page: HTTP %{http_code}\\n' http://localhost:8080/
          uid=$(docker exec "$name" id -u)
          echo "Runs as user id: $uid"
          if [ "$uid" = 0 ]; then echo "The container runs as root. Fix the USER in the Dockerfile"; exit 1; fi
          docker stats --no-stream --format 'Memory: {{.MemUsage}}' "$name"
        '''
      }
    }
