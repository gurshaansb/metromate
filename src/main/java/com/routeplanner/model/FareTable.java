package com.routeplanner.model;

import java.util.HashMap;
import java.util.Map;

/**
 * Fare rows loaded from fares.csv. Keyed by fare class (SILVER, GOLD, BLUE).
 * Each row: fare for 1 zone, 2 zones, 3+ zones, and an optional daily cap.
 */
public class FareTable {
    public record FareRow(double oneZone, double twoZones, double threePlus, Double dailyCap) {
        public double forZones(int zones) {
            if (zones <= 0) throw new IllegalArgumentException("Zones must be >= 1");
            if (zones == 1) return oneZone;
            if (zones == 2) return twoZones;
            return threePlus;
        }
    }

    private final Map<String, FareRow> rows = new HashMap<>();

    public void put(String fareClass, FareRow row) { rows.put(fareClass.toUpperCase(), row); }

    public FareRow get(String fareClass) {
        FareRow r = rows.get(fareClass.toUpperCase());
        if (r == null) throw new IllegalStateException("No fare row for " + fareClass + " in fares.csv");
        return r;
    }
}
