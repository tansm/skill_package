package com.codelife.skillpack.exception;

/**
 * Base runtime exception for all skillPack errors.
 */
public class SkillPackException extends RuntimeException {

    public SkillPackException(String message) {
        super(message);
    }

    public SkillPackException(String message, Throwable cause) {
        super(message, cause);
    }
}
