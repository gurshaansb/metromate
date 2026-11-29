package com.routeplanner.exceptions;

/** Thrown for invalid top-up amounts (zero, negative, or above the card limit). */
public class InvalidAmountException extends TransitException {
    public InvalidAmountException(String message) { super(message); }
}
