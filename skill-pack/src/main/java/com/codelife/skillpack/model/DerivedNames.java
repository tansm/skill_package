package com.codelife.skillpack.model;

/**
 * Ecosystem-specific package names derived from {@link SkillMetadata}.
 *
 * @param mavenGroupId      Maven groupId, equal to the group field, e.g. "com.codelife.myai"
 * @param mavenArtifactId   Maven artifactId, equal to the name field, e.g. "tan-report-creator"
 * @param npmScope          npm scope, e.g. "@codelife-myai"
 * @param npmPackageName    full npm package name, e.g. "@codelife-myai/tan-report-creator"
 * @param pypiPackageName   PyPI package name, e.g. "codelife-myai-tan-report-creator"
 * @param pythonPackageName Python package directory name, e.g. "codelife_myai_tan_report_creator" (hyphens replaced with underscores)
 */
public record DerivedNames(
        String mavenGroupId,
        String mavenArtifactId,
        String npmScope,
        String npmPackageName,
        String pypiPackageName,
        String pythonPackageName
) {}
