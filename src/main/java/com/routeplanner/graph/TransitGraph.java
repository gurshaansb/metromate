package com.routeplanner.graph;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Weighted graph whose nodes are (station, line) pairs.
 *
 * Why pairs? Union on the Red Line and Union on the Green Line become two
 * nodes joined by a TRANSFER edge. Dijkstra then "sees" every line change
 * and can be penalised for it, which plain station-nodes cannot do.
 */
public class TransitGraph {

    public record Node(String stationId, String lineId) {}

    public record Edge(Node to, int minutes, boolean transfer) {}

    private final Map<Node, List<Edge>> adjacency = new HashMap<>();
    private final Map<String, List<Node>> nodesByStation = new HashMap<>();

    private Node node(String stationId, String lineId) {
        Node n = new Node(stationId, lineId);
        if (!adjacency.containsKey(n)) {
            adjacency.put(n, new ArrayList<>());
            nodesByStation.computeIfAbsent(stationId, k -> new ArrayList<>()).add(n);
        }
        return n;
    }

    /** Adds a two-way ride between consecutive stops on one line. */
    public void addRide(String fromStation, String toStation, String lineId, int minutes) {
        if (minutes <= 0) throw new IllegalArgumentException("Travel time must be positive");
        Node a = node(fromStation, lineId);
        Node b = node(toStation, lineId);
        adjacency.get(a).add(new Edge(b, minutes, false));
        adjacency.get(b).add(new Edge(a, minutes, false));
    }

    /** Call once after all rides are added: links every line at an interchange. */
    public void buildTransfers() {
        for (List<Node> nodes : nodesByStation.values()) {
            for (Node a : nodes)
                for (Node b : nodes)
                    if (!a.equals(b)) adjacency.get(a).add(new Edge(b, 0, true));
        }
    }

    public List<Edge> edgesFrom(Node n) {
        return adjacency.getOrDefault(n, Collections.emptyList());
    }

    public List<Node> nodesAt(String stationId) {
        return nodesByStation.getOrDefault(stationId, Collections.emptyList());
    }

    /** Ride time between two adjacent nodes on the same line. */
    public int rideMinutes(Node a, Node b) {
        for (Edge e : edgesFrom(a)) if (e.to().equals(b) && !e.transfer()) return e.minutes();
        throw new IllegalStateException("No ride edge " + a + " -> " + b);
    }

    public int nodeCount() { return adjacency.size(); }
}
