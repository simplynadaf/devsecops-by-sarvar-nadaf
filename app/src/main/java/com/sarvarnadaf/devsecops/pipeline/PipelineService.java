package com.sarvarnadaf.devsecops.pipeline;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads the latest Jenkins runs (Pipeline Stage View REST API, /wfapi/runs) and returns a small,
 * safe summary for the live pipeline view. Results are cached for a couple of seconds so many
 * open browsers never hammer Jenkins.
 */
@Service
public class PipelineService {

    /** One stage of one run, as Jenkins reports it (SUCCESS, FAILED, IN_PROGRESS, NOT_EXECUTED, ABORTED...). */
    public record StageRun(String name, String status, long startTimeMillis, long durationMillis) {
    }

    /** One pipeline run. */
    public record Run(String id, String name, String status, long startTimeMillis, long durationMillis, List<StageRun> stages) {
    }

    /** What the browser gets. {@code configured=false} means: no Jenkins set, show the receipt instead. */
    public record Status(boolean configured, boolean reachable, String job, long fetchedAt, List<Run> runs) {
    }

    static final Duration CACHE = Duration.ofSeconds(2);
    static final int MAX_RUNS = 10;

    private final JenkinsProperties props;
    private final HttpClient http;
    private final JsonMapper json = JsonMapper.builder().build();
    private final Clock clock;
    private Status cached;

    @Autowired
    public PipelineService(JenkinsProperties props) {
        this(props, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build(), Clock.systemUTC());
    }

    PipelineService(JenkinsProperties props, HttpClient http, Clock clock) {
        this.props = props;
        this.http = http;
        this.clock = clock;
    }

    public synchronized Status status() {
        long now = clock.millis();
        if (cached != null && now - cached.fetchedAt() < CACHE.toMillis()) {
            return cached;
        }
        cached = fetch(now);
        return cached;
    }

    private Status fetch(long now) {
        if (!props.configured()) {
            return new Status(false, false, props.job(), now, List.of());
        }
        try {
            HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(props.url() + "/" + props.job() + "/wfapi/runs"))
                    .timeout(Duration.ofSeconds(4))
                    .header("Accept", "application/json");
            if (!props.user().isEmpty()) {
                String basic = Base64.getEncoder().encodeToString((props.user() + ":" + props.token()).getBytes(StandardCharsets.UTF_8));
                req.header("Authorization", "Basic " + basic);
            }
            HttpResponse<String> res = http.send(req.GET().build(), HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() != 200) {
                return new Status(true, false, props.job(), now, List.of());
            }
            return new Status(true, true, props.job(), now, parse(res.body()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Status(true, false, props.job(), now, List.of());
        } catch (Exception e) {
            return new Status(true, false, props.job(), now, List.of());
        }
    }

    List<Run> parse(String body) {
        List<Run> runs = new ArrayList<>();
        for (JsonNode r : json.readTree(body)) {
            if (runs.size() == MAX_RUNS) {
                break;
            }
            List<StageRun> stages = new ArrayList<>();
            boolean failedBefore = false;
            for (JsonNode s : r.path("stages")) {
                String name = s.path("name").asString("");
                if (name.startsWith("Declarative:")) {
                    continue;
                }
                String status = s.path("status").asString("");
                // Jenkins marks every stage after a failure as FAILED too; only the first one really failed
                if (failedBefore && "FAILED".equals(status)) {
                    status = "NOT_EXECUTED";
                }
                failedBefore |= "FAILED".equals(status);
                stages.add(new StageRun(name, status, s.path("startTimeMillis").asLong(0), s.path("durationMillis").asLong(0)));
            }
            runs.add(new Run(r.path("id").asString(""), r.path("name").asString(""), r.path("status").asString(""),
                    r.path("startTimeMillis").asLong(0), r.path("durationMillis").asLong(0), List.copyOf(stages)));
        }
        return List.copyOf(runs);
    }
}
