package com.example.importer.exception;

/**
 * Exception thrown when a required mapping is not found.
 * This exception is used to indicate that a mapping necessary for processing
 * was missing or could not be located.
 */
public class MappingNotFoundException extends RuntimeException {
    /**
     * Constructs a new MappingNotFoundException with the specified detail message and cause.
     *
     * @param msg   the detail message
     * @param cause the cause of the exception
     */
    public MappingNotFoundException(String msg, Throwable cause) {
        super(msg, cause);
    }

    /**
     * Constructs a new MappingNotFoundException with the specified detail message.
     *
     * @param msg the detail message
     */
    public MappingNotFoundException(String msg) {
        super(msg);
    }
}
