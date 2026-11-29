package com.routeplanner.exceptions;

/** Base checked exception for every domain error in the planner. */
public class TransitException extends Exception {
    public TransitException(String message) { super(message); }
    public TransitException(String message, Throwable cause) { super(message, cause); }
}
