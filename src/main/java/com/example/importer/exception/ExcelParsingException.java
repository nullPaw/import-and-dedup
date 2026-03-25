package com.example.importer.exception;

/**
 * Exception thrown when an error occurs during Excel file parsing.
 * This exception wraps IO errors, missing required columns,
 * or other parsing-related issues encountered while reading Excel files.
 * 
 */
public class ExcelParsingException extends RuntimeException {
    /**
     * Constructs a new ExcelParsingException with the specified detail message and cause.
     *
     * @param msg   the detail message
     * @param cause the cause of the exception
     */
    public ExcelParsingException(String msg, Throwable cause) {
        super(msg, cause);
    }

    /**
     * Constructs a new ExcelParsingException with the specified detail message.
     *
     * @param msg the detail message
     */
    public ExcelParsingException(String msg) {
        super(msg);
    }
}
