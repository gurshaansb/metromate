package com.routeplanner.ui;

import com.routeplanner.data.TransitNetwork;
import com.routeplanner.model.Line;
import com.routeplanner.model.Route;
import com.routeplanner.model.RouteLeg;
import com.routeplanner.model.Station;
import com.routeplanner.model.TransportMode;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Draws every station at its real latitude/longitude and highlights the
 * current route. Left-click a station to set it as From, right-click for To.
 */
public class MapView extends Pane {

    private static final double PAD = 40;
    private static final double HIT_RADIUS = 10;

    private final Canvas canvas = new Canvas();
    private final TransitNetwork network;
    private final double minLat, maxLat, minLng, maxLng, cosLat;

    private Route route;
    private Station hovered;
    private double zoom = 1, panX = 0, panY = 0;      // view transform on top of the base projection
    private double dragX, dragY;
    private BiConsumer<Station, MouseButton> onStationClick = (s, b) -> {};

    public MapView(TransitNetwork network) {
        this.network = network;
        double a = 90, b = -90, c = 180, d = -180;
        for (Station s : network.getStations()) {
            a = Math.min(a, s.getLat()); b = Math.max(b, s.getLat());
            c = Math.min(c, s.getLng()); d = Math.max(d, s.getLng());
        }
        minLat = a; maxLat = b; minLng = c; maxLng = d;
        cosLat = Math.cos(Math.toRadians((minLat + maxLat) / 2));

        getChildren().add(canvas);
        getStyleClass().add("map-view");

        canvas.setOnMouseMoved(e -> {
            Station s = stationAt(e.getX(), e.getY());
            if (s != hovered) { hovered = s; redraw(); }
            setCursor(s == null ? javafx.scene.Cursor.DEFAULT : javafx.scene.Cursor.HAND);
        });
        canvas.setOnMouseClicked(e -> {
            if (!e.isStillSincePress()) return;             // it was a drag, not a click
            Station s = stationAt(e.getX(), e.getY());
            if (s != null) onStationClick.accept(s, e.getButton());
            else if (e.getClickCount() == 2) resetView();
        });
        canvas.setOnMousePressed(e -> { dragX = e.getX(); dragY = e.getY(); });
        canvas.setOnMouseDragged(e -> {
            panX += e.getX() - dragX;
            panY += e.getY() - dragY;
            dragX = e.getX();
            dragY = e.getY();
            redraw();
        });
        canvas.setOnScroll(e -> {
            double factor = e.getDeltaY() > 0 ? 1.15 : 1 / 1.15;
            zoomAt(e.getX(), e.getY(), factor);
        });
    }

    public void setOnStationClick(BiConsumer<Station, MouseButton> handler) { this.onStationClick = handler; }

    public void setRoute(Route route) {
        this.route = route;
        if (route == null) resetView(); else fitTo(route.getAllStations());
    }

    /** Scroll-wheel zoom keeping the point under the mouse fixed. */
    private void zoomAt(double mx, double my, double factor) {
        double newZoom = Math.max(1, Math.min(12, zoom * factor));
        double f = newZoom / zoom;
        panX = mx - (mx - panX) * f;
        panY = my - (my - panY) * f;
        zoom = newZoom;
        redraw();
    }

    public void resetView() {
        zoom = 1; panX = 0; panY = 0;
        redraw();
    }

    /** Zooms so the given stations fill most of the view. */
    private void fitTo(List<Station> stations) {
        if (getWidth() < 50 || getHeight() < 50 || stations.isEmpty()) { resetView(); return; }
        double x0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, y0 = Double.MAX_VALUE, y1 = -Double.MAX_VALUE;
        for (Station s : stations) {
            x0 = Math.min(x0, baseX(s)); x1 = Math.max(x1, baseX(s));
            y0 = Math.min(y0, baseY(s)); y1 = Math.max(y1, baseY(s));
        }
        double bw = Math.max(x1 - x0, 60), bh = Math.max(y1 - y0, 60);
        zoom = Math.max(1, Math.min(6, Math.min(getWidth() / bw, getHeight() / bh) * 0.7));
        panX = getWidth() / 2 - (x0 + x1) / 2 * zoom;
        panY = getHeight() / 2 - (y0 + y1) / 2 * zoom;
        redraw();
    }

    @Override
    protected void layoutChildren() {
        super.layoutChildren();
        canvas.setWidth(getWidth());
        canvas.setHeight(getHeight());
        redraw();
    }

    // ----- projection -----

