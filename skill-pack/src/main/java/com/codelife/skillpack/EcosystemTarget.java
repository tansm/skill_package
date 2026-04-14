package com.codelife.skillpack;

/**
 * Enum representing the supported ecosystem targets for packaging and publishing.
 * Used by the {@code --target} option of the {@code publish} subcommand (requirement 9.7).
 */
public enum EcosystemTarget {
    maven,
    npm,
    pypi
}
