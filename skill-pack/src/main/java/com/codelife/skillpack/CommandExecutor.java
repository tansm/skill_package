package com.codelife.skillpack;

import com.codelife.skillpack.exception.CommandFailedException;

import java.nio.file.Path;
import java.util.List;

/**
 * Executes external commands, forwarding stderr and handling non-zero exit codes.
 */
public interface CommandExecutor {
    /**
     * Executes the given command in the specified working directory.
     *
     * @param command  the command and its arguments (first element is the tool name)
     * @param workDir  the working directory for the command
     * @throws CommandFailedException if the command exits with a non-zero exit code
     */
    void execute(List<String> command, Path workDir) throws CommandFailedException;
}
