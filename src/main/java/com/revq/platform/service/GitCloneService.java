package com.revq.platform.service;

import com.revq.platform.config.RevqProperties;
import com.revq.platform.exception.AnalysisException;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Clones the target repository into an isolated workspace directory so it
 * can be statically parsed and, separately, handed to the SonarScanner CLI.
 * Every analysis run gets its own subdirectory keyed by analysis id so
 * concurrent runs never collide.
 */
@Service
public class GitCloneService {

    private static final Logger log = LoggerFactory.getLogger(GitCloneService.class);

    private final RevqProperties properties;

    public GitCloneService(RevqProperties properties) {
        this.properties = properties;
    }

    /**
     * Shallow-clones {@code repoUrl} at {@code branch} into a fresh directory
     * under the configured workspace, named after {@code analysisId}.
     *
     * @return the local checkout directory
     */
    public Path cloneRepository(String analysisId, String repoUrl, String branch) {
        Path target = Path.of(properties.getWorkspaceDir(), sanitize(analysisId));

        try {
            Files.createDirectories(Path.of(properties.getWorkspaceDir()));
            if (Files.exists(target)) {
                deleteRecursively(target.toFile());
            }

            log.info("Cloning {} (branch={}) into {}", repoUrl, branch, target);

            try (Git git = Git.cloneRepository()
                    .setURI(repoUrl)
                    .setDirectory(target.toFile())
                    .setBranch(branch)
                    .setCloneAllBranches(false)
                    .setDepth(1) // shallow clone - we only need the current snapshot for static analysis
                    .call()) {
                log.info("Clone complete: {}", git.getRepository().getDirectory());
            }

            return target;

        } catch (GitAPIException | IOException e) {
            throw new AnalysisException("Failed to clone repository " + repoUrl + ": " + e.getMessage(), e);
        }
    }

    /** Best-effort cleanup of a completed analysis's checkout to reclaim disk space. */
    public void cleanup(Path checkoutDir) {
        try {
            if (checkoutDir != null && Files.exists(checkoutDir)) {
                deleteRecursively(checkoutDir.toFile());
            }
        } catch (Exception e) {
            log.warn("Cleanup failed for {}: {}", checkoutDir, e.getMessage());
        }
    }

    private void deleteRecursively(File file) {
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                deleteRecursively(child);
            }
        }
        file.delete();
    }

    private String sanitize(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9-]", "-");
    }
}
