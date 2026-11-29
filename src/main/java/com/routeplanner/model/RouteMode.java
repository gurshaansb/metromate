package com.routeplanner.model;

/**
 * Search preference. The transfer penalty is the extra "cost" Dijkstra adds
 * every time the path changes line.
 */
public enum RouteMode {
    FASTEST("Fastest", Route.TRANSFER_MINUTES),
    FEWEST_TRANSFERS("Fewest transfers", 1000);

    private final String label;
    private final int transferPenalty;

    RouteMode(String label, int transferPenalty) {
        this.label = label;
        this.transferPenalty = transferPenalty;
    }
    public int getTransferPenalty() { return transferPenalty; }
    @Override public String toString() { return label; }
}
