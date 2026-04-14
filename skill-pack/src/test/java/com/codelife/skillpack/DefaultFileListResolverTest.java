package com.codelife.skillpack;

import com.codelife.skillpack.exception.SkillPackException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration-style unit tests for {@link DefaultFileListResolver}.
 * Requires {@code git} to be available on PATH.
 *
 * Covers requirements 2.2, 2.3, 2.5.
 */
class DefaultFileListResolverTest {

    private final FileListResolver resolver = new DefaultFileListResolver();

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    /** Run a git command in the given directory; throws if it fails. */
    private void git(Path dir, String... args) throws IOException, InterruptedException {
        String[] cmd = new String[args.length + 1];
        cmd[0] = "git";
        System.arraycopy(args, 0, cmd, 1, args.length);

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.directory(dir.toFile());
        pb.redirectErrorStream(true);
        Process p = pb.start();
        int exit = p.waitFor();
        if (exit != 0) {
            String out = new String(p.getInputStream().readAllBytes());
            throw new RuntimeException("git " + String.join(" ", args) + " failed (exit " + exit + "): " + out);
        }
    }

    /** Initialise a bare git repo with a dummy identity so commits work anywhere. */
    private void initRepo(Path dir) throws IOException, InterruptedException {
        git(dir, "init");
        git(dir, "config", "user.email", "test@example.com");
        git(dir, "config", "user.name", "Test");
    }

    private void createFile(Path dir, String relative, String content) throws IOException {
        Path target = dir.resolve(relative);
        Files.createDirectories(target.getParent());
        Files.writeString(target, content);
    }

    // -------------------------------------------------------------------------
    // Requirement 2.1 + 2.5: normal flow – tracked files appear in result
    // -------------------------------------------------------------------------

    @Test
    void trackedFilesAppearInResult(@TempDir Path dir) throws Exception {
        initRepo(dir);
        createFile(dir, "SKILL.md", "# skill");
        createFile(dir, "README.md", "readme");
        git(dir, "add", "SKILL.md", "README.md");

        List<Path> result = resolver.resolve(dir);

        assertTrue(result.contains(Path.of("SKILL.md")), "SKILL.md should be in result");
        assertTrue(result.contains(Path.of("README.md")), "README.md should be in result");
    }

    // -------------------------------------------------------------------------
    // Requirement 2.2: .gitignore appended when not tracked by git
    // -------------------------------------------------------------------------

    @Test
    void gitignoreAppendedWhenNotTracked(@TempDir Path dir) throws Exception {
        initRepo(dir);
        createFile(dir, "SKILL.md", "# skill");
        git(dir, "add", "SKILL.md");

        // .gitignore exists on disk but is NOT staged/tracked
        createFile(dir, ".gitignore", "*.log\n");

        List<Path> result = resolver.resolve(dir);

        assertTrue(result.contains(Path.of(".gitignore")),
                ".gitignore should be appended even when not tracked by git");
    }

    @Test
    void gitignoreNotDuplicatedWhenTracked(@TempDir Path dir) throws Exception {
        initRepo(dir);
        createFile(dir, "SKILL.md", "# skill");
        createFile(dir, ".gitignore", "*.log\n");
        git(dir, "add", "SKILL.md", ".gitignore");

        List<Path> result = resolver.resolve(dir);

        long count = result.stream().filter(p -> p.equals(Path.of(".gitignore"))).count();
        assertEquals(1, count, ".gitignore should appear exactly once when already tracked");
    }

    @Test
    void gitignoreNotAddedWhenAbsent(@TempDir Path dir) throws Exception {
        initRepo(dir);
        createFile(dir, "SKILL.md", "# skill");
        git(dir, "add", "SKILL.md");

        List<Path> result = resolver.resolve(dir);

        assertFalse(result.contains(Path.of(".gitignore")),
                ".gitignore should not appear when it does not exist on disk");
    }

    // -------------------------------------------------------------------------
    // Requirement 2.3: exclusion of .github/ and .gitlab-ci.yml
    // -------------------------------------------------------------------------

    @Test
    void githubDirectoryFilesAreExcluded(@TempDir Path dir) throws Exception {
        initRepo(dir);
        createFile(dir, "SKILL.md", "# skill");
        createFile(dir, ".github/workflows/ci.yml", "on: push");
        createFile(dir, ".github/CODEOWNERS", "* @team");
        git(dir, "add", ".");

        List<Path> result = resolver.resolve(dir);

        assertTrue(result.stream().noneMatch(p -> p.toString().startsWith(".github")),
                "No .github/ files should appear in result");
    }

    @Test
    void gitlabCiFileIsExcluded(@TempDir Path dir) throws Exception {
        initRepo(dir);
        createFile(dir, "SKILL.md", "# skill");
        createFile(dir, ".gitlab-ci.yml", "stages: [build]");
        git(dir, "add", ".");

        List<Path> result = resolver.resolve(dir);

        assertFalse(result.contains(Path.of(".gitlab-ci.yml")),
                ".gitlab-ci.yml should be excluded from result");
    }

    @Test
    void normalFilesNotAffectedByExclusionRules(@TempDir Path dir) throws Exception {
        initRepo(dir);
        createFile(dir, "SKILL.md", "# skill");
        createFile(dir, "templates/report.md", "template");
        createFile(dir, ".github/workflows/ci.yml", "on: push");
        git(dir, "add", ".");

        List<Path> result = resolver.resolve(dir);

        assertTrue(result.contains(Path.of("SKILL.md")));
        assertTrue(result.contains(Path.of("templates/report.md")));
        assertTrue(result.stream().noneMatch(p -> p.toString().startsWith(".github")));
    }

    // -------------------------------------------------------------------------
    // Requirement 2.5: idempotency – two calls return the same result
    // -------------------------------------------------------------------------

    @Test
    void resolveIsIdempotent(@TempDir Path dir) throws Exception {
        initRepo(dir);
        createFile(dir, "SKILL.md", "# skill");
        createFile(dir, "README.md", "readme");
        createFile(dir, ".gitignore", "*.log\n");
        createFile(dir, ".github/workflows/ci.yml", "on: push");
        createFile(dir, ".gitlab-ci.yml", "stages: [build]");
        git(dir, "add", "SKILL.md", "README.md", ".github/workflows/ci.yml", ".gitlab-ci.yml");

        List<Path> first = resolver.resolve(dir);
        List<Path> second = resolver.resolve(dir);

        assertEquals(first, second, "resolve() must return the same result on repeated calls");
    }

    // -------------------------------------------------------------------------
    // Requirement 2.4: failure when not a git repository
    // -------------------------------------------------------------------------

    @Test
    void throwsWhenNotAGitRepository(@TempDir Path dir) {
        // dir is a plain temp directory with no git init
        assertThrows(SkillPackException.class, () -> resolver.resolve(dir),
                "Should throw SkillPackException when directory is not a git repository");
    }
}
