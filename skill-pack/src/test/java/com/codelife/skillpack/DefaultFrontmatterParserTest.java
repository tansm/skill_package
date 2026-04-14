package com.codelife.skillpack;

import com.codelife.skillpack.exception.SkillPackException;
import com.codelife.skillpack.exception.ValidationException;
import com.codelife.skillpack.model.SkillMetadata;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link DefaultFrontmatterParser}.
 * Covers requirements 1.1 – 1.7.
 */
class DefaultFrontmatterParserTest {

    private final FrontmatterParser parser = new DefaultFrontmatterParser();

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private Path writeSkillMd(Path dir, String content) throws IOException {
        Path file = dir.resolve("SKILL.md");
        Files.writeString(file, content);
        return dir;
    }

    private String validFrontmatter() {
        return """
                ---
                name: tan-report-creator
                version: 1.9.0
                group: com.codelife.myai
                description: A skill for report creation
                ---
                # Skill content
                """;
    }

    // -------------------------------------------------------------------------
    // Requirement 1.1 + 1.7: happy path
    // -------------------------------------------------------------------------

    @Test
    void parsesValidFrontmatter(@TempDir Path dir) throws IOException {
        writeSkillMd(dir, validFrontmatter());
        SkillMetadata meta = parser.parse(dir);

        assertEquals("tan-report-creator", meta.name());
        assertEquals("1.9.0", meta.version());
        assertEquals("com.codelife.myai", meta.group());
        assertEquals("A skill for report creation", meta.description());
    }

    // -------------------------------------------------------------------------
    // Requirement 1.6: file not found
    // -------------------------------------------------------------------------

    @Test
    void throwsWhenSkillMdMissing(@TempDir Path dir) {
        SkillPackException ex = assertThrows(SkillPackException.class, () -> parser.parse(dir));
        assertTrue(ex.getMessage().contains("SKILL.md not found"),
                "Expected 'SKILL.md not found' in: " + ex.getMessage());
    }

    // -------------------------------------------------------------------------
    // Requirement 1.2: missing required fields
    // -------------------------------------------------------------------------

    @Test
    void throwsWhenNameMissing(@TempDir Path dir) throws IOException {
        writeSkillMd(dir, """
                ---
                version: 1.0.0
                group: com.example
                description: desc
                ---
                """);
        ValidationException ex = assertThrows(ValidationException.class, () -> parser.parse(dir));
        assertEquals("name", ex.getFieldName());
        assertNull(ex.getActualValue());
    }

    @Test
    void throwsWhenVersionMissing(@TempDir Path dir) throws IOException {
        writeSkillMd(dir, """
                ---
                name: my-skill
                group: com.example
                description: desc
                ---
                """);
        ValidationException ex = assertThrows(ValidationException.class, () -> parser.parse(dir));
        assertEquals("version", ex.getFieldName());
    }

    @Test
    void throwsWhenGroupMissing(@TempDir Path dir) throws IOException {
        writeSkillMd(dir, """
                ---
                name: my-skill
                version: 1.0.0
                description: desc
                ---
                """);
        ValidationException ex = assertThrows(ValidationException.class, () -> parser.parse(dir));
        assertEquals("group", ex.getFieldName());
    }

    @Test
    void throwsWhenDescriptionMissing(@TempDir Path dir) throws IOException {
        writeSkillMd(dir, """
                ---
                name: my-skill
                version: 1.0.0
                group: com.example
                ---
                """);
        ValidationException ex = assertThrows(ValidationException.class, () -> parser.parse(dir));
        assertEquals("description", ex.getFieldName());
    }

    // -------------------------------------------------------------------------
    // Requirement 1.3: name kebab-case validation
    // -------------------------------------------------------------------------

    @Test
    void throwsWhenNameHasUpperCase(@TempDir Path dir) throws IOException {
        writeSkillMd(dir, """
                ---
                name: MySkill
                version: 1.0.0
                group: com.example
                description: desc
                ---
                """);
        ValidationException ex = assertThrows(ValidationException.class, () -> parser.parse(dir));
        assertEquals("name", ex.getFieldName());
        assertEquals("MySkill", ex.getActualValue());
    }

