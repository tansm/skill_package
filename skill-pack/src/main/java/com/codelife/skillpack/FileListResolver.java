package com.codelife.skillpack;

import com.codelife.skillpack.exception.SkillPackException;

import java.nio.file.Path;
import java.util.List;

/**
 * Resolves the list of files to be packaged for a Skill directory.
 */
public interface FileListResolver {
    /**
     * Returns the list of relative paths to include in the package.
     *
     * @param skillDir the root directory of the Skill
     * @return ordered list of relative paths
     * @throws SkillPackException if {@code git ls-files} fails
     */
    List<Path> resolve(Path skillDir) throws SkillPackException;
}
