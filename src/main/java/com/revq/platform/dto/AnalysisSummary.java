package com.revq.platform.dto;

import com.revq.platform.model.AnalysisStatus;
import com.revq.platform.model.ProjectAnalysis;

import java.time.Instant;

/** Lightweight, API-friendly projection of {@link ProjectAnalysis}. */
public class AnalysisSummary {

    private String id;
    private String repoUrl;
    private String projectKey;
    private AnalysisStatus status;
    private String failureReason;
    private Instant startedAt;
    private Instant completedAt;

    private int totalFiles;
    private int totalClasses;
    private int totalInterfaces;
    private int totalMethods;
    private long totalLinesOfCode;
    private double averageCyclomaticComplexity;

    private Integer bugs;
    private Integer vulnerabilities;
    private Integer codeSmells;
    private Integer securityHotspots;
    private Double duplicatedLinesDensity;
    private Double coveragePercent;
    private Long technicalDebtMinutes;
    private String qualityGateStatus;

    public static AnalysisSummary from(ProjectAnalysis a) {
        AnalysisSummary s = new AnalysisSummary();
        s.id = a.getId();
        s.repoUrl = a.getRepoUrl();
        s.projectKey = a.getProjectKey();
        s.status = a.getStatus();
        s.failureReason = a.getFailureReason();
        s.startedAt = a.getStartedAt();
        s.completedAt = a.getCompletedAt();
        s.totalFiles = a.getTotalFiles();
        s.totalClasses = a.getTotalClasses();
        s.totalInterfaces = a.getTotalInterfaces();
        s.totalMethods = a.getTotalMethods();
        s.totalLinesOfCode = a.getTotalLinesOfCode();
        s.averageCyclomaticComplexity = a.getAverageCyclomaticComplexity();
        s.bugs = a.getBugs();
        s.vulnerabilities = a.getVulnerabilities();
        s.codeSmells = a.getCodeSmells();
        s.securityHotspots = a.getSecurityHotspots();
        s.duplicatedLinesDensity = a.getDuplicatedLinesDensity();
        s.coveragePercent = a.getCoveragePercent();
        s.technicalDebtMinutes = a.getTechnicalDebtMinutes();
        s.qualityGateStatus = a.getQualityGateStatus();
        return s;
    }

    // ---- getters (record-style, response-only DTO) ----

    public String getId() {
        return id;
    }

    public String getRepoUrl() {
        return repoUrl;
    }

    public String getProjectKey() {
        return projectKey;
    }

    public AnalysisStatus getStatus() {
        return status;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public int getTotalFiles() {
        return totalFiles;
    }

    public int getTotalClasses() {
        return totalClasses;
    }

    public int getTotalInterfaces() {
        return totalInterfaces;
    }

    public int getTotalMethods() {
        return totalMethods;
    }

    public long getTotalLinesOfCode() {
        return totalLinesOfCode;
    }

    public double getAverageCyclomaticComplexity() {
        return averageCyclomaticComplexity;
    }

    public Integer getBugs() {
        return bugs;
    }

    public Integer getVulnerabilities() {
        return vulnerabilities;
    }

    public Integer getCodeSmells() {
        return codeSmells;
    }

    public Integer getSecurityHotspots() {
        return securityHotspots;
    }

    public Double getDuplicatedLinesDensity() {
        return duplicatedLinesDensity;
    }

    public Double getCoveragePercent() {
        return coveragePercent;
    }

    public Long getTechnicalDebtMinutes() {
        return technicalDebtMinutes;
    }

    public String getQualityGateStatus() {
        return qualityGateStatus;
    }
}
