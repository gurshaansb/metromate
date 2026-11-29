package com.routeplanner.exceptions;

/** Thrown when a station name / alias / code typed by the user does not exist. */
public class StationNotFoundException extends TransitException {
    public StationNotFoundException(String query) {
        super("No station found matching \"" + query + "\"");
    }
}
