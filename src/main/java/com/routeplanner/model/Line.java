package com.routeplanner.model;

/**
 * One train/bus service, e.g. Red Line towards Expo 2020.
 * {@code group} ties services of the same physical line together (both Red Line
 * services have group RED), so changing between them is not counted as an interchange.
 */
public record Line(String id, String name, TransportMode mode, String colorHex, String group) {
    @Override public String toString() { return name; }
}
