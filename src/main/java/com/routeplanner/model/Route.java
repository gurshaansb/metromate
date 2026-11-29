package com.routeplanner.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Result of a route search: a list of legs plus totals. */
public class Route {
    public static final int TRANSFER_MINUTES = 8;   // walk between platforms + average wait

    private final List<RouteLeg> legs;

    public Route(List<RouteLeg> legs) {
        if (legs.isEmpty()) throw new IllegalArgumentException("A route needs at least one leg");
        this.legs = List.copyOf(legs);
    }

    public List<RouteLeg> getLegs() { return Collections.unmodifiableList(legs); }
    public Station getOrigin() { return legs.get(0).getFrom(); }
    public Station getDestination() { return legs.get(legs.size() - 1).getTo(); }
    public int getTransfers() { return legs.size() - 1; }

    public int getTotalMinutes() {
        int ride = legs.stream().mapToInt(RouteLeg::getMinutes).sum();
        return ride + getTransfers() * TRANSFER_MINUTES;
    }

    /** Every station passed through, in order, without duplicates at transfers. */
    public List<Station> getAllStations() {
        List<Station> all = new ArrayList<>();
        for (RouteLeg leg : legs) {
            for (Station s : leg.getStops()) {
                if (all.isEmpty() || !all.get(all.size() - 1).equals(s)) all.add(s);
            }
        }
        return all;
    }

    /** Distinct fare zones touched by the journey. RTA prices by this count. */
    public Set<Integer> getZones() {
        Set<Integer> zones = new LinkedHashSet<>();
        for (Station s : getAllStations()) zones.add(s.getZone());
        return zones;
    }

    public int getZoneCount() { return getZones().size(); }
}
