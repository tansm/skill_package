package com.codelife.skillpack;

import com.codelife.skillpack.exception.CommandFailedException;
import com.codelife.skillpack.exception.SkillPackException;
import com.codelife.skillpack.model.SkillMetadata;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The {@code build} subcommand: parse → file list → generate descriptors → package commands.
 * Implements requirements 9.1, 9.3, 9.4, 9.5, 9.6, 9.10.
 */
@Command(
    name = "build",
    description = "Parse SKILL.md, generate ecosystem descriptors, and run package commands.",
    mixinStandardHelpOptions = true
)
public class BuildCommand implements Runnable {

    @Option(
        names = {"--source"},
        description = "Path(s) to skill directory or parent directory containing skill subdirs. Defaults to current directory.",
        arity = "0..*"
    )
    List<Path> sources;

    @Option(
        names = {"--expected-version"},
        description = "Expected version to validate against frontmatter version."
    )
    String expectedVersion;

    // Dependencies (default implementations)
    private final VersionValidator versionValidator;
    private final FrontmatterParser frontmatterParser;
    private final FileListResolver fileListResolver;
    private final EcosystemGenerator mavenGenerator;
    private final EcosystemGenerator npmGenerator;
    private final EcosystemGenerator pypiGenerator;
    private final CommandExecutor commandExecutor;

    /** Production constructor using default implementations. */
    public BuildCommand() {
        this(
            new DefaultVersionValidator(),
            new DefaultFrontmatterParser(),
            new DefaultFileListResolver(),
            new MavenGenerator(),
            new NpmGenerator(),
            new PypiGenerator(),
            new DefaultCommandExecutor()
        );
    }

    /** Testable constructor with injected dependencies. */
    public BuildCommand(
            VersionValidator versionValidator,
            FrontmatterParser frontmatterParser,
            FileListResolver fileListResolver,
            EcosystemGenerator mavenGenerator,
            EcosystemGenerator npmGenerator,
            EcosystemGenerator pypiGenerator,
            CommandExecutor commandExecutor) {
        this.versionValidator = versionValidator;
        this.frontmatterParser = frontmatterParser;
        this.fileListResolver = fileListResolver;
        this.mavenGenerator = mavenGenerator;
        this.npmGenerator = npmGenerator;
        this.pypiGenerator = pypiGenerator;
        this.commandExecutor = commandExecutor;
    }

    @Override
    public void run() {
        List<Path> skillDirs = resolveSkillDirs();
        for (Path skillDir : skillDirs) {
            buildSkill(skillDir, null);
        }
    }

    /**
     * Builds a single skill directory for the given target (null = all ecosystems).
     * Returns true if all steps succeeded.
     */
    boolean buildSkill(Path skillDir, EcosystemTarget target) {
        skillDir = skillDir.toAbsolutePath().normalize();

        // Step 1: Version validation
        System.out.println("[skill-pack] Step: version-validation | Skill: " + skillDir.getFileName());
        SkillMetadata metadata = frontmatterParser.parse(skillDir);
        String effectiveExpectedVersion = expectedVersion;
        if (effectiveExpectedVersion == null || effectiveExpectedVersion.isBlank()) {
            effectiveExpectedVersion = versionValidator.detectCiTag().orElse(null);
        }
        versionValidator.validate(metadata.version(), effectiveExpectedVersion);

        System.out.println("[skill-pack] Processing skill: " + metadata.name());

        // Step 2: File list
        System.out.println("[skill-pack] Step: file-list-resolve | Skill: " + metadata.name());
        List<Path> fileList = fileListResolver.resolve(skillDir);

        // Step 3 & 4: Generate descriptors and run package commands per ecosystem
        Path workDir;
        try {
            workDir = Files.createTempDirectory("skillpack-");
        } catch (IOException e) {
            throw new SkillPackException("Failed to create temp work directory", e);
        }

        List<EcosystemTarget> targets = getTargets(target);

        for (EcosystemTarget eco : targets) {
            System.out.println("[skill-pack] Step: generate | Ecosystem: " + eco + " | Skill: " + metadata.name());
            Path generatedDir = runGenerator(eco, metadata, fileList, workDir);

            System.out.println("[skill-pack] Step: package | Ecosystem: " + eco + " | Skill: " + metadata.name());
            List<String> packageCmd = getPackageCommand(eco);
            commandExecutor.execute(packageCmd, generatedDir);
        }

        return true;
    }

    /**
     * Resolves the list of skill directories from --source options.
     * Requirement 9.3: default to current dir; 9.4: traverse subdirs if parent; 9.5: multiple sources.
     */
    List<Path> resolveSkillDirs() {
        List<Path> effectiveSources = (sources == null || sources.isEmpty())
                ? List.of(Path.of("."))
                : sources;

        List<Path> result = new ArrayList<>();
        for (Path source : effectiveSources) {
            Path abs = source.toAbsolutePath().normalize();
            if (Files.exists(abs.resolve("SKILL.md"))) {
                // Direct skill directory
                result.add(abs);
            } else if (Files.isDirectory(abs)) {
                // Parent directory: traverse direct subdirs (requirement 9.4)
                try {
                    Files.list(abs)
                        .filter(Files::isDirectory)
                        .filter(d -> Files.exists(d.resolve("SKILL.md")))
                        .sorted()
                        .forEach(result::add);
                } catch (IOException e) {
                    throw new SkillPackException("Failed to list directory: " + abs, e);
                }
            }
        }
        return result;
    }

    private Path runGenerator(EcosystemTarget eco, SkillMetadata metadata, List<Path> fileList, Path workDir) {
        return switch (eco) {
            case maven -> mavenGenerator.generate(metadata, fileList, workDir);
            case npm   -> npmGenerator.generate(metadata, fileList, workDir);
            case pypi  -> pypiGenerator.generate(metadata, fileList, workDir);
        };
    }

    /** Returns the package command for the given ecosystem. */
    static List<String> getPackageCommand(EcosystemTarget eco) {
        return switch (eco) {
            case maven -> List.of("mvn", "package");
            case npm   -> List.of("npm", "pack");
            case pypi  -> List.of("python", "-m", "build");
        };
    }

    /** Returns the list of ecosystems to process, filtered by target (null = all). */
    static List<EcosystemTarget> getTargets(EcosystemTarget target) {
        if (target == null) {
            return List.of(EcosystemTarget.maven, EcosystemTarget.npm, EcosystemTarget.pypi);
        }
        return List.of(target);
    }
}
