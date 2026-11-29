package com.routeplanner.model;

/** Creates the right Card subclass for a CardType (simple factory). */
public final class CardFactory {
    private CardFactory() {}

    public static Card create(CardType type, String id, String holder, double balance, FareTable fares) {
        return switch (type) {
            case SILVER -> new SilverCard(id, holder, balance, fares);
            case GOLD -> new GoldCard(id, holder, balance, fares);
            case STUDENT -> new StudentCard(id, holder, balance, fares);
        };
    }
}
