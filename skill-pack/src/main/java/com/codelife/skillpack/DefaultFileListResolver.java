package com.codelife.skillpack;

import com.codelife.skillpack.exception.SkillPackException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Default implementation of {@link FileListResolver} that uses {@code git ls-files}
 * to determine which files should be packaged.
 *
 * <p>Rules applied (in order):
 * <ol>
 *   <li>Run {@code git ls-files} in {@code skillDir}; throw {@link SkillPackException} on failure.</li>
 *   <li>If {@code .gitignore} exists in {@code skillDir} but is not in the list, append it.</li>
 *   <li>Hard-code exclusion of paths starting with {@code .github/} and exactly {@code .gitlab-ci.yml}.</li>
 * </ol>
 */
public class DefaultFileListResolver implements FileListResolver {

    private static final String GITIGNORE = ".gitignore";
    private static final String GITHUB_PREFIX = ".github/";
    private static final String GITLAB_CI = ".gitlab-ci.yml";

    @Override
    public List<Path> resolve(Path skillDir) throws SkillPackException {
        List<String> rawLines = runGitLsFiles(skillDir);

        List<Path> result = new ArrayList<>();
        boolean gitignoreSeen = false;

        for (String line : rawLines) {
            if (line.isEmpty()) {
                continue;
            }
            // Hard-code exclusions (requirement 2.3)
            if (line.startsWith(GITHUB_PREFIX) || line.equals(GITLAB_CI)) {
                continue;
            }
            if (line.equals(GITIGNORE)) {
                gitignoreSeen = true;
            }
            result.add(Path.of(line));
        }

        // Append .gitignore if it exists on disk but was not tracked by git (requirement 2.2)
        if (!gitignoreSeen && Files.exists(skillDir.resolve(GITIGNORE))) {
            result.add(Path.of(GITIGNORE));
        }

        return result;
    }

    private List<String> runGitLsFiles(Path skillDir) throws SkillPackException {
        ProcessBuilder pb = new ProcessBuilder("git", "ls-files");
        pb.directory(skillDir.toFile());
        pb.redirectErrorStream(false);

        Process process;
        try {
            process = pb.start();
        } catch (IOException e) {
            throw new SkillPackException("Failed to start git ls-files: " + e.getMessage(), e);
        }

        List<String> lines = new ArrayList<>();
        StringBuilder stderr = new StringBuilder();

        try (BufferedReader stdoutReader = new BufferedReader(
                new InputStreamReader(process.getInputStream()));
             BufferedReader stderrReader = new BufferedReader(
                new InputStreamReader(process.getErrorStream()))) {

            String line;
            while ((line = stdoutReader.readLine()) != null) {
                lines.add(line);
            }
            while ((line = stderrReader.readLine()) != null) {
                if (!stderr.isEmpty()) {
                    stderr.append(System.lineSeparator());
                }
                stderr.append(line);
            }
        } catch (IOException e) {
            throw new SkillPackException("Error reading git ls-files output: " + e.getMessage(), e);
        }

        int exitCode;
        try {
            exitCode = process.waitFor();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SkillPackException("Interrupted while waiting for git ls-files", e);
        }

        if (exitCode != 0) {
            String errorMsg = !stderr.isEmpty()
                    ? stderr.toString()
                    : "git ls-files exited with code " + exitCode;
            throw new SkillPackException("git ls-files failed: " + errorMsg);
        }

        return lines;
    }
}
