package com.revq.platform.model;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * One end-to-end analysis run against a target repository: reverse-engineered
 * architecture summary + SonarQube quality metrics, persisted so the
 * dashboard can show historical trend data across runs.
 *
 * The two heavy payloads (architecture graph, raw sonar measures) are stored
 * as JSON text columns rather than normalized tables - this keeps the write
 * path simple for a single orchestration service and is a common, deliberate
 * trade-off for "analysis result" style data that is always read as a whole.
 */
@Entity
@Table(name = "project_analysis")
public class ProjectAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false)
    private String repoUrl;

    private String projectKey;

    private String branch;

    @Enumerated(EnumType.STRING)
    private AnalysisStatus status = AnalysisStatus.QUEUED;

    private String failureReason;

    private Instant startedAt;

    private Instant completedAt;

    // ---- Reverse engineering summary ----
    private int totalFiles;
    private int totalClasses;
    private int totalInterfaces;
    private int totalMethods;
    private long totalLinesOfCode;
    private double averageCyclomaticComplexity;

    @Lob
    @Column(name = "architecture_graph_json")
    private String architectureGraphJson;

    // ---- SonarQube quality metrics ----
    private Integer bugs;
    private Integer vulnerabilities;
    private Integer codeSmells;
    private Integer securityHotspots;
    private Double duplicatedLinesDensity;
    private Double coveragePercent;
    private Long technicalDebtMinutes;
    private String qualityGateStatus;

    @Lob
    @Column(name = "raw_sonar_measures_json")
    private String rawSonarMeasuresJson;

    public ProjectAnalysis() {
    }

    // ---- getters / setters ----

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getRepoUrl() {
        return repoUrl;
    }

    public void setRepoUrl(String repoUrl) {
        this.repoUrl = repoUrl;
    }

    public String getProjectKey() {
        return projectKey;
    }

    public void setProjectKey(String projectKey) {
        this.projectKey = projectKey;
    }

    public String getBranch() {
        return branch;
    }

    public void setBranch(String branch) {
        this.branch = branch;
    }

    public AnalysisStatus getStatus() {
        return status;
    }

    public void setStatus(AnalysisStatus status) {
        this.status = status;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public int getTotalFiles() {
        return totalFiles;
    }

    public void setTotalFiles(int totalFiles) {
        this.totalFiles = totalFiles;
    }

    public int getTotalClasses() {
        return totalClasses;
    }

    public void setTotalClasses(int totalClasses) {
        this.totalClasses = totalClasses;
    }

    public int getTotalInterfaces() {
        return totalInterfaces;
    }

    public void setTotalInterfaces(int totalInterfaces) {
        this.totalInterfaces = totalInterfaces;
    }

    public int getTotalMethods() {
        return totalMethods;
    }

    public void setTotalMethods(int totalMethods) {
        this.totalMethods = totalMethods;
    }

    public long getTotalLinesOfCode() {
        return totalLinesOfCode;
    }

    public void setTotalLinesOfCode(long totalLinesOfCode) {
        this.totalLinesOfCode = totalLinesOfCode;
    }

    public double getAverageCyclomaticComplexity() {
        return averageCyclomaticComplexity;
    }

    public void setAverageCyclomaticComplexity(double averageCyclomaticComplexity) {
        this.averageCyclomaticComplexity = averageCyclomaticComplexity;
    }

    public String getArchitectureGraphJson() {
        return architectureGraphJson;
    }

    public void setArchitectureGraphJson(String architectureGraphJson) {
        this.architectureGraphJson = architectureGraphJson;
    }

    public Integer getBugs() {
        return bugs;
    }

    public void setBugs(Integer bugs) {
        this.bugs = bugs;
    }

    public Integer getVulnerabilities() {
        return vulnerabilities;
    }

    public void setVulnerabilities(Integer vulnerabilities) {
        this.vulnerabilities = vulnerabilities;
    }

    public Integer getCodeSmells() {
        return codeSmells;
    }

    public void setCodeSmells(Integer codeSmells) {
        this.codeSmells = codeSmells;
    }

    public Integer getSecurityHotspots() {
        return securityHotspots;
    }

    public void setSecurityHotspots(Integer securityHotspots) {
        this.securityHotspots = securityHotspots;
    }

    public Double getDuplicatedLinesDensity() {
        return duplicatedLinesDensity;
    }

    public void setDuplicatedLinesDensity(Double duplicatedLinesDensity) {
        this.duplicatedLinesDensity = duplicatedLinesDensity;
    }

    public Double getCoveragePercent() {
        return coveragePercent;
    }

    public void setCoveragePercent(Double coveragePercent) {
        this.coveragePercent = coveragePercent;
    }

    public Long getTechnicalDebtMinutes() {
        return technicalDebtMinutes;
    }

    public void setTechnicalDebtMinutes(Long technicalDebtMinutes) {
        this.technicalDebtMinutes = technicalDebtMinutes;
    }

    public String getQualityGateStatus() {
        return qualityGateStatus;
    }

    public void setQualityGateStatus(String qualityGateStatus) {
        this.qualityGateStatus = qualityGateStatus;
    }

    public String getRawSonarMeasuresJson() {
        return rawSonarMeasuresJson;
    }

    public void setRawSonarMeasuresJson(String rawSonarMeasuresJson) {
        this.rawSonarMeasuresJson = rawSonarMeasuresJson;
    }
}
