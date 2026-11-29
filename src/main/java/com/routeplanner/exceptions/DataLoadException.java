package com.routeplanner.exceptions;

/** Thrown when a CSV data file is missing or malformed, or the database fails. */
public class DataLoadException extends TransitException {
    public DataLoadException(String message) { super(message); }
    public DataLoadException(String message, Throwable cause) { super(message, cause); }
}
