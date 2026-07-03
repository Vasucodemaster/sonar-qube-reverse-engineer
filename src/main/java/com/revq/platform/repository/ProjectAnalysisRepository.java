package com.revq.platform.repository;

import com.revq.platform.model.ProjectAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProjectAnalysisRepository extends JpaRepository<ProjectAnalysis, String> {

    List<ProjectAnalysis> findTop20ByOrderByStartedAtDesc();

    List<ProjectAnalysis> findByProjectKeyOrderByStartedAtDesc(@Param("projectKey") String projectKey);
}
