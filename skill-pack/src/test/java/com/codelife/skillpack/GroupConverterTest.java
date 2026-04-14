package com.codelife.skillpack;

import com.codelife.skillpack.exception.ValidationException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GroupConverterTest {

    private final GroupConverter converter = new GroupConverter();

    // --- toMavenGroupId ---

    @Test
    void toMavenGroupId_returnsGroupUnchanged() {
        assertEquals("com.codelife.myai", converter.toMavenGroupId("com.codelife.myai"));
    }

    @Test
    void toMavenGroupId_twoSegments_returnsGroupUnchanged() {
        assertEquals("com.example", converter.toMavenGroupId("com.example"));
    }

    // --- toNpmScope ---

    @Test
    void toNpmScope_threeSegments_takesLastTwo() {
        assertEquals("@codelife-myai", converter.toNpmScope("com.codelife.myai"));
    }

    @Test
    void toNpmScope_twoSegments_usesBothSegments() {
        assertEquals("@com-example", converter.toNpmScope("com.example"));
    }

    // --- toPypiPrefix ---

    @Test
    void toPypiPrefix_threeSegments_takesLastTwo() {
        assertEquals("codelife-myai", converter.toPypiPrefix("com.codelife.myai"));
    }

    @Test
    void toPypiPrefix_twoSegments_usesBothSegments() {
        assertEquals("com-example", converter.toPypiPrefix("com.example"));
    }

    // --- single-segment validation ---

    @Test
    void toMavenGroupId_singleSegment_throwsValidationException() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> converter.toMavenGroupId("singlegroup"));
        assertEquals("group", ex.getFieldName());
        assertEquals("singlegroup", ex.getActualValue());
    }

    @Test
    void toNpmScope_singleSegment_throwsValidationException() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> converter.toNpmScope("singlegroup"));
        assertEquals("group", ex.getFieldName());
        assertEquals("singlegroup", ex.getActualValue());
    }

    @Test
    void toPypiPrefix_singleSegment_throwsValidationException() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> converter.toPypiPrefix("singlegroup"));
        assertEquals("group", ex.getFieldName());
        assertEquals("singlegroup", ex.getActualValue());
    }

    @Test
    void toPypiPrefix_nullGroup_throwsValidationException() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> converter.toPypiPrefix(null));
        assertEquals("group", ex.getFieldName());
        assertNull(ex.getActualValue());
    }

    // --- idempotency (requirement 10.5) ---

    @Test
    void conversions_areIdempotent() {
        String group = "com.codelife.myai";
        assertEquals(converter.toMavenGroupId(group), converter.toMavenGroupId(group));
        assertEquals(converter.toNpmScope(group),     converter.toNpmScope(group));
        assertEquals(converter.toPypiPrefix(group),   converter.toPypiPrefix(group));
    }
}
