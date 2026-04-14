package com.codelife.skillpack;

import com.codelife.skillpack.exception.VersionMismatchException;

import java.util.Optional;
import java.util.function.Function;

/**
 * Default implementation of {@link VersionValidator}.
 * Reads CI tag env vars and compares versions (requirements 8.1–8.5).
 */
public class DefaultVersionValidator implements VersionValidator {

    /** Priority-ordered env var names for CI tag detection (requirement 8.1). */
    private static final String[] CI_TAG_ENV_VARS = {
        "CI_COMMIT_TAG",   // GitLab CI
        "GITHUB_REF_NAME", // GitHub Actions
        "TAG_NAME"         // Jenkins
    };

    private final Function<String, String> envReader;

    /** Production constructor: reads from real environment. */
    public DefaultVersionValidator() {
        this(System::getenv);
    }

    /** Testable constructor: accepts a custom env reader. */
    public DefaultVersionValidator(Function<String, String> envReader) {
        this.envReader = envReader;
    }

    /**
     * Detects the CI tag by checking env vars in priority order and stripping a leading 'v'.
     * Returns empty if none of the env vars are set (requirement 8.3).
     */
    @Override
    public Optional<String> detectCiTag() {
        for (String varName : CI_TAG_ENV_VARS) {
            String value = envReader.apply(varName);
            if (value != null && !value.isBlank()) {
                // Strip leading 'v' prefix (e.g. "v1.9.0" → "1.9.0")
                return Optional.of(value.startsWith("v") ? value.substring(1) : value);
            }
        }
        return Optional.empty();
    }

    /**
     * Validates that expectedVersion matches frontmatterVersion.
     * Skips validation when expectedVersion is null or blank (requirement 8.3).
     * Throws {@link VersionMismatchException} on mismatch (requirement 8.2).
     */
    @Override
    public void validate(String frontmatterVersion, String expectedVersion)
            throws VersionMismatchException {
        if (expectedVersion == null || expectedVersion.isBlank()) {
            return; // no expected version → skip validation
        }
        if (!expectedVersion.equals(frontmatterVersion)) {
            throw new VersionMismatchException(expectedVersion, frontmatterVersion);
        }
    }
}
