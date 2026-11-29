package com.routeplanner.model;

import java.time.LocalDateTime;

/** A trip row stored in the database. */
public record TripRecord(long id, String cardId, String fromStation, String toStation,
                         int minutes, int transfers, int zones, double farePaid,
                         LocalDateTime travelledAt) {}
