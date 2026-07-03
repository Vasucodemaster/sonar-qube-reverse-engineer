package com.revq.platform.service;

import com.revq.platform.config.SonarQubeProperties;
import com.revq.platform.exception.AnalysisException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Orchestrates a real SonarQube analysis by shelling out to the sonar-scanner
 * CLI against the checked-out source tree, pointed at the SonarQube server
 * configured in application.yml (see docker-compose.yml for a local server).
 *
 * The scanner uploads a "report" to the server and the server processes it
 * asynchronously as a background "Compute Engine" task; this service returns
 * the CE task id, which SonarQubeApiClient then polls for completion before
 * the quality metrics can be read back.
 */
@Service
public class SonarScannerService {

    private static final Logger log = LoggerFactory.getLogger(SonarScannerService.class);

    private static final Pattern CE_TASK_URL_PATTERN =
            Pattern.compile("more details at\\s*:\\s*(\\S*ce/task\\?id=(\\S+))", Pattern.CASE_INSENSITIVE);

    private final SonarQubeProperties properties;

    public SonarScannerService(SonarQubeProperties properties) {
        this.properties = properties;
    }

    /**
     * Runs sonar-scanner against {@code sourceDir}, tagging the project with
     * {@code projectKey}. Returns the Compute Engine task id reported by the
     * scanner so the caller can poll for analysis completion.
     */
    public String runScan(Path sourceDir, String projectKey, String projectName) {
        List<String> command = new ArrayList<>();
        command.add(properties.getScannerCommand());
        command.add("-Dsonar.host.url=" + properties.getServerUrl());
        command.add("-Dsonar.token=" + properties.getToken());
        command.add("-Dsonar.projectKey=" + projectKey);
        command.add("-Dsonar.projectName=" + projectName);
        command.add("-Dsonar.sources=.");
        command.add("-Dsonar.java.binaries=.");
        command.add("-Dsonar.sourceEncoding=UTF-8");

        log.info("Launching sonar-scanner in {} for projectKey={}", sourceDir, projectKey);

        try {
            ProcessBuilder pb = new ProcessBuilder(command)
                    .directory(sourceDir.toFile())
                    .redirectErrorStream(true);

            Process process = pb.start();
            String ceTaskId = null;

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    log.debug("[sonar-scanner] {}", line);
                    Matcher m = CE_TASK_URL_PATTERN.matcher(line);
                    if (m.find()) {
                        ceTaskId = m.group(2);
                    }
                }
            }

            boolean finished = process.waitFor(5, java.util.concurrent.TimeUnit.MINUTES);
            if (!finished) {
                process.destroyForcibly();
                throw new AnalysisException("sonar-scanner did not finish within timeout for " + projectKey);
            }
            if (process.exitValue() != 0) {
                throw new AnalysisException("sonar-scanner exited with code " + process.exitValue()
                        + " for " + projectKey + ". Check that sonar-scanner is installed and the "
                        + "SonarQube server is reachable at " + properties.getServerUrl());
            }
            if (ceTaskId == null) {
                throw new AnalysisException("sonar-scanner completed but no Compute Engine task id was captured");
            }

            log.info("sonar-scanner finished for {}, ceTaskId={}", projectKey, ceTaskId);
            return ceTaskId;

        } catch (IOException e) {
            throw new AnalysisException("Could not launch sonar-scanner (is it installed and on PATH?): "
                    + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AnalysisException("sonar-scanner run was interrupted", e);
        }
    }
}
