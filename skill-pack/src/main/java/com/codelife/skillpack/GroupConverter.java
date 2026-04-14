package com.codelife.skillpack;

import com.codelife.skillpack.exception.ValidationException;

/**
 * Converts the {@code group} field (reverse-domain notation) to ecosystem-specific
 * namespace identifiers (requirements 10.1–10.5).
 */
public class GroupConverter {

    /**
     * Returns the group as-is for use as Maven groupId (requirement 10.1).
     */
    public String toMavenGroupId(String group) {
        validateGroup(group);
        return group;
    }

    /**
     * Derives the npm scope from the last two segments of group, joined with {@code -}
     * and prefixed with {@code @} (requirement 10.2).
     * <p>Example: {@code com.codelife.myai} → {@code @codelife-myai}</p>
     */
    public String toNpmScope(String group) {
        return "@" + lastTwoSegmentsJoined(group);
    }

    /**
     * Derives the PyPI package name prefix from the last two segments of group,
     * joined with {@code -} (requirement 10.3).
     * <p>Example: {@code com.codelife.myai} → {@code codelife-myai}</p>
     */
    public String toPypiPrefix(String group) {
        return lastTwoSegmentsJoined(group);
    }

    // -------------------------------------------------------------------------

    private String lastTwoSegmentsJoined(String group) {
        validateGroup(group);
        String[] parts = group.split("\\.");
        // validateGroup already ensures parts.length >= 2
        String second = parts[parts.length - 2];
        String last   = parts[parts.length - 1];
        return second + "-" + last;
    }

    /**
     * Throws {@link ValidationException} when group has fewer than two segments
     * (requirement 10.4).
     */
    private void validateGroup(String group) {
        if (group == null || !group.contains(".")) {
            throw new ValidationException(
                    "group",
                    group,
                    "group must contain at least two segments separated by '.', but was: " + group);
        }
    }
}
