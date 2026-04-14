package com.codelife.skillpack;

import com.codelife.skillpack.exception.CommandFailedException;
import com.codelife.skillpack.exception.SkillPackException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;

/**
 * Default implementation of {@link CommandExecutor} using {@link ProcessBuilder}.
 * Checks tool availability before execution and forwards subprocess stderr to System.err.
 */
public class DefaultCommandExecutor implements CommandExecutor {

    @Override
    public void execute(List<String> command, Path workDir) throws CommandFailedException {
        if (command == null || command.isEmpty()) {
            throw new SkillPackException("Command must not be empty");
        }

        String tool = command.get(0);
        checkToolAvailable(tool);

        try {
            ProcessBuilder pb = new ProcessBuilder(command);
            pb.directory(workDir.toFile());
            pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
            pb.redirectErrorStream(false);

            Process process = pb.start();

            // Forward stderr from subprocess to our stderr in a separate thread
            Thread stderrForwarder = new Thread(() -> {
                try (InputStream err = process.getErrorStream()) {
                    err.transferTo(System.err);
                } catch (IOException ignored) {
                    // Best-effort forwarding
                }
            });
            stderrForwarder.setDaemon(true);
            stderrForwarder.start();

            int exitCode = process.waitFor();
            stderrForwarder.join();

            if (exitCode != 0) {
                throw new CommandFailedException(
                        tool,
                        exitCode,
                        "Command '" + tool + "' failed with exit code " + exitCode
                );
            }
        } catch (IOException e) {
            throw new SkillPackException("Failed to execute command '" + tool + "': " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SkillPackException("Interrupted while waiting for command '" + tool + "'", e);
        }
    }

    /**
     * Checks whether the given tool is available on PATH using {@code which} (Unix) or {@code where} (Windows).
     *
     * @param tool the tool name to check
     * @throws SkillPackException if the tool is not found
     */
    private void checkToolAvailable(String tool) {
        String checker = isWindows() ? "where" : "which";
        try {
            Process process = new ProcessBuilder(checker, tool)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                throw new SkillPackException(
                        "Required tool '" + tool + "' is not available on PATH. " +
                        "Please install '" + tool + "' before running skillPack."
                );
            }
        } catch (IOException e) {
            throw new SkillPackException(
                    "Could not check availability of tool '" + tool + "': " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SkillPackException("Interrupted while checking tool availability for '" + tool + "'", e);
        }
    }

    private boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase().contains("win");
    }
}
