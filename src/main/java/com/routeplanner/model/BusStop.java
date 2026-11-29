package com.routeplanner.model;

import java.util.List;

public class BusStop extends Station {
    public BusStop(String id, String name, List<String> aliases, double lat, double lng, int zone) {
        super(id, name, aliases, lat, lng, zone);
    }

    @Override public String getTypeLabel() { return "Bus"; }
    @Override public int getAccessMinutes() { return 1; }
}
