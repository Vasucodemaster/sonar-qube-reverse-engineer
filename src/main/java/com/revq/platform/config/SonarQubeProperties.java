package com.revq.platform.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Binds the `revq.sonarqube.*` properties from application.yml.
 * Configure these against your own SonarQube server instance
 * (see docker-compose.yml for a ready-to-run local server).
 */
@ConfigurationProperties(prefix = "revq.sonarqube")
public class SonarQubeProperties {

    /** Base URL of the SonarQube server, e.g. http://localhost:9000 */
    private String serverUrl = "http://localhost:9000";

    /** User token generated in SonarQube: My Account > Security > Generate Token */
    private String token = "";

    /** Path to the sonar-scanner CLI executable (or just "sonar-scanner" if on PATH) */
    private String scannerCommand = "sonar-scanner";

    /** How long to wait (seconds) for a scan's background task to finish before giving up */
    private int analysisTimeoutSeconds = 900;

    /** Polling interval (seconds) while waiting for a scan's background task */
    private int pollIntervalSeconds = 5;

    public String getServerUrl() {
        return serverUrl;
    }

    public void setServerUrl(String serverUrl) {
        this.serverUrl = serverUrl;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getScannerCommand() {
        return scannerCommand;
    }

    public void setScannerCommand(String scannerCommand) {
        this.scannerCommand = scannerCommand;
    }

    public int getAnalysisTimeoutSeconds() {
        return analysisTimeoutSeconds;
    }

    public void setAnalysisTimeoutSeconds(int analysisTimeoutSeconds) {
        this.analysisTimeoutSeconds = analysisTimeoutSeconds;
    }

    public int getPollIntervalSeconds() {
        return pollIntervalSeconds;
    }

    public void setPollIntervalSeconds(int pollIntervalSeconds) {
        this.pollIntervalSeconds = pollIntervalSeconds;
    }
}
