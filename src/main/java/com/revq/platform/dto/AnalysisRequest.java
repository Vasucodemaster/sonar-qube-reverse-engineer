package com.revq.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class AnalysisRequest {

    @NotBlank(message = "repoUrl is required")
    @Pattern(
            regexp = "^(https?://|git@).+\\.git$|^(https?://).+$",
            message = "repoUrl must be a valid http(s) or git URL"
    )
    private String repoUrl;

    private String branch = "master";

    /** Optional override; defaults to a sanitized form of repoUrl if omitted */
    private String projectKey;

    public String getRepoUrl() {
        return repoUrl;
    }

    public void setRepoUrl(String repoUrl) {
        this.repoUrl = repoUrl;
    }

    public String getBranch() {
        return branch;
    }

    public void setBranch(String branch) {
        this.branch = branch;
    }

    public String getProjectKey() {
        return projectKey;
    }

    public void setProjectKey(String projectKey) {
        this.projectKey = projectKey;
    }
}
