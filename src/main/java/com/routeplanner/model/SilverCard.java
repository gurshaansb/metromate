package com.routeplanner.model;

public class SilverCard extends Card {
    public SilverCard(String id, String holder, double balance, FareTable fares) {
        super(id, holder, balance, fares);
    }
    @Override public CardType getType() { return CardType.SILVER; }
    @Override protected String getFareClass() { return "SILVER"; }
}
