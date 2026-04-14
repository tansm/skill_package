package com.codelife.skillpack;

import com.codelife.skillpack.model.SkillMetadata;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for the CLI orchestration layer (BuildCommand).
 * Covers requirements 9.1 – 9.7.
 */
class BuildCommandTest {

    // -------------------------------------------------------------------------
    // Stub / mock implementations
    // -------------------------------------------------------------------------

    /** No-op version validator. */
    static class NoOpVersionValidator implements VersionValidator {
        @Override
        public void validate(String frontmatterVersion, String expectedVersion) { /* no-op */ }

        @Override
        public Optional<String> detectCiTag() { return Optional.empty(); }
    }

    /** Returns a fixed SkillMetadata regardless of the directory. */
    static class FixedFrontmatterParser implements FrontmatterParser {
        private final SkillMetadata metadata;

        FixedFrontmatterParser(SkillMetadata metadata) {
            this.metadata = metadata;
        }

        @Override
        public SkillMetadata parse(Path skillDir) {
            return metadata;
        }
    }

    /** Returns a fixed file list. */
    static class FixedFileListResolver implements FileListResolver {
        private final List<Path> files;

        FixedFileListResolver(List<Path> files) {
            this.files = files;
        }

        @Override
        public List<Path> resolve(Path skillDir) {
            return files;
        }
    }

    /** Records which ecosystems were called; returns a temp dir. */
    static class RecordingEcosystemGenerator implements EcosystemGenerator {
        final List<String> calledFor = new ArrayList<>();
        private final String name;
        private final Path returnDir;

        RecordingEcosystemGenerator(String name, Path returnDir) {
            this.name = name;
            this.returnDir = returnDir;
        }

        @Override
        public Path generate(SkillMetadata metadata, List<Path> fileList, Path workDir) {
            calledFor.add(name);
            return returnDir;
        }
    }

    /** Records which commands were called; no-op execution. */
    static class RecordingCommandExecutor implements CommandExecutor {
        final List<List<String>> executedCommands = new ArrayList<>();

        @Override
        public void execute(List<String> command, Path workDir) {
            executedCommands.add(new ArrayList<>(command));
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private static final SkillMetadata FIXED_METADATA = new SkillMetadata(
            "test-skill", "1.0.0", "com.example.test", "A test skill");

    private static final List<Path> FIXED_FILES = List.of(Path.of("SKILL.md"), Path.of("README.md"));

    private BuildCommand buildCommand(Path tempDir,
                                      RecordingEcosystemGenerator maven,
                                      RecordingEcosystemGenerator npm,
                                      RecordingEcosystemGenerator pypi,
                                      RecordingCommandExecutor executor) {
        return new BuildCommand(
                new NoOpVersionValidator(),
                new FixedFrontmatterParser(FIXED_METADATA),
                new FixedFileListResolver(FIXED_FILES),
                maven, npm, pypi,
                executor);
    }

    private RecordingEcosystemGenerator generator(String name, Path dir) {
        return new RecordingEcosystemGenerator(name, dir);
    }

    // -------------------------------------------------------------------------
    // Requirement 9.3 / 9.4: resolveSkillDirs
    // -------------------------------------------------------------------------

    @Test
    void resolveSkillDirs_directSkillDir(@TempDir Path tempDir) throws IOException {
        Files.createFile(tempDir.resolve("SKILL.md"));

        BuildCommand cmd = buildCommand(tempDir,
                generator("maven", tempDir), generator("npm", tempDir), generator("pypi", tempDir),
                new RecordingCommandExecutor());
        cmd.sources = List.of(tempDir);

        List<Path> dirs = cmd.resolveSkillDirs();

        assertEquals(1, dirs.size());
        assertEquals(tempDir.toAbsolutePath().normalize(), dirs.get(0));
    }

    @Test
    void resolveSkillDirs_parentDir_traversesSubdirs(@TempDir Path tempDir) throws IOException {
        Path skillA = Files.createDirectory(tempDir.resolve("skill-a"));
        Path skillB = Files.createDirectory(tempDir.resolve("skill-b"));
        Path noSkill = Files.createDirectory(tempDir.resolve("no-skill"));

        Files.createFile(skillA.resolve("SKILL.md"));
        Files.createFile(skillB.resolve("SKILL.md"));
        // noSkill has no SKILL.md

        BuildCommand cmd = buildCommand(tempDir,
                generator("maven", tempDir), generator("npm", tempDir), generator("pypi", tempDir),
                new RecordingCommandExecutor());
        cmd.sources = List.of(tempDir);

        List<Path> dirs = cmd.resolveSkillDirs();

        assertEquals(2, dirs.size());
        assertTrue(dirs.contains(skillA.toAbsolutePath().normalize()));
        assertTrue(dirs.contains(skillB.toAbsolutePath().normalize()));
        assertFalse(dirs.contains(noSkill.toAbsolutePath().normalize()));
    }

    @Test
    void resolveSkillDirs_multipleSources(@TempDir Path tempDir) throws IOException {
        Path dirA = Files.createDirectory(tempDir.resolve("skill-a"));
        Path dirB = Files.createDirectory(tempDir.resolve("skill-b"));
        Files.createFile(dirA.resolve("SKILL.md"));
        Files.createFile(dirB.resolve("SKILL.md"));

        BuildCommand cmd = buildCommand(tempDir,
                generator("maven", tempDir), generator("npm", tempDir), generator("pypi", tempDir),
                new RecordingCommandExecutor());
        cmd.sources = List.of(dirA, dirB);

        List<Path> dirs = cmd.resolveSkillDirs();

        assertEquals(2, dirs.size());
        assertTrue(dirs.contains(dirA.toAbsolutePath().normalize()));
        assertTrue(dirs.contains(dirB.toAbsolutePath().normalize()));
    }

    // -------------------------------------------------------------------------
    // Requirement 9.7: getTargets filtering
    // -------------------------------------------------------------------------

    @Test
    void getTargets_null_returnsAll() {
        List<EcosystemTarget> targets = BuildCommand.getTargets(null);
        assertEquals(3, targets.size());
        assertTrue(targets.contains(EcosystemTarget.maven));
        assertTrue(targets.contains(EcosystemTarget.npm));
        assertTrue(targets.contains(EcosystemTarget.pypi));
    }

    @Test
    void getTargets_maven_returnsOnlyMaven() {
        List<EcosystemTarget> targets = BuildCommand.getTargets(EcosystemTarget.maven);
        assertEquals(List.of(EcosystemTarget.maven), targets);
    }

    @Test
    void getTargets_npm_returnsOnlyNpm() {
        List<EcosystemTarget> targets = BuildCommand.getTargets(EcosystemTarget.npm);
        assertEquals(List.of(EcosystemTarget.npm), targets);
    }

    @Test
    void getTargets_pypi_returnsOnlyPypi() {
        List<EcosystemTarget> targets = BuildCommand.getTargets(EcosystemTarget.pypi);
        assertEquals(List.of(EcosystemTarget.pypi), targets);
    }
}
