package com.example.importer.exception;

/**
 * Exception thrown when an error occurs during the import process.
 * This exception wraps IO errors, HTTP errors, or other failures encountered
 * while importing metadata records into the repository.
 * 
 */
public class ImportFailedException extends RuntimeException {
    /**
     * Constructs a new ImportFailedException with the specified detail message and cause.
     *
     * @param msg   the detail message
     * @param cause the cause of the exception
     */
    public ImportFailedException(String msg, Throwable cause) {
        super(msg, cause);
    }

    /**
     * Constructs a new ImportFailedException with the specified detail message.
     *
     * @param msg the detail message
     */
    public ImportFailedException(String msg) {
        super(msg);
    }
}
