package com.routeplanner.model;

/**
 * Personal (Blue) card with the student concession.
 * Overrides calculateFare to apply a 50% discount on the Blue fare.
 */
public class StudentCard extends Card {
    public static final double STUDENT_DISCOUNT = 0.50;

    public StudentCard(String id, String holder, double balance, FareTable fares) {
        super(id, holder, balance, fares);
    }

    @Override public CardType getType() { return CardType.STUDENT; }
    @Override protected String getFareClass() { return "BLUE"; }

    @Override
    public double calculateFare(int zonesCrossed) {
        double base = super.calculateFare(zonesCrossed);
        return Math.round(base * (1 - STUDENT_DISCOUNT) * 100.0) / 100.0;
    }
}
