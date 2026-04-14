package com.codelife.skillpack;

import com.codelife.skillpack.exception.CommandFailedException;
import com.codelife.skillpack.exception.SkillPackException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DefaultCommandExecutorTest {

    private final DefaultCommandExecutor executor = new DefaultCommandExecutor();
    private final Path workDir = Path.of(System.getProperty("java.io.tmpdir"));

    // ── Success cases ──────────────────────────────────────────────────────────

    @Test
    @DisabledOnOs(OS.WINDOWS)
    void execute_successfulCommand_doesNotThrow_unix() {
        assertDoesNotThrow(() -> executor.execute(List.of("echo", "hello"), workDir));
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void execute_successfulCommand_doesNotThrow_windows() {
        assertDoesNotThrow(() ->
                executor.execute(List.of("cmd", "/c", "echo", "hello"), workDir));
    }

    // ── Non-zero exit code ─────────────────────────────────────────────────────

    @Test
    @DisabledOnOs(OS.WINDOWS)
    void execute_nonZeroExitCode_throwsCommandFailedException_unix() {
        // `false` always exits with code 1 on Unix
        CommandFailedException ex = assertThrows(CommandFailedException.class,
                () -> executor.execute(List.of("false"), workDir));

        assertEquals("false", ex.getCommandName());
        assertNotEquals(0, ex.getExitCode());
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void execute_nonZeroExitCode_throwsCommandFailedException_windows() {
        CommandFailedException ex = assertThrows(CommandFailedException.class,
                () -> executor.execute(List.of("cmd", "/c", "exit", "1"), workDir));

        assertNotEquals(0, ex.getExitCode());
    }

    // ── Tool not found ─────────────────────────────────────────────────────────

    @Test
    void execute_toolNotFound_throwsSkillPackException() {
        SkillPackException ex = assertThrows(SkillPackException.class,
                () -> executor.execute(List.of("__nonexistent_tool_xyz__", "--version"), workDir));

        assertTrue(ex.getMessage().contains("__nonexistent_tool_xyz__"),
                "Exception message should mention the missing tool name");
    }

    // ── CommandFailedException carries tool name ───────────────────────────────

    @Test
    @DisabledOnOs(OS.WINDOWS)
    void execute_commandFailedException_containsToolName() {
        CommandFailedException ex = assertThrows(CommandFailedException.class,
                () -> executor.execute(List.of("false"), workDir));

        assertEquals("false", ex.getCommandName());
    }
}
