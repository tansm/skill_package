package com.codelife.skillpack;

import com.codelife.skillpack.exception.SkillPackException;
import com.codelife.skillpack.model.SkillMetadata;

import java.nio.file.Path;
import java.util.List;

/**
 * Interface for ecosystem-specific package descriptor generators.
 * Each ecosystem (Maven, npm, PyPI) implements this interface to generate its package descriptor files.
 */
public interface EcosystemGenerator {

    /**
     * Generates package descriptor files for the target ecosystem.
     *
     * @param metadata metadata parsed from SKILL.md frontmatter
     * @param fileList list of relative file paths to include in the package
     * @param workDir  working directory; generated files will be placed in a subdirectory
     * @return path to the directory containing the generated files
     * @throws SkillPackException if generation fails
     */
    Path generate(SkillMetadata metadata, List<Path> fileList, Path workDir)
            throws SkillPackException;
}
