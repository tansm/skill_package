package com.codelife.skillpack.exception;

/**
 * Thrown when the Git tag version does not match the frontmatter version (requirement 8.2).
 */
public class VersionMismatchException extends SkillPackException {

    private final String tagVersion;
    private final String frontmatterVersion;

    public VersionMismatchException(String tagVersion, String frontmatterVersion) {
        super(String.format(
            "Version mismatch: tag version '%s' does not match frontmatter version '%s'",
            tagVersion, frontmatterVersion));
        this.tagVersion = tagVersion;
        this.frontmatterVersion = frontmatterVersion;
    }

    public String getTagVersion() {
        return tagVersion;
    }

    public String getFrontmatterVersion() {
        return frontmatterVersion;
    }
}
