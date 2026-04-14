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
 * The {@code publish} subcommand: build + publish commands.
 * Each ecosystem's publish step is independent (requirement 7.4).
 * Implements requirements 9.2, 9.3, 9.4, 9.5, 9.6, 9.7, 9.10.
 */
@Command(
    name = "publish",
    description = "Run the full build flow and then publish to ecosystem registries.",
    mixinStandardHelpOptions = true
)
public class PublishCommand implements Runnable {

    @Option(
        names = {"--source"},
        description = "Path(s) to skill directory or parent directory containing skill subdirs. Defaults to current directory.",
        arity = "0..*"
    )
    List<Path> sources;

    @Option(
        names = {"--target"},
        description = "Limit publishing to a single ecosystem: ${COMPLETION-CANDIDATES}."
    )
    EcosystemTarget target;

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
    public PublishCommand() {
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
    public PublishCommand(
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
            publishSkill(skillDir);
        }
    }

    private void publishSkill(Path skillDir) {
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

        // Step 3 & 4: Generate + package per ecosystem
        Path workDir;
        try {
            workDir = Files.createTempDirectory("skillpack-");
        } catch (IOException e) {
            throw new SkillPackException("Failed to create temp work directory", e);
        }

        List<EcosystemTarget> targets = BuildCommand.getTargets(target);

        // Build phase: generate + package (fail fast on any error)
        List<Path> generatedDirs = new ArrayList<>();
        for (EcosystemTarget eco : targets) {
            System.out.println("[skill-pack] Step: generate | Ecosystem: " + eco + " | Skill: " + metadata.name());
            Path generatedDir = runGenerator(eco, metadata, fileList, workDir);
            generatedDirs.add(generatedDir);

            System.out.println("[skill-pack] Step: package | Ecosystem: " + eco + " | Skill: " + metadata.name());
            commandExecutor.execute(BuildCommand.getPackageCommand(eco), generatedDir);
        }

        // Publish phase: each ecosystem is independent (requirement 7.4)
        List<CommandFailedException> publishFailures = new ArrayList<>();
        for (int i = 0; i < targets.size(); i++) {
            EcosystemTarget eco = targets.get(i);
            Path generatedDir = generatedDirs.get(i);
            System.out.println("[skill-pack] Step: publish | Ecosystem: " + eco + " | Skill: " + metadata.name());
            try {
                commandExecutor.execute(getPublishCommand(eco), generatedDir);
            } catch (CommandFailedException e) {
                System.err.println("[skill-pack] Publish failed for ecosystem " + eco + ": " + e.getMessage());
                publishFailures.add(e);
            }
        }

        if (!publishFailures.isEmpty()) {
            throw new SkillPackException(
                "One or more publish steps failed for skill: " + metadata.name()
                + " (" + publishFailures.size() + " failure(s))");
        }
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
                result.add(abs);
            } else if (Files.isDirectory(abs)) {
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

    /** Returns the publish command for the given ecosystem. */
    static List<String> getPublishCommand(EcosystemTarget eco) {
        return switch (eco) {
            case maven -> List.of("mvn", "deploy");
            case npm   -> List.of("npm", "publish");
            case pypi  -> List.of("twine", "upload", "dist/*");
        };
    }
}
