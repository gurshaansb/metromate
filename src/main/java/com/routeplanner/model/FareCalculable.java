package com.routeplanner.model;

/** Anything that can price a journey from the number of zones it touches. */
public interface FareCalculable {
    double calculateFare(int zonesCrossed);
}
