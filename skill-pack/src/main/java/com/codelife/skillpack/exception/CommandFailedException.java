package com.codelife.skillpack.exception;

/**
 * Thrown when an external command exits with a non-zero exit code (requirements 6.4, 7.4).
 */
public class CommandFailedException extends SkillPackException {

    private final String commandName;
    private final int exitCode;

    public CommandFailedException(String commandName, int exitCode, String message) {
        super(message);
        this.commandName = commandName;
        this.exitCode = exitCode;
    }

    public String getCommandName() {
        return commandName;
    }

    public int getExitCode() {
        return exitCode;
    }
}
