package com.routeplanner.graph;

import com.routeplanner.exceptions.NoRouteException;
import com.routeplanner.graph.TransitGraph.Edge;
import com.routeplanner.graph.TransitGraph.Node;
import com.routeplanner.model.Line;
import com.routeplanner.model.Route;
import com.routeplanner.model.RouteLeg;
import com.routeplanner.model.RouteMode;
import com.routeplanner.model.Station;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/** Dijkstra's shortest path over the (station, line) graph. */
public class RouteFinder implements Routable {

    private record QueueEntry(Node node, int cost) {}

    private final TransitGraph graph;
    private final Map<String, Station> stations;
    private final Map<String, Line> lines;
    private final Map<String, List<String>> lineStops;   // line id -> station ids in order

    public RouteFinder(TransitGraph graph, Map<String, Station> stations, Map<String, Line> lines,
                       Map<String, List<String>> lineStops) {
        this.graph = graph;
        this.stations = stations;
        this.lines = lines;
        this.lineStops = lineStops;
    }

    /**
     * End station(s) of the direction you ride. If another service of the same line
     * group also goes that way (shared Red Line trunk), both ends are listed.
     */
    private String direction(Line line, Station from, Station to) {
        java.util.TreeSet<String> ends = new java.util.TreeSet<>();   // sorted, stable output
        for (Line other : lines.values()) {
            if (!other.group().equals(line.group())) continue;
            List<String> order = lineStops.get(other.id());
            int i = order.indexOf(from.getId()), j = order.indexOf(to.getId());
            if (i < 0 || j < 0) continue;
            String end = j > i ? order.get(order.size() - 1) : order.get(0);
            ends.add(stations.get(end).getName());
        }
        return String.join(" or ", ends);
    }

    @Override
    public Route findRoute(Station from, Station to, RouteMode mode) throws NoRouteException {
        if (from.equals(to)) throw new NoRouteException("Start and destination are the same station");

        Map<Node, Integer> dist = new HashMap<>();
        Map<Node, Node> prev = new HashMap<>();
        PriorityQueue<QueueEntry> pq = new PriorityQueue<>((a, b) -> Integer.compare(a.cost(), b.cost()));

        // Multi-source start: you can board any line at the origin for free.
        for (Node start : graph.nodesAt(from.getId())) {
            dist.put(start, 0);
            pq.add(new QueueEntry(start, 0));
        }
        Set<Node> targets = new HashSet<>(graph.nodesAt(to.getId()));
        if (dist.isEmpty() || targets.isEmpty())
            throw new NoRouteException("Station is not connected to any line");

        Node reached = null;
        while (!pq.isEmpty()) {
            QueueEntry cur = pq.poll();
            // Skip stale queue entries (a shorter path to this node was already found).
            if (cur.cost() > dist.getOrDefault(cur.node(), Integer.MAX_VALUE)) continue;
            if (targets.contains(cur.node())) { reached = cur.node(); break; }

            for (Edge e : graph.edgesFrom(cur.node())) {
                int weight = e.transfer() ? mode.getTransferPenalty() : e.minutes();
                int next = cur.cost() + weight;
                if (next < dist.getOrDefault(e.to(), Integer.MAX_VALUE)) {
                    dist.put(e.to(), next);
                    prev.put(e.to(), cur.node());
                    pq.add(new QueueEntry(e.to(), next));
                }
            }
        }
        if (reached == null)
            throw new NoRouteException("No route between " + from + " and " + to);

        List<Node> path = new ArrayList<>();
        for (Node n = reached; n != null; n = prev.get(n)) path.add(n);
        Collections.reverse(path);
        return buildRoute(path);
    }

    /** Groups consecutive nodes on the same line into legs. */
    private Route buildRoute(List<Node> path) {
        List<RouteLeg> legs = new ArrayList<>();
        int i = 0;
        while (i < path.size()) {
            String lineId = path.get(i).lineId();
            List<Station> stops = new ArrayList<>();
            int minutes = 0;
            stops.add(stations.get(path.get(i).stationId()));
            int j = i + 1;
            while (j < path.size() && path.get(j).lineId().equals(lineId)) {
                minutes += graph.rideMinutes(path.get(j - 1), path.get(j));
                stops.add(stations.get(path.get(j).stationId()));
                j++;
            }
            if (stops.size() > 1) {
                Line line = lines.get(lineId);
                legs.add(new RouteLeg(line, stops, minutes,
                        direction(line, stops.get(0), stops.get(stops.size() - 1))));
            }
            i = j;   // next node is the same station on a new line (a transfer)
        }
        return new Route(legs);
    }
}
