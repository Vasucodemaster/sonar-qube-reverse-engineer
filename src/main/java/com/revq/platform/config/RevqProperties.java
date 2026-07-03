package com.revq.platform.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Binds the `revq.workspace.*` and `revq.demo.*` properties from application.yml.
 */
@ConfigurationProperties(prefix = "revq")
public class RevqProperties {

    /** Local filesystem directory where target repos are cloned for analysis */
    private String workspaceDir = System.getProperty("java.io.tmpdir") + "/revq-workspace";

    /** Default demo target - SonarQube's own open-source codebase */
    private String demoRepoUrl = "https://github.com/SonarSource/sonarqube.git";

    /** Max number of source files parsed per reverse-engineering pass (safety cap) */
    private int maxFilesToParse = 5000;

    public String getWorkspaceDir() {
        return workspaceDir;
    }

    public void setWorkspaceDir(String workspaceDir) {
        this.workspaceDir = workspaceDir;
    }

    public String getDemoRepoUrl() {
        return demoRepoUrl;
    }

    public void setDemoRepoUrl(String demoRepoUrl) {
        this.demoRepoUrl = demoRepoUrl;
    }

    public int getMaxFilesToParse() {
        return maxFilesToParse;
    }

    public void setMaxFilesToParse(int maxFilesToParse) {
        this.maxFilesToParse = maxFilesToParse;
    }
}