    private double scale() {
        double w = Math.max(1, getWidth() - 2 * PAD), h = Math.max(1, getHeight() - 2 * PAD);
        return Math.min(w / ((maxLng - minLng) * cosLat), h / (maxLat - minLat));
    }

    private double x(Station s) { return baseX(s) * zoom + panX; }
    private double y(Station s) { return baseY(s) * zoom + panY; }

    private double baseX(Station s) {
        double sc = scale();
        double used = (maxLng - minLng) * cosLat * sc;
        return PAD + (getWidth() - 2 * PAD - used) / 2 + (s.getLng() - minLng) * cosLat * sc;
    }

    private double baseY(Station s) {
        double sc = scale();
        double used = (maxLat - minLat) * sc;
        return PAD + (getHeight() - 2 * PAD - used) / 2 + (maxLat - s.getLat()) * sc;
    }

    private Station stationAt(double px, double py) {
        Station best = null;
        double bestD = HIT_RADIUS * HIT_RADIUS;
        for (Station s : network.getStations()) {
            double dx = x(s) - px, dy = y(s) - py, d = dx * dx + dy * dy;
            if (d <= bestD) { bestD = d; best = s; }
        }
        return best;
    }

    // ----- drawing -----

    private void redraw() {
        GraphicsContext g = canvas.getGraphicsContext2D();
        double w = getWidth(), h = getHeight();
        g.setFill(Color.web("#F4F2ED"));
        g.fillRect(0, 0, w, h);
        if (w < 50 || h < 50) return;
        g.setStroke(Color.web("#EAE6DE"));
        g.setLineWidth(1);
        for (double gx = 0; gx < w; gx += 40) g.strokeLine(gx, 0, gx, h);
        for (double gy = 0; gy < h; gy += 40) g.strokeLine(0, gy, w, gy);

        boolean hasRoute = route != null;
        Set<Station> onRoute = hasRoute ? new HashSet<>(route.getAllStations()) : Set.of();

        // network lines (faded when a route is shown)
        for (TransitNetwork.Connection c : network.getConnections()) {
            Color col = Color.web(c.line().colorHex());
            g.setStroke(hasRoute ? col.deriveColor(0, 0.5, 1.1, 0.35) : col);
            g.setLineWidth(4);
            g.setLineDashes(c.line().mode() == TransportMode.BUS ? new double[]{8, 6} : null);
            g.strokeLine(x(c.from()), y(c.from()), x(c.to()), y(c.to()));
        }
        g.setLineDashes((double[]) null);

        // highlighted route
        if (hasRoute) {
            g.setLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
            for (RouteLeg leg : route.getLegs()) {            // soft glow
                g.setStroke(Color.web(leg.getLine().colorHex()).deriveColor(0, 1, 1, 0.22));
                g.setLineWidth(20);
                List<Station> st = leg.getStops();
                for (int i = 1; i < st.size(); i++)
                    g.strokeLine(x(st.get(i - 1)), y(st.get(i - 1)), x(st.get(i)), y(st.get(i)));
            }
            for (RouteLeg leg : route.getLegs()) {
                Color col = Color.web(leg.getLine().colorHex());
                g.setStroke(col);
                g.setLineWidth(9);
                List<Station> st = leg.getStops();
                for (int i = 1; i < st.size(); i++)
                    g.strokeLine(x(st.get(i - 1)), y(st.get(i - 1)), x(st.get(i)), y(st.get(i)));
            }
        }

        // stations
        for (Station s : network.getStations()) {
            boolean big = s.isInterchange();
            double r = big ? 7 : 4.5;
            boolean faded = hasRoute && !onRoute.contains(s);
            g.setFill(Color.WHITE);
            g.fillOval(x(s) - r, y(s) - r, 2 * r, 2 * r);
            Color stroke = big ? Color.web("#16181D") : Color.web(lineColor(s));
            g.setStroke(faded ? stroke.deriveColor(0, 1, 1, 0.35) : stroke);
            g.setLineWidth(big ? 2.5 : 2);
            g.strokeOval(x(s) - r, y(s) - r, 2 * r, 2 * r);
        }

        // labels: interchanges, line ends, route stations, hovered station
        g.setTextBaseline(VPos.CENTER);
        g.setTextAlign(TextAlignment.LEFT);
        // Draw the most important labels first and skip any that would overlap one already drawn.
        java.util.List<double[]> placed = new java.util.ArrayList<>();
        java.util.List<Station> order = new java.util.ArrayList<>(network.getStations());
        order.sort(java.util.Comparator.comparingInt(st -> labelPriority(st, onRoute)));
        for (Station s : order) {
            boolean label = s.isInterchange() || onRoute.contains(s) || s == hovered || isTerminal(s)
                    || (zoom >= 2.5 && !hasRoute);
            if (!label) continue;
            boolean strong = onRoute.contains(s) || s == hovered;
            g.setFont(Font.font(strong ? "Inter SemiBold" : "Inter", strong ? 12 : 10.5));
            String text = s.getName() + (s == hovered ? "  (zone " + s.getZone() + ")" : "");
            double tx = x(s) + 10, ty = y(s) - 10;
            if (tx > w || ty < 0 || ty > h || tx < -200) continue;   // off-screen
            double tw = text.length() * (strong ? 7.2 : 6.2);
            double[] box = {tx - 2, ty - 8, tx + tw + 2, ty + 8};
            boolean overlaps = placed.stream().anyMatch(b -> box[0] < b[2] && box[2] > b[0] && box[1] < b[3] && box[3] > b[1]);
            boolean mustShow = s == hovered || (hasRoute && (s.equals(route.getOrigin()) || s.equals(route.getDestination())));
            if (overlaps && !mustShow) continue;
            placed.add(box);
            g.setStroke(Color.color(1, 1, 1, 0.9));
            g.setLineWidth(4);
            g.setLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
            g.strokeText(text, tx, ty);
            g.setFill(Color.web(hasRoute && !strong ? "#A39E94" : "#16181D"));
            g.fillText(text, tx, ty);
        }

        // origin / destination markers on top of everything
        if (hasRoute) {
            marker(g, route.getOrigin(), Color.web("#0F766E"), "A");
            marker(g, route.getDestination(), Color.web("#16181D"), "B");
        }

        drawLegend(g);
        g.setFill(Color.web("#8A857B"));
        g.setFont(Font.font("Inter", 11));
        g.setTextAlign(TextAlignment.RIGHT);
        g.fillText("Scroll = zoom · drag = move · double-click = reset · left-click = From · right-click = To",
                w - 12, h - 14);
    }

