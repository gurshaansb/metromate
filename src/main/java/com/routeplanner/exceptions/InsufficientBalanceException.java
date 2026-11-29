package com.routeplanner.exceptions;

/** Thrown when a card does not have enough balance to pay a fare. */
public class InsufficientBalanceException extends TransitException {
    private final double required;
    private final double available;

    public InsufficientBalanceException(double required, double available) {
        super(String.format("Insufficient balance: fare AED %.2f, balance AED %.2f",
                required, available));
        this.required = required;
        this.available = available;
    }
    public double getRequired() { return required; }
    public double getAvailable() { return available; }
}
