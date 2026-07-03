package com.revq.platform;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Entry point for the RevQ Platform.
 *
 * RevQ is an industrial reverse-engineering and quality-analysis platform.
 * Given a Git repository URL it will:
 *   1. Clone the repository (GitCloneService, via JGit)
 *   2. Statically reverse engineer its architecture - classes, packages,
 *      inheritance, dependency graph, and complexity metrics
 *      (ReverseEngineeringService, via JavaParser)
 *   3. Orchestrate a real SonarQube static analysis scan against the
 *      checked-out source (SonarScannerService) and pull back the computed
 *      quality gate metrics through the SonarQube Web API (SonarQubeApiClient)
 *   4. Persist and expose both result sets through a REST API and a
 *      live dashboard (AnalysisController / DashboardController)
 *
 * The default demo target is SonarQube's own open-source repository:
 * https://github.com/SonarSource/sonarqube
 */
@SpringBootApplication
@EnableAsync
@ConfigurationPropertiesScan
public class RevqPlatformApplication {

    public static void main(String[] args) {
        SpringApplication.run(RevqPlatformApplication.class, args);
    }
}
