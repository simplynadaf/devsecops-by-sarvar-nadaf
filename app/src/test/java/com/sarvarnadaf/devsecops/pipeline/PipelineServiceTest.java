package com.sarvarnadaf.devsecops.pipeline;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PipelineServiceTest {

    static final String RUNS = """
            [{"id":"7","name":"#7 v1.0.7","status":"IN_PROGRESS","startTimeMillis":1000,"durationMillis":5000,
              "stages":[{"name":"Declarative: Checkout SCM","status":"SUCCESS"},
                        {"name":"SCM Checkout","status":"SUCCESS","startTimeMillis":1000,"durationMillis":900},
                        {"name":"SonarQube Quality Gate","status":"IN_PROGRESS","startTimeMillis":2000,"durationMillis":300}]},
             {"id":"6","name":"#6 v1.0.6","status":"FAILED","stages":[]}]
            """;

    HttpServer server;
    final AtomicInteger hits = new AtomicInteger();
    final AtomicInteger code = new AtomicInteger(200);
    final AtomicReference<String> auth = new AtomicReference<>();

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/job/devsecops/job/main/wfapi/runs", ex -> {
            hits.incrementAndGet();
            auth.set(ex.getRequestHeaders().getFirst("Authorization"));
            byte[] body = RUNS.getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(code.get(), body.length);
            ex.getResponseBody().write(body);
            ex.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    PipelineService service(String user, Clock clock) {
        var props = new JenkinsProperties("http://127.0.0.1:" + server.getAddress().getPort() + "/", user, "secret-token", null);
        return new PipelineService(props, HttpClient.newHttpClient(), clock);
    }

    @Test
    void readsRunsAndDropsDeclarativeStages() {
        var status = service("reader", Clock.systemUTC()).status();
        assertThat(status.configured()).isTrue();
        assertThat(status.reachable()).isTrue();
        assertThat(status.runs()).hasSize(2);
        var run = status.runs().getFirst();
        assertThat(run.name()).isEqualTo("#7 v1.0.7");
        assertThat(run.status()).isEqualTo("IN_PROGRESS");
        assertThat(run.stages()).extracting(PipelineService.StageRun::name).containsExactly("SCM Checkout", "SonarQube Quality Gate");
        assertThat(auth.get()).startsWith("Basic ");
    }

    @Test
    void onlyTheFirstFailedStageCountsAsFailed() {
        var runs = service("", Clock.systemUTC()).parse("""
                [{"id":"3","name":"#3","status":"FAILED","stages":[
                  {"name":"SCM Checkout","status":"SUCCESS"},{"name":"SonarQube Quality Gate","status":"FAILED"},
                  {"name":"Maven Build","status":"FAILED"},{"name":"Deploy Dev","status":"FAILED"}]}]
                """);
        assertThat(runs.getFirst().stages()).extracting(PipelineService.StageRun::status)
                .containsExactly("SUCCESS", "FAILED", "NOT_EXECUTED", "NOT_EXECUTED");
    }

    @Test
    void noUserMeansNoAuthHeader() {
        service("", Clock.systemUTC()).status();
        assertThat(auth.get()).isNull();
    }

    @Test
    void cachesForTwoSeconds() {
        var clock = new MutableClock();
        var svc = service("reader", clock);
        svc.status();
        svc.status();
        assertThat(hits.get()).isEqualTo(1);
        clock.now += 2500;
        svc.status();
        assertThat(hits.get()).isEqualTo(2);
    }

    @Test
    void jenkinsErrorIsReportedAsUnreachable() {
        code.set(403);
        var status = service("reader", Clock.systemUTC()).status();
        assertThat(status.configured()).isTrue();
        assertThat(status.reachable()).isFalse();
        assertThat(status.runs()).isEmpty();
    }

    @Test
    void downJenkinsIsReportedAsUnreachable() {
        var props = new JenkinsProperties("http://127.0.0.1:1", "", "", "job/x");
        var status = new PipelineService(props).status();
        assertThat(status.reachable()).isFalse();
    }

    @Test
    void withoutUrlNothingIsCalled() {
        var status = new PipelineService(new JenkinsProperties(null, null, null, null)).status();
        assertThat(status.configured()).isFalse();
        assertThat(status.job()).isEqualTo("job/devsecops/job/main");
    }

    @Test
    void tokenNeverPrinted() {
        assertThat(new JenkinsProperties("http://j", "u", "abc", "job/x").toString()).doesNotContain("abc").contains("***");
    }

    static final class MutableClock extends Clock {
        long now = 1_000_000;

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public long millis() {
            return now;
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochMilli(now);
        }
    }
}
