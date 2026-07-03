package com.revq.platform.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.revq.platform.config.SonarQubeProperties;
import com.revq.platform.exception.AnalysisException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/**
 * Thin wrapper over the SonarQube Web API:
 *  - GET /api/ce/task           -> poll background analysis task status
 *  - GET /api/measures/component -> read computed quality-gate measures
 *  - GET /api/qualitygates/project_status -> overall pass/fail gate status
 *
 * Authenticates using the same user token configured for the scanner
 * (SonarQube accepts the token as the HTTP Basic username with an empty
 * password).
 */
@Service
public class SonarQubeApiClient {

    private static final Logger log = LoggerFactory.getLogger(SonarQubeApiClient.class);

    private static final String[] MEASURE_KEYS = {
            "bugs", "vulnerabilities", "code_smells", "security_hotspots",
            "duplicated_lines_density", "coverage", "sqale_index", "ncloc", "complexity"
    };

    private final WebClient webClient;
    private final SonarQubeProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public SonarQubeApiClient(WebClient sonarWebClient, SonarQubeProperties properties) {
        this.webClient = sonarWebClient;
        this.properties = properties;
    }

    /** Blocks (with polling) until the given Compute Engine task reaches a terminal state. */
    public void waitForTaskCompletion(String ceTaskId) {
        long deadline = System.currentTimeMillis() + properties.getAnalysisTimeoutSeconds() * 1000L;

        while (System.currentTimeMillis() < deadline) {
            JsonNode task = get("/api/ce/task?id=" + ceTaskId).path("task");
            String status = task.path("status").asText("PENDING");

            log.debug("CE task {} status={}", ceTaskId, status);

            switch (status) {
                case "SUCCESS":
                    return;
                case "FAILED", "CANCELED":
                    throw new AnalysisException("SonarQube background task " + ceTaskId
                            + " ended with status " + status);
                default:
                    sleep(properties.getPollIntervalSeconds());
            }
        }
        throw new AnalysisException("Timed out waiting for SonarQube analysis task " + ceTaskId);
    }

    /** Fetches the standard quality-gate metric set for a project. */
    public Map<String, String> fetchMeasures(String projectKey) {
        String metricKeys = String.join(",", MEASURE_KEYS);
        JsonNode response = get("/api/measures/component?component=" + projectKey + "&metricKeys=" + metricKeys);

        Map<String, String> values = new HashMap<>();
        for (JsonNode measure : response.path("component").path("measures")) {
            values.put(measure.path("metric").asText(), measure.path("value").asText(null));
        }
        return values;
    }

    /** Fetches the overall PASSED/FAILED/WARN quality gate status. */
    public String fetchQualityGateStatus(String projectKey) {
        JsonNode response = get("/api/qualitygates/project_status?projectKey=" + projectKey);
        return response.path("projectStatus").path("status").asText("UNKNOWN");
    }

    public String rawMeasuresJson(String projectKey) {
        String metricKeys = String.join(",", MEASURE_KEYS);
        JsonNode response = get("/api/measures/component?component=" + projectKey + "&metricKeys=" + metricKeys);
        return response.toString();
    }

    // ---------------------------------------------------------------------

    private JsonNode get(String path) {
        String token = properties.getToken() == null ? "" : properties.getToken();
        String basicAuth = Base64.getEncoder().encodeToString((token + ":").getBytes(StandardCharsets.UTF_8));

        try {
            String body = webClient.get()
                    .uri(path)
                    .header(HttpHeaders.AUTHORIZATION, "Basic " + basicAuth)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block(Duration.ofSeconds(30));

            return objectMapper.readTree(body);
        } catch (Exception e) {
            throw new AnalysisException("SonarQube Web API call failed for " + path + ": " + e.getMessage(), e);
        }
    }

    private void sleep(int seconds) {
        try {
            Thread.sleep(seconds * 1000L);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AnalysisException("Interrupted while polling SonarQube", e);
        }
    }
}
