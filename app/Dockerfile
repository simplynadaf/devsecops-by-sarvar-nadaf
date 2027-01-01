# The course site as a container image. Jenkins builds it from the jar that already passed every stage,
# so the image runs exactly the code we tested and published to Nexus.

# Stage 1: split the tested jar into layers. Libraries change rarely, our code often,
# so Docker can reuse the big library layers on every rebuild.
FROM eclipse-temurin:21.0.13.1_2-jre-noble@sha256:24993b031606539deb2743c4623a63285995177fcabbf8f99378a241dddab5f7 AS layers
WORKDIR /build
COPY target/devsecops-course-site.jar app.jar
RUN java -Djarmode=tools -jar app.jar extract --layers --destination extracted

# Stage 2: the image we run. Only a Java runtime and our layers: no JDK, no Maven, no source code.
FROM eclipse-temurin:21.0.13.1_2-jre-noble@sha256:24993b031606539deb2743c4623a63285995177fcabbf8f99378a241dddab5f7
LABEL org.opencontainers.image.title="devsecops-course-site" \
      org.opencontainers.image.source="https://github.com/simplynadaf/devsecops-by-sarvar-nadaf" \
      org.opencontainers.image.licenses="MIT"

# Security fixes Ubuntu has released but the base image does not have yet, found by Trivy.
# Pinned to the fixed versions. Remove this block when a newer base image digest includes them
RUN apt-get update \
 && apt-get install -y --no-install-recommends --only-upgrade \
      login=1:4.13+dfsg1-4ubuntu3.4 passwd=1:4.13+dfsg1-4ubuntu3.4 \
 && rm -rf /var/lib/apt/lists/*

# A normal user with no shell and no home. The app never runs as root.
RUN groupadd --system --gid 10001 app \
 && useradd --system --uid 10001 --gid app --no-create-home --shell /usr/sbin/nologin app

WORKDIR /app
COPY --from=layers /build/extracted/dependencies/ ./
COPY --from=layers /build/extracted/spring-boot-loader/ ./
COPY --from=layers /build/extracted/snapshot-dependencies/ ./
COPY --from=layers /build/extracted/application/ ./

USER 10001:10001
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=3s --start-period=30s --retries=3 \
  CMD ["sh", "-c", "curl -fsS http://localhost:8080/actuator/health/readiness || exit 1"]
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
