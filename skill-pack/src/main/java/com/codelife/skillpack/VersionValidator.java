package com.codelife.skillpack;

import com.codelife.skillpack.exception.VersionMismatchException;

import java.util.Optional;

/**
 * Validates that the Git tag version matches the frontmatter version (requirement 8).
 */
public interface VersionValidator {

    /**
     * Compares expectedVersion with frontmatterVersion and throws if they differ.
     * If expectedVersion is null or blank, validation is skipped.
     *
     * @param frontmatterVersion version from SKILL.md frontmatter
     * @param expectedVersion    expected version (from --expected-version or CI tag); null/blank skips validation
     * @throws VersionMismatchException if versions are non-blank and not equal
     */
    void validate(String frontmatterVersion, String expectedVersion)
            throws VersionMismatchException;

    /**
     * Reads CI tag from environment variables in priority order:
     * CI_COMMIT_TAG → GITHUB_REF_NAME → TAG_NAME.
     * Strips a leading 'v' prefix if present.
     *
     * @return the tag version, or empty if none of the env vars are set
     */
    Optional<String> detectCiTag();
}
