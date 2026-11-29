package com.routeplanner.service;

import com.routeplanner.data.DatabaseManager;
import com.routeplanner.data.TransitNetwork;
import com.routeplanner.exceptions.DataLoadException;
import com.routeplanner.exceptions.InsufficientBalanceException;
import com.routeplanner.exceptions.InvalidAmountException;
import com.routeplanner.exceptions.NoRouteException;
import com.routeplanner.exceptions.StationNotFoundException;
import com.routeplanner.model.Card;
import com.routeplanner.model.CardFactory;
import com.routeplanner.model.CardType;
import com.routeplanner.model.Journey;
import com.routeplanner.model.Route;
import com.routeplanner.model.RouteMode;
import com.routeplanner.model.Station;
import com.routeplanner.model.TripRecord;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The one class the UI talks to. Keeps the GUI and console free of business logic.
 */
public class PlannerService {

    private final TransitNetwork network;
    private final DatabaseManager db;
    private final List<Card> cards = new ArrayList<>();
    private final Path exportDir;
    private final Random random = new Random();

    public PlannerService(TransitNetwork network, DatabaseManager db, Path exportDir) throws DataLoadException {
        this.network = network;
        this.db = db;
        this.exportDir = exportDir;
        cards.addAll(db.loadCards(network.getFareTable()));
        if (cards.isEmpty()) seedDemoCards();
    }

    private void seedDemoCards() throws DataLoadException {
        addCard("Demo Traveller", CardType.SILVER, 50);
        addCard("Demo Student", CardType.STUDENT, 30);
        addCard("Demo Gold", CardType.GOLD, 100);
    }

    // ---------- planning ----------

    public Journey plan(String fromQuery, String toQuery, RouteMode mode, Card card)
            throws StationNotFoundException, NoRouteException {
        Station from = network.findStation(fromQuery);
        Station to = network.findStation(toQuery);
        return plan(from, to, mode, card);
    }

    public Journey plan(Station from, Station to, RouteMode mode, Card card) throws NoRouteException {
        Route route = network.getRouteFinder().findRoute(from, to, mode);
        double fare = card.calculateFare(route.getZoneCount());   // polymorphic call
        return new Journey(route, mode, card.getType(), fare);
    }

    /** Same trip in every mode, for side-by-side comparison. */
    public List<Journey> compareModes(String fromQuery, String toQuery, Card card)
            throws StationNotFoundException, NoRouteException {
        List<Journey> list = new ArrayList<>();
        for (RouteMode m : RouteMode.values()) list.add(plan(fromQuery, toQuery, m, card));
        return list;
    }

    // ---------- paying ----------

    /** Charges the card (respecting the daily cap) and stores the trip. Returns the stored trip. */
    public TripRecord payAndSave(Journey journey, Card card) throws InsufficientBalanceException, DataLoadException {
        if (journey.getCardType() != card.getType())
            throw new IllegalArgumentException("Journey was priced for a " + journey.getCardType() + " card");
        double spentToday = db.spentOn(card.getCardId(), LocalDate.now());
        double charge = card.chargeableFare(journey.getFare(), spentToday);
        card.deduct(charge);                       // may throw InsufficientBalanceException
        db.saveCard(card);
        Route r = journey.getRoute();
        TripRecord trip = new TripRecord(0, card.getCardId(), r.getOrigin().getName(), r.getDestination().getName(),
                r.getTotalMinutes(), r.getTransfers(), r.getZoneCount(), charge, LocalDateTime.now());
        db.insertTrip(trip);
        return trip;
    }

    public double spentToday(Card card) throws DataLoadException {
        return db.spentOn(card.getCardId(), LocalDate.now());
    }

    // ---------- cards ----------

    public Card addCard(String holder, CardType type, double initialBalance) throws DataLoadException {
        if (holder == null || holder.isBlank()) throw new IllegalArgumentException("Holder name is required");
        if (initialBalance < 0) throw new IllegalArgumentException("Initial balance cannot be negative");
        String id;
        do { id = String.format("NOL-%06d", random.nextInt(1_000_000)); }
        while (findCard(id) != null);
        Card card = CardFactory.create(type, id, holder.trim(), initialBalance, network.getFareTable());
        db.saveCard(card);
        cards.add(card);
        return card;
    }

    public void topUp(Card card, double amount) throws InvalidAmountException, DataLoadException {
        card.topUp(amount);
        db.saveCard(card);
    }

    public Card findCard(String id) {
        return cards.stream().filter(c -> c.getCardId().equalsIgnoreCase(id)).findFirst().orElse(null);
    }

    public List<Card> getCards() { return List.copyOf(cards); }

    // ---------- history & export ----------

    public List<TripRecord> history(Card cardOrNull) throws DataLoadException {
        return db.loadTrips(cardOrNull == null ? null : cardOrNull.getCardId());
    }

    public void clearHistory() throws DataLoadException { db.clearTrips(); }

    public Path export(Journey journey) throws IOException {
        String name = "trip_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".txt";
        return journey.exportTo(exportDir.resolve(name));
    }

    public TransitNetwork getNetwork() { return network; }
}
