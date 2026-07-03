package com.revq.platform.controller;

import com.revq.platform.dto.AnalysisRequest;
import com.revq.platform.dto.AnalysisSummary;
import com.revq.platform.model.ProjectAnalysis;
import com.revq.platform.repository.ProjectAnalysisRepository;
import com.revq.platform.service.AnalysisOrchestrationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;

/**
 * REST API surface for the platform.
 *
 * POST /api/analyses            - kick off a new reverse-engineering + quality-analysis run
 * GET  /api/analyses            - list recent runs (dashboard history)
 * GET  /api/analyses/{id}       - status + summary metrics for one run
 * GET  /api/analyses/{id}/architecture - full reverse-engineered architecture graph (raw JSON)
 */
@RestController
@RequestMapping("/api/analyses")
public class AnalysisController {

    private final AnalysisOrchestrationService orchestrationService;
    private final ProjectAnalysisRepository repository;

    public AnalysisController(AnalysisOrchestrationService orchestrationService,
                               ProjectAnalysisRepository repository) {
        this.orchestrationService = orchestrationService;
        this.repository = repository;
    }

    @PostMapping
    public ResponseEntity<AnalysisSummary> startAnalysis(@Valid @RequestBody AnalysisRequest request) {
        ProjectAnalysis analysis = orchestrationService.startAnalysis(request);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(AnalysisSummary.from(analysis));
    }

    @GetMapping
    public List<AnalysisSummary> listRecent() {
        return repository.findTop20ByOrderByStartedAtDesc().stream()
                .map(AnalysisSummary::from)
                .collect(Collectors.toList());
    }

    @GetMapping("/{id}")
    public AnalysisSummary getOne(@PathVariable String id) {
        ProjectAnalysis analysis = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("No analysis found with id " + id));
        return AnalysisSummary.from(analysis);
    }

    @GetMapping(value = "/{id}/architecture", produces = "application/json")
    public String getArchitecture(@PathVariable String id) {
        ProjectAnalysis analysis = repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("No analysis found with id " + id));
        String json = analysis.getArchitectureGraphJson();
        return json != null ? json : "{}";
    }
}
