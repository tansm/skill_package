package com.codelife.skillpack;

import picocli.CommandLine;
import picocli.CommandLine.Command;

/**
 * Main entry point for the skillPack CLI tool.
 *
 * <p>Provides {@code build} and {@code publish} subcommands.
 * Unknown subcommands/options result in a non-zero exit code and usage output (requirement 9.8).
 * {@code --help} / {@code -h} prints help and exits with zero (requirement 9.9).
 */
@Command(
    name = "skill-pack",
    description = "Package and publish Skills to Maven, npm, and PyPI ecosystems.",
    mixinStandardHelpOptions = true,
    subcommands = {BuildCommand.class, PublishCommand.class}
)
public class SkillPackCli implements Runnable {

    @Override
    public void run() {
        // No subcommand given: print usage and exit non-zero (requirement 9.8)
        CommandLine.usage(this, System.out);
        throw new CommandLine.ParameterException(
            new CommandLine(this), "A subcommand is required.");
    }

    public static void main(String[] args) {
        int exitCode = new CommandLine(new SkillPackCli())
            .setCaseInsensitiveEnumValuesAllowed(true)
            .execute(args);
        System.exit(exitCode);
    }
}
