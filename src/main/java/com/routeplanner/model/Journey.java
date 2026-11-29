package com.routeplanner.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** A planned route priced for a specific card type. */
public class Journey implements Exportable {
    private final Route route;
    private final RouteMode mode;
    private final CardType cardType;
    private final double fare;
    private final LocalDateTime plannedAt = LocalDateTime.now();

    public Journey(Route route, RouteMode mode, CardType cardType, double fare) {
        this.route = route;
        this.mode = mode;
        this.cardType = cardType;
        this.fare = fare;
    }

    public Route getRoute() { return route; }
    public RouteMode getMode() { return mode; }
    public CardType getCardType() { return cardType; }
    public double getFare() { return fare; }

    public String summary() {
        return String.format("~%d min | %d transfer%s | %d zone%s | AED %.2f (%s)",
                route.getTotalMinutes(), route.getTransfers(), route.getTransfers() == 1 ? "" : "s",
                route.getZoneCount(), route.getZoneCount() == 1 ? "" : "s", fare, cardType);
    }

    @Override
    public String toExportString() {
        StringBuilder sb = new StringBuilder();
        sb.append("DUBAI ROUTE PLANNER - TRIP SUMMARY\n");
        sb.append("Generated: ").append(plannedAt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))).append("\n");
        sb.append("From: ").append(route.getOrigin()).append("\n");
        sb.append("To:   ").append(route.getDestination()).append("\n");
        sb.append("Mode: ").append(mode).append("\n\n");
        int i = 1;
        for (RouteLeg leg : route.getLegs()) {
            sb.append(i++).append(". ").append(leg).append("\n");
            if (i <= route.getLegs().size())
                sb.append("   >> change at ").append(leg.getTo()).append("\n");
        }
        sb.append("\nZones: ").append(route.getZones()).append("\n");
        sb.append(summary()).append("\n");
        return sb.toString();
    }
}
