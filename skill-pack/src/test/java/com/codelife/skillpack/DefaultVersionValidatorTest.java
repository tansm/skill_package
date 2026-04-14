package com.codelife.skillpack;

import com.codelife.skillpack.exception.VersionMismatchException;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DefaultVersionValidatorTest {

    // ── detectCiTag ──────────────────────────────────────────────────────────

    @Test
    void detectCiTag_returnsEmpty_whenNoEnvVarsSet() {
        DefaultVersionValidator validator = new DefaultVersionValidator(key -> null);
        assertEquals(Optional.empty(), validator.detectCiTag());
    }

    @Test
    void detectCiTag_prefersCiCommitTag_overOthers() {
        Map<String, String> env = Map.of(
            "CI_COMMIT_TAG",   "1.2.3",
            "GITHUB_REF_NAME", "2.0.0",
            "TAG_NAME",        "3.0.0"
        );
        DefaultVersionValidator validator = new DefaultVersionValidator(env::get);
        assertEquals(Optional.of("1.2.3"), validator.detectCiTag());
    }

    @Test
    void detectCiTag_fallsBackToGithubRefName_whenCiCommitTagAbsent() {
        Map<String, String> env = Map.of(
            "GITHUB_REF_NAME", "2.0.0",
            "TAG_NAME",        "3.0.0"
        );
        DefaultVersionValidator validator = new DefaultVersionValidator(env::get);
        assertEquals(Optional.of("2.0.0"), validator.detectCiTag());
    }

    @Test
    void detectCiTag_fallsBackToTagName_whenOthersAbsent() {
        Map<String, String> env = Map.of("TAG_NAME", "3.0.0");
        DefaultVersionValidator validator = new DefaultVersionValidator(env::get);
        assertEquals(Optional.of("3.0.0"), validator.detectCiTag());
    }

    @Test
    void detectCiTag_stripsLeadingVPrefix() {
        Map<String, String> env = Map.of("CI_COMMIT_TAG", "v1.9.0");
        DefaultVersionValidator validator = new DefaultVersionValidator(env::get);
        assertEquals(Optional.of("1.9.0"), validator.detectCiTag());
    }

    @Test
    void detectCiTag_doesNotStripV_whenNoVPrefix() {
        Map<String, String> env = Map.of("CI_COMMIT_TAG", "1.9.0");
        DefaultVersionValidator validator = new DefaultVersionValidator(env::get);
        assertEquals(Optional.of("1.9.0"), validator.detectCiTag());
    }

    @Test
    void detectCiTag_treatsBlankValueAsAbsent() {
        // blank CI_COMMIT_TAG → fall through to TAG_NAME
        DefaultVersionValidator validator = new DefaultVersionValidator(key ->
            "CI_COMMIT_TAG".equals(key) ? "   " :
            "TAG_NAME".equals(key)      ? "1.0.0" : null
        );
        assertEquals(Optional.of("1.0.0"), validator.detectCiTag());
    }

    // ── validate ─────────────────────────────────────────────────────────────

    @Test
    void validate_doesNotThrow_whenVersionsMatch() {
        DefaultVersionValidator validator = new DefaultVersionValidator(key -> null);
        assertDoesNotThrow(() -> validator.validate("1.9.0", "1.9.0"));
    }

    @Test
    void validate_throwsVersionMismatchException_whenVersionsDiffer() {
        DefaultVersionValidator validator = new DefaultVersionValidator(key -> null);
        VersionMismatchException ex = assertThrows(
            VersionMismatchException.class,
            () -> validator.validate("1.9.0", "2.0.0")
        );
        assertEquals("2.0.0", ex.getTagVersion());
        assertEquals("1.9.0", ex.getFrontmatterVersion());
    }

    @Test
    void validate_skipsValidation_whenExpectedVersionIsNull() {
        DefaultVersionValidator validator = new DefaultVersionValidator(key -> null);
        assertDoesNotThrow(() -> validator.validate("1.9.0", null));
    }

    @Test
    void validate_skipsValidation_whenExpectedVersionIsBlank() {
        DefaultVersionValidator validator = new DefaultVersionValidator(key -> null);
        assertDoesNotThrow(() -> validator.validate("1.9.0", "   "));
    }

    @Test
    void validate_skipsValidation_whenExpectedVersionIsEmpty() {
        DefaultVersionValidator validator = new DefaultVersionValidator(key -> null);
        assertDoesNotThrow(() -> validator.validate("1.9.0", ""));
    }
}
