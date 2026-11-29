package com.routeplanner.graph;

import com.routeplanner.exceptions.NoRouteException;
import com.routeplanner.model.Route;
import com.routeplanner.model.RouteMode;
import com.routeplanner.model.Station;

/** Any route-finding strategy (Dijkstra, BFS, A*...) can implement this. */
public interface Routable {
    Route findRoute(Station from, Station to, RouteMode mode) throws NoRouteException;
}
