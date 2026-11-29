package com.routeplanner.model;

public enum CardType {
    SILVER("Silver"), GOLD("Gold"), STUDENT("Student (Blue)");

    private final String label;
    CardType(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
