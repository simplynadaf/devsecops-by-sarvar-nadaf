package com.sarvarnadaf.devsecops.web;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Per-environment settings. The same image runs everywhere; only these values change
 * (set through environment variables such as {@code SITE_ENVIRONMENT=prod}).
 */
@ConfigurationProperties(prefix = "site")
public record SiteProperties(String environment, String version, String commit, String baseUrl) {

    public SiteProperties {
        environment = blankTo(environment, "local");
        version = blankTo(version, "dev");
        commit = blankTo(commit, "unknown");
        baseUrl = blankTo(baseUrl, "https://devsecops.sarvarnadaf.com").replaceAll("/+$", "");
    }

    private static String blankTo(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
