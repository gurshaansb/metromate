package com.routeplanner.model;

import java.util.Collections;
import java.util.List;

/** One continuous ride on a single line. */
public class RouteLeg {
    private final Line line;
    private final List<Station> stops;   // includes boarding and alighting station
    private final int minutes;
    private final String direction;      // e.g. "Expo 2020 or Life Pharmacy"

    public RouteLeg(Line line, List<Station> stops, int minutes, String direction) {
        this.line = line;
        this.stops = List.copyOf(stops);
        this.minutes = minutes;
        this.direction = direction;
    }

    public String getDirection() { return direction; }

    public Line getLine() { return line; }
    public List<Station> getStops() { return Collections.unmodifiableList(stops); }
    public Station getFrom() { return stops.get(0); }
    public Station getTo() { return stops.get(stops.size() - 1); }
    public int getStopCount() { return stops.size() - 1; }
    public int getMinutes() { return minutes; }

    @Override public String toString() {
        return String.format("%s --%s towards %s--> %s  (%d stop%s, ~%d min)",
                getFrom(), line.name(), direction, getTo(), getStopCount(), getStopCount() == 1 ? "" : "s", minutes);
    }
}
