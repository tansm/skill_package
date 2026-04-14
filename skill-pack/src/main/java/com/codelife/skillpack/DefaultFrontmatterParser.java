package com.codelife.skillpack;

import com.codelife.skillpack.exception.SkillPackException;
import com.codelife.skillpack.exception.ValidationException;
import com.codelife.skillpack.model.SkillMetadata;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Default implementation of {@link FrontmatterParser}.
 *
 * <p>Reads {@code SKILL.md} from the given skill directory, extracts the YAML block
 * between the first pair of {@code ---} delimiters, parses it with SnakeYAML, and
 * validates each required field according to requirements 1.1–1.7.
 */
public class DefaultFrontmatterParser implements FrontmatterParser {

    private static final String SKILL_MD = "SKILL.md";

    // Requirement 1.3: kebab-case – lowercase letters, digits, hyphens; must start with a letter
    private static final Pattern NAME_PATTERN = Pattern.compile("^[a-z][a-z0-9-]*$");

    // Requirement 1.4: semver – MAJOR.MINOR.PATCH
    private static final Pattern VERSION_PATTERN = Pattern.compile("^\\d+\\.\\d+\\.\\d+$");

    // Requirement 1.5: reverse-domain, at least two segments, each starting with a lowercase letter
    private static final Pattern GROUP_PATTERN =
            Pattern.compile("^[a-z][a-z0-9]*(\\.[a-z][a-z0-9]*)+$");

    @Override
    public SkillMetadata parse(Path skillDir) throws SkillPackException {
        Path skillMd = skillDir.resolve(SKILL_MD);

        // Requirement 1.6: file must exist
        if (!Files.exists(skillMd)) {
            throw new SkillPackException(
                    "SKILL.md not found: " + skillMd.toAbsolutePath());
        }

        String content;
        try {
            content = Files.readString(skillMd);
        } catch (IOException e) {
            throw new SkillPackException("Failed to read " + skillMd.toAbsolutePath(), e);
        }

        String yamlBlock = extractFrontmatter(content, skillMd);
        Map<String, Object> fields = parseYaml(yamlBlock, skillMd);

        String name        = validateName(fields);
        String version     = validateVersion(fields);
        String group       = validateGroup(fields);
        String description = validateDescription(fields);

        // Requirement 1.7: return parsed metadata for downstream steps
        return new SkillMetadata(name, version, group, description);
    }

    // -------------------------------------------------------------------------
    // Frontmatter extraction
    // -------------------------------------------------------------------------

    /**
     * Extracts the YAML text between the first {@code ---} line and the second {@code ---} line.
     */
    private String extractFrontmatter(String content, Path skillMd) {
        String[] lines = content.split("\r?\n", -1);

        // The very first line must be "---"
        if (lines.length < 2 || !lines[0].trim().equals("---")) {
            throw new SkillPackException(
                    "No YAML frontmatter found in " + skillMd.toAbsolutePath()
                    + ": file must start with '---'");
        }

        StringBuilder yaml = new StringBuilder();
        boolean closed = false;
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].trim().equals("---")) {
                closed = true;
                break;
            }
            yaml.append(lines[i]).append('\n');
        }

        if (!closed) {
            throw new SkillPackException(
                    "Malformed frontmatter in " + skillMd.toAbsolutePath()
                    + ": missing closing '---'");
        }

        return yaml.toString();
    }

    // -------------------------------------------------------------------------
    // YAML parsing
    // -------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseYaml(String yamlBlock, Path skillMd) {
        try {
            Yaml yaml = new Yaml();
            Object parsed = yaml.load(yamlBlock);
            if (!(parsed instanceof Map)) {
                throw new SkillPackException(
                        "Frontmatter in " + skillMd.toAbsolutePath()
                        + " is not a YAML mapping");
            }
            return (Map<String, Object>) parsed;
        } catch (Exception e) {
            if (e instanceof SkillPackException) throw (SkillPackException) e;
            throw new SkillPackException(
                    "Failed to parse YAML frontmatter in " + skillMd.toAbsolutePath(), e);
        }
    }

    // -------------------------------------------------------------------------
    // Field validators
    // -------------------------------------------------------------------------

    /** Requirement 1.2 + 1.3 */
    private String validateName(Map<String, Object> fields) {
        Object raw = fields.get("name");
        if (raw == null) {
            throw new ValidationException("name", null,
                    "Missing required field 'name' in SKILL.md frontmatter");
        }
        String value = raw.toString();
        if (!NAME_PATTERN.matcher(value).matches()) {
            throw new ValidationException("name", value,
                    "Field 'name' must be kebab-case (^[a-z][a-z0-9-]*$), got: " + value);
        }
        return value;
    }

    /** Requirement 1.2 + 1.4 */
    private String validateVersion(Map<String, Object> fields) {
        Object raw = fields.get("version");
        if (raw == null) {
            throw new ValidationException("version", null,
                    "Missing required field 'version' in SKILL.md frontmatter");
        }
        String value = raw.toString();
        if (!VERSION_PATTERN.matcher(value).matches()) {
            throw new ValidationException("version", value,
                    "Field 'version' must be semver (^\\d+\\.\\d+\\.\\d+$), got: " + value);
        }
        return value;
    }

    /** Requirement 1.2 + 1.5 */
    private String validateGroup(Map<String, Object> fields) {
        Object raw = fields.get("group");
        if (raw == null) {
            throw new ValidationException("group", null,
                    "Missing required field 'group' in SKILL.md frontmatter");
        }
        String value = raw.toString();
        if (!GROUP_PATTERN.matcher(value).matches()) {
            throw new ValidationException("group", value,
                    "Field 'group' must be reverse-domain with at least two segments "
                    + "(^[a-z][a-z0-9]*(\\.[a-z][a-z0-9]*)+$), got: " + value);
        }
        return value;
    }

    /** Requirement 1.2 (description non-empty) */
    private String validateDescription(Map<String, Object> fields) {
        Object raw = fields.get("description");
        if (raw == null) {
            throw new ValidationException("description", null,
                    "Missing required field 'description' in SKILL.md frontmatter");
        }
        String value = raw.toString().trim();
        if (value.isEmpty()) {
            throw new ValidationException("description", "",
                    "Field 'description' must not be empty");
        }
        return raw.toString();
    }
}
