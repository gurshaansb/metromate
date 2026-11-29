package com.routeplanner.exceptions;

/** Thrown when the graph has no path between two stations (or they are the same). */
public class NoRouteException extends TransitException {
    public NoRouteException(String message) { super(message); }
}
