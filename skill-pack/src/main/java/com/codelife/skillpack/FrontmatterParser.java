package com.codelife.skillpack;

import com.codelife.skillpack.exception.SkillPackException;
import com.codelife.skillpack.model.SkillMetadata;

import java.nio.file.Path;

/**
 * Parses the YAML frontmatter from a SKILL.md file and returns validated {@link SkillMetadata}.
 */
public interface FrontmatterParser {

    /**
     * Reads {@code skillDir/SKILL.md}, extracts the YAML frontmatter block delimited by {@code ---},
     * validates all required fields, and returns the parsed metadata.
     *
     * @param skillDir directory that contains {@code SKILL.md}
     * @return validated {@link SkillMetadata}
     * @throws SkillPackException if the file is missing, the frontmatter is malformed,
     *                            or any field fails validation
     */
    SkillMetadata parse(Path skillDir) throws SkillPackException;
}
