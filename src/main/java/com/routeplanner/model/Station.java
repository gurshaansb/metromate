package com.routeplanner.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Abstract base class for every stop in the network.
 * Subclasses: {@link MetroStation}, {@link BusStop}.
 */
public abstract class Station implements Comparable<Station> {
    private final String id;
    private final String name;
    private final List<String> aliases;
    private final double lat;
    private final double lng;
    private final int zone;
    private final Set<String> lineIds = new LinkedHashSet<>();
    private final Set<String> lineGroups = new LinkedHashSet<>();

    protected Station(String id, String name, List<String> aliases, double lat, double lng, int zone) {
        this.id = Objects.requireNonNull(id);
        this.name = Objects.requireNonNull(name);
        this.aliases = new ArrayList<>(aliases);
        this.lat = lat;
        this.lng = lng;
        this.zone = zone;
    }

    /** Short label of the station kind, e.g. "Metro" or "Bus". */
    public abstract String getTypeLabel();

    /** Rough time (minutes) to walk from entrance to platform/stop. */
    public abstract int getAccessMinutes();

    /** True if the query matches the id, name or any alias (case-insensitive). */
    public boolean matches(String query) {
        String q = query.trim().toLowerCase();
        if (id.equalsIgnoreCase(q) || name.toLowerCase().equals(q)) return true;
        for (String a : aliases) if (a.equalsIgnoreCase(q)) return true;
        return false;
    }

    /** Looser match used for search-as-you-type. */
    public boolean partiallyMatches(String query) {
        String q = query.trim().toLowerCase();
        if (name.toLowerCase().contains(q)) return true;
        for (String a : aliases) if (a.toLowerCase().contains(q)) return true;
        return false;
    }

    public void addLine(Line line) {
        lineIds.add(line.id());
        lineGroups.add(line.group());
    }

    /** True where two different physical lines meet (e.g. Union: Red + Green). */
    public boolean isInterchange() { return lineGroups.size() > 1; }

    public String getId() { return id; }
    public String getName() { return name; }
    public List<String> getAliases() { return Collections.unmodifiableList(aliases); }
    public double getLat() { return lat; }
    public double getLng() { return lng; }
    public int getZone() { return zone; }
    public Set<String> getLineIds() { return Collections.unmodifiableSet(lineIds); }

    @Override public int compareTo(Station o) { return name.compareToIgnoreCase(o.name); }
    @Override public boolean equals(Object o) { return o instanceof Station s && s.id.equals(id); }
    @Override public int hashCode() { return id.hashCode(); }
    @Override public String toString() { return name; }
}
