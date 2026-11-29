package com.routeplanner;

import com.routeplanner.exceptions.TransitException;
import com.routeplanner.model.Card;
import com.routeplanner.model.CardType;
import com.routeplanner.model.Journey;
import com.routeplanner.model.RouteLeg;
import com.routeplanner.model.RouteMode;
import com.routeplanner.model.Station;
import com.routeplanner.model.TripRecord;
import com.routeplanner.service.PlannerService;

import java.util.List;
import java.util.Scanner;

/**
 * Terminal version of the planner. Handy for testing without the GUI.
 * Quick mode:  mvn -q compile exec:java -Dexec.args="'Al Qusais' 'Dubai Mall'"
 */
public class ConsoleApp {

    private final PlannerService service;
    private final Scanner in = new Scanner(System.in);

    public ConsoleApp(PlannerService service) { this.service = service; }

    public static void main(String[] args) {
        try {
            PlannerService service = AppContext.create();
            ConsoleApp app = new ConsoleApp(service);
            if (args.length >= 2) app.quickRoute(args[0], args[1]);
            else app.menu();
        } catch (TransitException e) {
            System.err.println("Startup failed: " + e.getMessage());
            System.exit(1);
        }
    }

    private void quickRoute(String from, String to) {
        Card card = service.getCards().stream()
                .filter(c -> c.getType() == CardType.SILVER).findFirst()
                .orElse(service.getCards().get(0));
        try {
            for (Journey j : service.compareModes(from, to, card)) {
                System.out.println("\n== " + j.getMode() + " ==");
                printJourney(j);
            }
        } catch (TransitException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private void menu() {
        while (true) {
            System.out.println("""

                ===== METROMATE: DUBAI METRO & BUS ROUTE PLANNER =====
                1. Plan a route
                2. Search stations
                3. My cards
                4. Top up a card
                5. Add a card
                6. Trip history
                0. Exit""");
            switch (prompt("Choose")) {
                case "1" -> planRoute();
                case "2" -> searchStations();
                case "3" -> listCards();
                case "4" -> topUp();
                case "5" -> addCard();
                case "6" -> history();
                case "0" -> { System.out.println("Bye!"); return; }
                default -> System.out.println("Invalid choice");
            }
        }
    }

    private void planRoute() {
        try {
            String from = prompt("From station");
            String to = prompt("To station");
            RouteMode mode = prompt("Mode (1 = fastest, 2 = fewest transfers)").equals("2")
                    ? RouteMode.FEWEST_TRANSFERS : RouteMode.FASTEST;
            Card card = chooseCard();
            Journey j = service.plan(from, to, mode, card);
            printJourney(j);
            if (prompt("Pay with " + card.getCardId() + "? (y/n)").equalsIgnoreCase("y")) {
                TripRecord t = service.payAndSave(j, card);
                System.out.printf("Charged AED %.2f. New balance AED %.2f%n", t.farePaid(), card.getBalance());
            }
            if (prompt("Export to text file? (y/n)").equalsIgnoreCase("y"))
                System.out.println("Saved to " + service.export(j).toAbsolutePath());
        } catch (TransitException e) {
            System.out.println("Error: " + e.getMessage());
        } catch (Exception e) {
            System.out.println("Unexpected error: " + e.getMessage());
        }
    }

    private void printJourney(Journey j) {
        List<RouteLeg> legs = j.getRoute().getLegs();
        for (int i = 0; i < legs.size(); i++) {
            System.out.println("  " + legs.get(i));
            if (i < legs.size() - 1) System.out.println("    >> change at " + legs.get(i).getTo());
        }
        System.out.println("  " + j.summary());
    }

    private void searchStations() {
        String q = prompt("Search");
        List<Station> found = service.getNetwork().search(q);
        if (found.isEmpty()) System.out.println("No matches");
        for (Station s : found)
            System.out.printf("  %-5s %-28s zone %d  %s%s%n", s.getId(), s.getName(), s.getZone(),
                    s.getTypeLabel(), s.isInterchange() ? "  [interchange]" : "");
    }

    private void listCards() {
        for (Card c : service.getCards()) System.out.println("  " + c);
    }

    private Card chooseCard() {
        List<Card> cards = service.getCards();
        for (int i = 0; i < cards.size(); i++) System.out.println("  " + (i + 1) + ". " + cards.get(i));
        while (true) {
            try {
                int idx = Integer.parseInt(prompt("Card number")) - 1;
                return cards.get(idx);
            } catch (NumberFormatException | IndexOutOfBoundsException e) {
                System.out.println("Pick a number from the list");
            }
        }
    }

    private void topUp() {
        Card card = chooseCard();
        try {
            service.topUp(card, Double.parseDouble(prompt("Amount (AED)")));
            System.out.println("Done: " + card);
        } catch (NumberFormatException e) {
            System.out.println("Not a number");
        } catch (TransitException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private void addCard() {
        try {
            String name = prompt("Holder name");
            String t = prompt("Type (1 = Silver, 2 = Gold, 3 = Student)");
            CardType type = switch (t) { case "2" -> CardType.GOLD; case "3" -> CardType.STUDENT; default -> CardType.SILVER; };
            double bal = Double.parseDouble(prompt("Initial balance"));
            System.out.println("Created: " + service.addCard(name, type, bal));
        } catch (NumberFormatException e) {
            System.out.println("Not a number");
        } catch (IllegalArgumentException | TransitException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private void history() {
        try {
            List<TripRecord> trips = service.history(null);
            if (trips.isEmpty()) System.out.println("No trips yet");
            for (TripRecord t : trips)
                System.out.printf("  %s  %s  %s -> %s  AED %.2f%n", t.travelledAt().toLocalDate(),
                        t.cardId(), t.fromStation(), t.toStation(), t.farePaid());
        } catch (TransitException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private String prompt(String label) {
        System.out.print(label + ": ");
        if (!in.hasNextLine()) {          // input closed (Ctrl+D): quit cleanly
            System.out.println();
            System.exit(0);
        }
        return in.nextLine().trim();
    }
}
