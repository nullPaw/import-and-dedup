package com.example.importer.exception;

/**
 * Exception thrown when an error occurs during duplicate checking.
 * This exception wraps IO errors, network errors, or parsing failures
 * encountered while checking for duplicate metadata records.
 * 
 */
public class DuplicateCheckException extends RuntimeException {
    /**
     * Constructs a new DuplicateCheckException with the specified detail message and cause.
     * It takes a message that describes the error and a cause
     *
     * @param msg   the detail message
     * @param cause the cause of the exception
     */
    public DuplicateCheckException(String msg, Throwable cause) {
        super(msg, cause);
    }

    /**
     * Constructs a new DuplicateCheckException with the specified detail message.
     *
     * @param msg the detail message
     */
    public DuplicateCheckException(String msg) {
        super(msg);
    }
}

