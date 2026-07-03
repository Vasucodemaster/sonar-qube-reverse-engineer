package com.revq.platform.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.revq.platform.dto.AnalysisRequest;
import com.revq.platform.dto.ArchitectureGraph;
import com.revq.platform.exception.AnalysisException;
import com.revq.platform.model.AnalysisStatus;
import com.revq.platform.model.ProjectAnalysis;
import com.revq.platform.repository.ProjectAnalysisRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;

/**
 * The heart of the platform: coordinates the full pipeline for one analysis
 * run and persists progress at every stage so the dashboard can show live
 * status. Runs asynchronously off the request thread since a full clone +
 * parse + SonarQube scan of a large repository (e.g. SonarQube's own
 * multi-module source tree) can take several minutes.
 */
@Service
public class AnalysisOrchestrationService {

    private static final Logger log = LoggerFactory.getLogger(AnalysisOrchestrationService.class);

    private final GitCloneService gitCloneService;
    private final ReverseEngineeringService reverseEngineeringService;
    private final SonarScannerService sonarScannerService;
    private final SonarQubeApiClient sonarQubeApiClient;
    private final ProjectAnalysisRepository repository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AnalysisOrchestrationService(GitCloneService gitCloneService,
                                         ReverseEngineeringService reverseEngineeringService,
                                         SonarScannerService sonarScannerService,
                                         SonarQubeApiClient sonarQubeApiClient,
                                         ProjectAnalysisRepository repository) {
        this.gitCloneService = gitCloneService;
        this.reverseEngineeringService = reverseEngineeringService;
        this.sonarScannerService = sonarScannerService;
        this.sonarQubeApiClient = sonarQubeApiClient;
        this.repository = repository;
    }

    /** Creates and persists the QUEUED record synchronously, then kicks off the async pipeline. */
    public ProjectAnalysis startAnalysis(AnalysisRequest request) {
        ProjectAnalysis analysis = new ProjectAnalysis();
        analysis.setRepoUrl(request.getRepoUrl());
        analysis.setBranch(request.getBranch() == null || request.getBranch().isBlank()
                ? "master" : request.getBranch());
        analysis.setProjectKey(
                request.getProjectKey() != null && !request.getProjectKey().isBlank()
                        ? request.getProjectKey()
                        : deriveProjectKey(request.getRepoUrl())
        );
        analysis.setStatus(AnalysisStatus.QUEUED);
        analysis.setStartedAt(Instant.now());
        analysis = repository.save(analysis);

        runPipeline(analysis.getId());
        return analysis;
    }

    @Async("analysisExecutor")
    public void runPipeline(String analysisId) {
        ProjectAnalysis analysis = repository.findById(analysisId)
                .orElseThrow(() -> new AnalysisException("Unknown analysis id " + analysisId));

        Path checkoutDir = null;
        try {
            // 1. Clone
            update(analysis, AnalysisStatus.CLONING);
            checkoutDir = gitCloneService.cloneRepository(analysis.getId(), analysis.getRepoUrl(), analysis.getBranch());

            // 2. Reverse engineer
            update(analysis, AnalysisStatus.REVERSE_ENGINEERING);
            ArchitectureGraph graph = reverseEngineeringService.analyze(checkoutDir);
            applyArchitectureResults(analysis, graph);
            repository.save(analysis);

            // 3. SonarQube scan
            update(analysis, AnalysisStatus.SONAR_SCANNING);
            String ceTaskId = sonarScannerService.runScan(checkoutDir, analysis.getProjectKey(), analysis.getProjectKey());
            sonarQubeApiClient.waitForTaskCompletion(ceTaskId);

            // 4. Fetch quality metrics
            update(analysis, AnalysisStatus.FETCHING_METRICS);
            Map<String, String> measures = sonarQubeApiClient.fetchMeasures(analysis.getProjectKey());
            String gateStatus = sonarQubeApiClient.fetchQualityGateStatus(analysis.getProjectKey());
            applySonarResults(analysis, measures, gateStatus);

            analysis.setStatus(AnalysisStatus.COMPLETED);
            analysis.setCompletedAt(Instant.now());
            repository.save(analysis);
            log.info("Analysis {} completed for {}", analysis.getId(), analysis.getRepoUrl());

        } catch (Exception e) {
            log.error("Analysis {} failed: {}", analysisId, e.getMessage(), e);
            analysis.setStatus(AnalysisStatus.FAILED);
            analysis.setFailureReason(e.getMessage());
            analysis.setCompletedAt(Instant.now());
            repository.save(analysis);
        } finally {
            gitCloneService.cleanup(checkoutDir);
        }
    }

    // ---------------------------------------------------------------------

    private void update(ProjectAnalysis analysis, AnalysisStatus status) {
        analysis.setStatus(status);
        repository.save(analysis);
        log.info("Analysis {} -> {}", analysis.getId(), status);
    }

    private void applyArchitectureResults(ProjectAnalysis analysis, ArchitectureGraph graph) {
        analysis.setTotalFiles(graph.getClassesPerPackage().values().stream().mapToInt(Integer::intValue).sum());
        analysis.setTotalClasses((int) graph.getClasses().stream().filter(c -> "CLASS".equals(c.getKind())).count());
        analysis.setTotalInterfaces((int) graph.getClasses().stream().filter(c -> "INTERFACE".equals(c.getKind())).count());
        analysis.setTotalMethods(graph.getClasses().stream().mapToInt(c -> c.getMethodCount()).sum());
        analysis.setTotalLinesOfCode(graph.getLocPerPackage().values().stream().mapToLong(Long::longValue).sum());
        analysis.setAverageCyclomaticComplexity(
                graph.getClasses().stream().mapToInt(c -> c.getCyclomaticComplexity()).average().orElse(0.0)
        );
        try {
            analysis.setArchitectureGraphJson(objectMapper.writeValueAsString(graph));
        } catch (Exception e) {
            log.warn("Failed to serialize architecture graph: {}", e.getMessage());
        }
    }

    private void applySonarResults(ProjectAnalysis analysis, Map<String, String> measures, String gateStatus) {
        analysis.setBugs(parseInt(measures.get("bugs")));
        analysis.setVulnerabilities(parseInt(measures.get("vulnerabilities")));
        analysis.setCodeSmells(parseInt(measures.get("code_smells")));
        analysis.setSecurityHotspots(parseInt(measures.get("security_hotspots")));
        analysis.setDuplicatedLinesDensity(parseDouble(measures.get("duplicated_lines_density")));
        analysis.setCoveragePercent(parseDouble(measures.get("coverage")));
        analysis.setTechnicalDebtMinutes(parseLong(measures.get("sqale_index")));
        analysis.setQualityGateStatus(gateStatus);

        try {
            analysis.setRawSonarMeasuresJson(objectMapper.writeValueAsString(measures));
        } catch (Exception e) {
            log.warn("Failed to serialize raw sonar measures: {}", e.getMessage());
        }
    }

    private String deriveProjectKey(String repoUrl) {
        String cleaned = repoUrl.replaceAll("\\.git$", "");
        String[] parts = cleaned.split("/");
        String last = parts[parts.length - 1];
        String owner = parts.length > 1 ? parts[parts.length - 2] : "revq";
        return (owner + "-" + last).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9-_]", "-");
    }

    private Integer parseInt(String v) {
        try {
            return v == null ? null : (int) Double.parseDouble(v);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Long parseLong(String v) {
        try {
            return v == null ? null : (long) Double.parseDouble(v);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Double parseDouble(String v) {
        try {
            return v == null ? null : Double.parseDouble(v);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
