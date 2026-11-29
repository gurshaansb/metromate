package com.routeplanner;

import com.routeplanner.exceptions.InsufficientBalanceException;
import com.routeplanner.exceptions.InvalidAmountException;
import com.routeplanner.model.Card;
import com.routeplanner.model.FareTable;
import com.routeplanner.model.GoldCard;
import com.routeplanner.model.SilverCard;
import com.routeplanner.model.StudentCard;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CardTest {
    static FareTable fares() {
        FareTable t = new FareTable();
        t.put("SILVER", new FareTable.FareRow(3, 5, 7.5, 14.0));
        t.put("GOLD", new FareTable.FareRow(6, 10, 15, null));
        t.put("BLUE", new FareTable.FareRow(3, 5, 7.5, null));
        return t;
    }

    @Test void polymorphicFares() {
        Card[] cards = { new SilverCard("1", "a", 0, fares()), new GoldCard("2", "b", 0, fares()),
                         new StudentCard("3", "c", 0, fares()) };
        assertEquals(7.5, cards[0].calculateFare(3));
        assertEquals(15.0, cards[1].calculateFare(3));
        assertEquals(3.75, cards[2].calculateFare(3));
    }

    @Test void deductThrowsWhenBalanceLow() {
        Card c = new SilverCard("1", "a", 2, fares());
        assertThrows(InsufficientBalanceException.class, () -> c.deduct(3));
        assertEquals(2, c.getBalance());
    }

    @Test void topUpValidation() throws Exception {
        Card c = new SilverCard("1", "a", 0, fares());
        assertThrows(InvalidAmountException.class, () -> c.topUp(-5));
        c.topUp(20);
        assertEquals(20, c.getBalance());
    }

    @Test void dailyCapLimitsCharge() {
        Card silver = new SilverCard("1", "a", 50, fares());
        assertEquals(4.0, silver.chargeableFare(7.5, 10));   // only 4 left before AED 14 cap
        assertEquals(0.0, silver.chargeableFare(7.5, 14));
        Card gold = new GoldCard("2", "b", 50, fares());
        assertEquals(15.0, gold.chargeableFare(15, 100));    // no cap modelled
    }
}
