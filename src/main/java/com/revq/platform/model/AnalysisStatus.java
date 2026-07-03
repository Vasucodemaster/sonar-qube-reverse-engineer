package com.revq.platform.model;

public enum AnalysisStatus {
    QUEUED,
    CLONING,
    REVERSE_ENGINEERING,
    SONAR_SCANNING,
    FETCHING_METRICS,
    COMPLETED,
    FAILED
}
