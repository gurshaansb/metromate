package com.routeplanner.model;

import com.routeplanner.exceptions.InsufficientBalanceException;
import com.routeplanner.exceptions.InvalidAmountException;

/**
 * Abstract Nol card. Each subclass decides how to price a trip
 * (polymorphism through {@link #calculateFare(int)}).
 */
public abstract class Card implements FareCalculable {
    public static final double MAX_BALANCE = 5000.0;   // RTA e-purse limit
    public static final double MIN_TOP_UP = 5.0;

    private final String cardId;
    private final String holderName;
    private double balance;
    protected final FareTable fareTable;

    protected Card(String cardId, String holderName, double balance, FareTable fareTable) {
        this.cardId = cardId;
        this.holderName = holderName;
        this.balance = balance;
        this.fareTable = fareTable;
    }

    public abstract CardType getType();

    /** Which row of fares.csv this card reads from. */
    protected abstract String getFareClass();

    @Override
    public double calculateFare(int zonesCrossed) {
        return fareTable.get(getFareClass()).forZones(zonesCrossed);
    }

    /** Daily cap in AED, or null if the card has no cap modelled. */
    public Double getDailyCap() {
        return fareTable.get(getFareClass()).dailyCap();
    }

    /**
     * Fare actually charged after applying the daily cap.
     * @param spentToday amount already charged on this card today
     */
    public double chargeableFare(double fare, double spentToday) {
        Double cap = getDailyCap();
        if (cap == null) return fare;
        return Math.max(0, Math.min(fare, cap - spentToday));
    }

    public void deduct(double amount) throws InsufficientBalanceException {
        if (amount > balance + 1e-9) throw new InsufficientBalanceException(amount, balance);
        balance = round2(balance - amount);
    }

    public void topUp(double amount) throws InvalidAmountException {
        if (amount < MIN_TOP_UP) throw new InvalidAmountException("Minimum top-up is AED " + MIN_TOP_UP);
        if (balance + amount > MAX_BALANCE)
            throw new InvalidAmountException("Card balance cannot exceed AED " + MAX_BALANCE);
        balance = round2(balance + amount);
    }

    private static double round2(double v) { return Math.round(v * 100.0) / 100.0; }

    public String getCardId() { return cardId; }
    public String getHolderName() { return holderName; }
    public double getBalance() { return balance; }

    @Override public String toString() {
        return String.format("%s card %s (%s) - AED %.2f", getType(), cardId, holderName, balance);
    }
}
