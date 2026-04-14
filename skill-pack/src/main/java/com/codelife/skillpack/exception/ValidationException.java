package com.codelife.skillpack.exception;

/**
 * Thrown when a frontmatter field fails validation (requirements 1.2–1.5).
 */
public class ValidationException extends SkillPackException {

    private final String fieldName;
    private final String actualValue;

    public ValidationException(String fieldName, String actualValue, String message) {
        super(message);
        this.fieldName = fieldName;
        this.actualValue = actualValue;
    }

    public String getFieldName() {
        return fieldName;
    }

    public String getActualValue() {
        return actualValue;
    }
}