    /** Lower number = label drawn first (wins when labels collide). */
    private int labelPriority(Station s, Set<Station> onRoute) {
        if (s == hovered) return 0;
        if (route != null && (s.equals(route.getOrigin()) || s.equals(route.getDestination()))) return 1;
        if (s.isInterchange()) return 2;
        if (onRoute.contains(s)) return 3;
        return 4;
    }

    private void marker(GraphicsContext g, Station s, Color c, String letter) {
        double r = 11;
        g.setFill(c);
        g.fillOval(x(s) - r, y(s) - r, 2 * r, 2 * r);
        g.setFill(Color.WHITE);
        g.setFont(Font.font("Inter", FontWeight.BOLD, 12));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.fillText(letter, x(s), y(s));
    }

    private void drawLegend(GraphicsContext g) {
        double lx = 16, ly = 16;
        java.util.LinkedHashMap<String, Line> legend = new java.util.LinkedHashMap<>();
        for (Line l : network.getLines().values()) legend.putIfAbsent(l.name(), l);
        int n = legend.size();
        g.setFill(Color.color(0.09, 0.09, 0.11, 0.07));
        g.fillRoundRect(lx + 1, ly + 3, 190, 32 + n * 20, 14, 14);
        g.setFill(Color.WHITE);
        g.fillRoundRect(lx, ly, 190, 30 + n * 20, 14, 14);
        g.setFill(Color.web("#16181D"));
        g.setTextAlign(TextAlignment.LEFT);
        g.setTextBaseline(VPos.CENTER);
        g.setFont(Font.font("Inter", FontWeight.BOLD, 12));
        g.fillText("Lines", lx + 12, ly + 14);
        g.setFont(Font.font("Inter", 11));
        int i = 0;
        for (Line l : legend.values()) {
            double yy = ly + 34 + i * 20;
            g.setStroke(Color.web(l.colorHex()));
            g.setLineWidth(5);
            g.setLineDashes(l.mode() == TransportMode.BUS ? new double[]{6, 4} : null);
            g.strokeLine(lx + 12, yy, lx + 40, yy);
            g.setLineDashes((double[]) null);
            g.setFill(Color.web("#16181D"));
            g.fillText(l.name(), lx + 48, yy);
            i++;
        }
    }

    private String lineColor(Station s) {
        for (String id : s.getLineIds()) {
            Line l = network.getLines().get(id);
            if (l != null) return l.colorHex();
        }
        return "#555";
    }

    private boolean isTerminal(Station s) {
        long degree = network.getConnections().stream()
                .filter(c -> c.from().equals(s) || c.to().equals(s)).count();
        return degree == 1;
    }
}
