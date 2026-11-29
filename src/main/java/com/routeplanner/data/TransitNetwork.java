package com.routeplanner.data;

import com.routeplanner.exceptions.DataLoadException;
import com.routeplanner.exceptions.StationNotFoundException;
import com.routeplanner.graph.Routable;
import com.routeplanner.graph.RouteFinder;
import com.routeplanner.graph.TransitGraph;
import com.routeplanner.model.BusStop;
import com.routeplanner.model.FareTable;
import com.routeplanner.model.Line;
import com.routeplanner.model.MetroStation;
import com.routeplanner.model.Station;
import com.routeplanner.model.TransportMode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Holds every station, line and fare, plus the graph built from them. */
public class TransitNetwork {

    public record Connection(Station from, Station to, Line line) {}

    private final Map<String, Station> stations = new LinkedHashMap<>();
    private final Map<String, Line> lines = new LinkedHashMap<>();
    private final List<Connection> connections = new ArrayList<>();
    private final Map<String, List<String>> lineStops = new LinkedHashMap<>();
    private final TransitGraph graph = new TransitGraph();
    private final FareTable fareTable = new FareTable();
    private Routable routeFinder;   // any Routable strategy; Dijkstra (RouteFinder) by default

    public static TransitNetwork load(CsvLoader loader) throws DataLoadException {
        TransitNetwork n = new TransitNetwork();
        n.loadLines(loader);
        n.loadStations(loader);
        n.loadConnections(loader);
        n.loadFares(loader);
        n.graph.buildTransfers();
        n.routeFinder = new RouteFinder(n.graph, n.stations, n.lines, n.lineStops);
        return n;
    }

    private void loadLines(CsvLoader loader) throws DataLoadException {
        for (CsvLoader.Row r : loader.read("lines.csv")) {
            TransportMode mode;
            try { mode = TransportMode.valueOf(r.get("mode")); }
            catch (IllegalArgumentException e) { throw new DataLoadException("Unknown mode in lines.csv: " + r.get("mode")); }
            lines.put(r.get("id"), new Line(r.get("id"), r.get("name"), mode, r.get("color"), r.get("group")));
        }
    }

    private void loadStations(CsvLoader loader) throws DataLoadException {
        for (CsvLoader.Row r : loader.read("stations.csv")) {
            String id = r.get("id");
            List<String> aliases = r.get("aliases").isEmpty()
                    ? List.of() : Arrays.asList(r.get("aliases").split(";"));
            Station s = switch (r.get("type")) {
                case "METRO" -> new MetroStation(id, r.get("name"), aliases, r.getDouble("lat"), r.getDouble("lng"), r.getInt("zone"));
                case "BUS" -> new BusStop(id, r.get("name"), aliases, r.getDouble("lat"), r.getDouble("lng"), r.getInt("zone"));
                default -> throw new DataLoadException("Unknown station type for " + id + ": " + r.get("type"));
            };
            if (stations.put(id, s) != null) throw new DataLoadException("Duplicate station id " + id);
        }
    }

    private void loadConnections(CsvLoader loader) throws DataLoadException {
        for (CsvLoader.Row r : loader.read("connections.csv")) {
            Station a = stations.get(r.get("from"));
            Station b = stations.get(r.get("to"));
            Line line = lines.get(r.get("line"));
            if (a == null || b == null || line == null)
                throw new DataLoadException("connections.csv refers to unknown station/line: "
                        + r.get("from") + "," + r.get("to") + "," + r.get("line"));
            graph.addRide(a.getId(), b.getId(), line.id(), r.getInt("minutes"));
            a.addLine(line);
            b.addLine(line);
            // connections.csv lists each line in order, so this rebuilds the stop sequence
            List<String> order = lineStops.computeIfAbsent(line.id(), k -> new ArrayList<>());
            if (order.isEmpty()) order.add(a.getId());
            if (!order.get(order.size() - 1).equals(a.getId()))
                throw new DataLoadException("connections.csv: line " + line.id() + " is not listed in stop order at " + a.getId());
            order.add(b.getId());
            connections.add(new Connection(a, b, line));
        }
    }

    private void loadFares(CsvLoader loader) throws DataLoadException {
        for (CsvLoader.Row r : loader.read("fares.csv")) {
            fareTable.put(r.get("card_type"), new FareTable.FareRow(
                    r.getDouble("one_zone"), r.getDouble("two_zones"),
                    r.getDouble("three_plus_zones"), r.getOptionalDouble("daily_cap")));
        }
    }

    /** Exact match on name / alias / code first, then a unique partial match. */
    public Station findStation(String query) throws StationNotFoundException {
        if (query == null || query.isBlank()) throw new StationNotFoundException("(empty)");
        for (Station s : stations.values()) if (s.matches(query)) return s;
        List<Station> partial = stations.values().stream().filter(s -> s.partiallyMatches(query)).toList();
        if (partial.size() == 1) return partial.get(0);
        throw new StationNotFoundException(query);
    }

    public List<Station> search(String query) {
        return stations.values().stream().filter(s -> s.partiallyMatches(query)).sorted().toList();
    }

    /** Nearest station to a coordinate (equirectangular approximation is fine at city scale). */
    public Station nearestStation(double lat, double lng) {
        return stations.values().stream().min(Comparator.comparingDouble(s -> {
            double dx = (s.getLng() - lng) * Math.cos(Math.toRadians(lat));
            double dy = s.getLat() - lat;
            return dx * dx + dy * dy;
        })).orElseThrow();
    }

    public List<Station> getStationsSorted() { return stations.values().stream().sorted().toList(); }
    public Collection<Station> getStations() { return stations.values(); }
    public Map<String, Line> getLines() { return lines; }
    public List<Connection> getConnections() { return connections; }
    public FareTable getFareTable() { return fareTable; }
    public Routable getRouteFinder() { return routeFinder; }
    public TransitGraph getGraph() { return graph; }
}
