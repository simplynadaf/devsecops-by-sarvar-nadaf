package com.sarvarnadaf.devsecops.pipeline;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where the live pipeline view reads from. Set through environment variables
 * (JENKINS_URL, JENKINS_USER, JENKINS_TOKEN, JENKINS_JOB). Use a read-only Jenkins user:
 * the token stays on the server and never reaches the browser.
 */
@ConfigurationProperties(prefix = "jenkins")
public record JenkinsProperties(String url, String user, String token, String job) {

    public JenkinsProperties {
        url = url == null ? "" : url.trim().replaceAll("/+$", "");
        user = user == null ? "" : user.trim();
        token = token == null ? "" : token.trim();
        job = job == null || job.isBlank() ? "job/devsecops/job/main" : job.trim().replaceAll("^/+|/+$", "");
    }

    /** True when a Jenkins URL is set; without it the page falls back to the last build receipt. */
    public boolean configured() {
        return !url.isEmpty();
    }

    @Override
    public String toString() {
        return "JenkinsProperties[url=" + url + ", user=" + user + ", token=" + (token.isEmpty() ? "" : "***") + ", job=" + job + "]";
    }
}
