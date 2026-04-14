package com.codelife.skillpack.model;

/**
 * Metadata parsed from a SKILL.md frontmatter block.
 *
 * @param name        Skill identifier in kebab-case, e.g. "tan-report-creator"
 * @param version     semver version string, e.g. "1.9.0"
 * @param group       reverse-domain organisation identifier, e.g. "com.codelife.myai"
 * @param description non-empty description of the Skill
 */
public record SkillMetadata(
        String name,
        String version,
        String group,
        String description
) {}
