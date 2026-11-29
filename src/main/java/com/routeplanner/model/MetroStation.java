package com.routeplanner.model;

import java.util.List;

public class MetroStation extends Station {
    public MetroStation(String id, String name, List<String> aliases, double lat, double lng, int zone) {
        super(id, name, aliases, lat, lng, zone);
    }

    @Override public String getTypeLabel() { return "Metro"; }

    /** Elevated/underground platforms take longer to reach than a kerbside bus stop. */
    @Override public int getAccessMinutes() { return isInterchange() ? 4 : 2; }
}