    @Test
    void throwsWhenNameHasUnderscore(@TempDir Path dir) throws IOException {
        writeSkillMd(dir, """
                ---
                name: my_skill
                version: 1.0.0
                group: com.example
                description: desc
                ---
                """);
        ValidationException ex = assertThrows(ValidationException.class, () -> parser.parse(dir));
        assertEquals("name", ex.getFieldName());
    }

    @Test
    void acceptsNameWithDigitsAndHyphens(@TempDir Path dir) throws IOException {
        writeSkillMd(dir, """
                ---
                name: skill-v2-beta
                version: 1.0.0
                group: com.example
                description: desc
                ---
                """);
        SkillMetadata meta = parser.parse(dir);
        assertEquals("skill-v2-beta", meta.name());
    }

    // -------------------------------------------------------------------------
    // Requirement 1.4: version semver validation
    // -------------------------------------------------------------------------

    @Test
    void throwsWhenVersionNotSemver(@TempDir Path dir) throws IOException {
        writeSkillMd(dir, """
                ---
                name: my-skill
                version: 1.0
                group: com.example
                description: desc
                ---
                """);
        ValidationException ex = assertThrows(ValidationException.class, () -> parser.parse(dir));
        assertEquals("version", ex.getFieldName());
        assertEquals("1.0", ex.getActualValue());
    }

    @Test
    void throwsWhenVersionHasPreRelease(@TempDir Path dir) throws IOException {
        writeSkillMd(dir, """
                ---
                name: my-skill
                version: 1.0.0-SNAPSHOT
                group: com.example
                description: desc
                ---
                """);
        ValidationException ex = assertThrows(ValidationException.class, () -> parser.parse(dir));
        assertEquals("version", ex.getFieldName());
    }

    // -------------------------------------------------------------------------
    // Requirement 1.5: group reverse-domain validation
    // -------------------------------------------------------------------------

    @Test
    void throwsWhenGroupHasOnlyOneSegment(@TempDir Path dir) throws IOException {
        writeSkillMd(dir, """
                ---
                name: my-skill
                version: 1.0.0
                group: codelife
                description: desc
                ---
                """);
        ValidationException ex = assertThrows(ValidationException.class, () -> parser.parse(dir));
        assertEquals("group", ex.getFieldName());
        assertEquals("codelife", ex.getActualValue());
    }

    @Test
    void throwsWhenGroupHasUpperCase(@TempDir Path dir) throws IOException {
        writeSkillMd(dir, """
                ---
                name: my-skill
                version: 1.0.0
                group: com.codelife
                description: desc
                ---
                """);
        ValidationException ex = assertThrows(ValidationException.class, () -> parser.parse(dir));
        assertEquals("group", ex.getFieldName());
    }

    @Test
    void acceptsGroupWithThreeSegments(@TempDir Path dir) throws IOException {
        writeSkillMd(dir, """
                ---
                name: my-skill
                version: 1.0.0
                group: com.codelife.myai
                description: desc
                ---
                """);
        SkillMetadata meta = parser.parse(dir);
        assertEquals("com.codelife.myai", meta.group());
    }

    // -------------------------------------------------------------------------
    // description: empty string
    // -------------------------------------------------------------------------

    @Test
    void throwsWhenDescriptionIsEmpty(@TempDir Path dir) throws IOException {
        writeSkillMd(dir, """
                ---
                name: my-skill
                version: 1.0.0
                group: com.example
                description: "   "
                ---
                """);
        ValidationException ex = assertThrows(ValidationException.class, () -> parser.parse(dir));
        assertEquals("description", ex.getFieldName());
    }

    // -------------------------------------------------------------------------
    // Malformed frontmatter
    // -------------------------------------------------------------------------

    @Test
    void throwsWhenNoFrontmatterDelimiter(@TempDir Path dir) throws IOException {
        writeSkillMd(dir, "# Just a markdown file\nNo frontmatter here.\n");
        assertThrows(SkillPackException.class, () -> parser.parse(dir));
    }

    @Test
    void throwsWhenFrontmatterNotClosed(@TempDir Path dir) throws IOException {
        writeSkillMd(dir, """
                ---
                name: my-skill
                version: 1.0.0
                """);
        assertThrows(SkillPackException.class, () -> parser.parse(dir));
    }
}
