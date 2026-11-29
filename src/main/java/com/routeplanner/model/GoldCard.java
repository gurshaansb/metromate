package com.routeplanner.model;

/** Gold Class card: premium cabin, fares are double Silver (read from fares.csv). */
public class GoldCard extends Card {
    public GoldCard(String id, String holder, double balance, FareTable fares) {
        super(id, holder, balance, fares);
    }
    @Override public CardType getType() { return CardType.GOLD; }
    @Override protected String getFareClass() { return "GOLD"; }
}
