package com.routeplanner.ui;

import com.routeplanner.exceptions.TransitException;
import com.routeplanner.model.Card;
import com.routeplanner.model.Journey;
import com.routeplanner.model.Route;
import com.routeplanner.model.RouteLeg;
import com.routeplanner.model.RouteMode;
import com.routeplanner.model.Station;
import com.routeplanner.model.TripRecord;
import com.routeplanner.service.PlannerService;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import javafx.concurrent.Task;
import javafx.scene.control.ProgressIndicator;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Main screen: inputs and results on the left, live map on the right. */
public class PlannerView extends BorderPane {

    private final PlannerService service;
    private final Runnable onDataChanged;
    private final MapView map;

    private final ComboBox<String> fromBox = new ComboBox<>();
    private final ComboBox<String> toBox = new ComboBox<>();
    private final ComboBox<Card> cardBox;
    private final ToggleGroup modeGroup = new ToggleGroup();
    private final VBox resultBox = new VBox(10);
    private final Button payBtn = new Button("Pay & Save Trip");
    private final Button exportBtn = new Button("Export .txt");

    private final ProgressIndicator spinner = new ProgressIndicator();
    private Button findBtn;
    private Button compareBtn;

    /**
     * Route searches run on this background thread so the window never freezes.
     * Daemon thread: it does not keep the app alive after the window closes.
     */
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "route-search-worker");
        t.setDaemon(true);
        return t;
    });

    private Journey current;

    public PlannerView(PlannerService service, ObservableList<Card> cards, Runnable onDataChanged) {
        this.service = service;
        this.onDataChanged = onDataChanged;
        this.map = new MapView(service.getNetwork());
        this.cardBox = new ComboBox<>(cards);

        ObservableList<String> names = FXCollections.observableArrayList(
                service.getNetwork().getStationsSorted().stream().map(Station::getName).toList());
        for (ComboBox<String> box : List.of(fromBox, toBox)) {
            box.setItems(names);
            box.setEditable(true);
            box.setMaxWidth(Double.MAX_VALUE);
            box.setVisibleRowCount(15);
        }
        fromBox.setPromptText("From (name, old name or code, e.g. GGICO)");
        toBox.setPromptText("To");

        cardBox.setMaxWidth(Double.MAX_VALUE);
        cards.stream().filter(c -> c.getType() == com.routeplanner.model.CardType.SILVER).findFirst()
                .ifPresentOrElse(c -> cardBox.getSelectionModel().select(c),
                        () -> { if (!cards.isEmpty()) cardBox.getSelectionModel().select(0); });

        RadioButton fastest = new RadioButton(RouteMode.FASTEST.toString());
        fastest.setUserData(RouteMode.FASTEST);
        fastest.setToggleGroup(modeGroup);
        fastest.setSelected(true);
        RadioButton fewest = new RadioButton(RouteMode.FEWEST_TRANSFERS.toString());
        fewest.setUserData(RouteMode.FEWEST_TRANSFERS);
        fewest.setToggleGroup(modeGroup);

        Button swap = new Button("⇅  Swap");
        swap.setOnAction(e -> {
            String f = fromBox.getEditor().getText();
            fromBox.getEditor().setText(toBox.getEditor().getText());
            toBox.getEditor().setText(f);
        });

        findBtn = new Button("Find Route");
        findBtn.setDefaultButton(true);
        findBtn.getStyleClass().add("primary");
        findBtn.setMaxWidth(Double.MAX_VALUE);
        findBtn.setOnAction(e -> findRoute());

        compareBtn = new Button("Compare modes");
        spinner.setPrefSize(22, 22);
        spinner.setVisible(false);
        compareBtn.setOnAction(e -> compare());

        payBtn.setDisable(true);
        exportBtn.setDisable(true);
        payBtn.setOnAction(e -> pay());
        exportBtn.setOnAction(e -> export());

        HBox.setHgrow(findBtn, Priority.ALWAYS);
        Label title = new Label("Where to?");
        title.getStyleClass().add("title");

        swap.getStyleClass().add("ghost");
        Region toSpacer = new Region();
        HBox.setHgrow(toSpacer, Priority.ALWAYS);
        HBox toRow = new HBox(fieldLabel("TO"), toSpacer, swap);
        toRow.setAlignment(Pos.BOTTOM_LEFT);

        // Card dropdown shows a short label instead of the long toString()
        cardBox.setCellFactory(lv -> new javafx.scene.control.ListCell<>() {
            @Override protected void updateItem(Card c, boolean empty) {
                super.updateItem(c, empty);
                setText(empty || c == null ? null : shortCard(c));
            }
        });
        cardBox.setButtonCell(cardBox.getCellFactory().call(null));

        VBox form = new VBox(6,
                title,
                fieldLabel("FROM"), fromBox,
                toRow, toBox,
                fieldLabel("NOL CARD"), cardBox,
                fieldLabel("PREFERENCE"), new HBox(18, fastest, fewest),
                new HBox(8, findBtn, compareBtn, spinner),
                new Separator());
        VBox.setMargin(findBtn.getParent(), new Insets(8, 0, 0, 0));

        resultBox.getChildren().add(emptyState());
        ScrollPane scroll = new ScrollPane(resultBox);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("results");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        HBox actions = new HBox(8, payBtn, exportBtn);
        VBox left = new VBox(10, form, scroll, actions);
        left.setPadding(new Insets(16));
        left.setPrefWidth(420);
        left.setMinWidth(380);
        left.getStyleClass().add("side-panel");

        map.setOnStationClick((station, button) -> {
            if (button == MouseButton.PRIMARY) fromBox.getEditor().setText(station.getName());
            else if (button == MouseButton.SECONDARY) toBox.getEditor().setText(station.getName());
            if (!fromBox.getEditor().getText().isBlank() && !toBox.getEditor().getText().isBlank()) findRoute();
        });

        setLeft(left);
        setCenter(new StackPane(map));
    }

    private RouteMode selectedMode() {
        return (RouteMode) modeGroup.getSelectedToggle().getUserData();
    }

    private Card selectedCard() {
        Card c = cardBox.getSelectionModel().getSelectedItem();
        if (c == null) throw new IllegalStateException("Add a Nol card first (My Nol Cards tab)");
        return c;
    }

    /** Shows/hides the spinner and blocks double-clicks while a search runs. */
    private void setBusy(boolean busy) {
        spinner.setVisible(busy);
        findBtn.setDisable(busy);
        compareBtn.setDisable(busy);
    }

    /**
     * Reads the inputs on the JavaFX thread, runs Dijkstra on the worker thread,
     * then updates the UI back on the JavaFX thread (setOnSucceeded / setOnFailed
     * are always called on the JavaFX Application Thread).
     */
    private void findRoute() {
        String from = fromBox.getEditor().getText();
        String to = toBox.getEditor().getText();
        RouteMode mode = selectedMode();
        Card card;
        try { card = selectedCard(); }
        catch (IllegalStateException e) { Dialogs.error("Cannot plan route", e.getMessage()); return; }

        Task<Journey> task = new Task<>() {
            @Override protected Journey call() throws Exception {
                return service.plan(from, to, mode, card);       // background thread
            }
        };
        task.setOnSucceeded(e -> {
            setBusy(false);
            current = task.getValue();
            showJourney(current);
            map.setRoute(current.getRoute());
            payBtn.setDisable(false);
            exportBtn.setDisable(false);
        });
        task.setOnFailed(e -> {
            setBusy(false);
            current = null;
            map.setRoute(null);
            payBtn.setDisable(true);
            exportBtn.setDisable(true);
            Dialogs.error("Cannot plan route", task.getException().getMessage());
        });
        setBusy(true);
        WORKER.submit(task);
    }

    private void compare() {
        String from = fromBox.getEditor().getText();
        String to = toBox.getEditor().getText();
        Card card;
        try { card = selectedCard(); }
        catch (IllegalStateException e) { Dialogs.error("Cannot compare", e.getMessage()); return; }

        Task<String> task = new Task<>() {
            @Override protected String call() throws Exception {
                StringBuilder sb = new StringBuilder();
                for (Journey j : service.compareModes(from, to, card)) {
                    sb.append(j.getMode()).append(":\n");
                    for (RouteLeg leg : j.getRoute().getLegs()) sb.append("   ").append(leg).append("\n");
                    sb.append("   ").append(j.summary()).append("\n\n");
                }
                return sb.toString().trim();
            }
        };
        task.setOnSucceeded(e -> { setBusy(false); Dialogs.info("Route comparison", task.getValue()); });
        task.setOnFailed(e -> { setBusy(false); Dialogs.error("Cannot compare", task.getException().getMessage()); });
        setBusy(true);
        WORKER.submit(task);
    }

    private void pay() {
        if (current == null) return;
        Card card = selectedCard();
        try {
            // Re-price in case the card selection changed after planning.
            Route r = current.getRoute();
            current = service.plan(r.getOrigin(), r.getDestination(), current.getMode(), card);
            TripRecord t = service.payAndSave(current, card);
            String capNote = t.farePaid() < current.getFare()
                    ? String.format("%nDaily cap applied (full fare AED %.2f).", current.getFare()) : "";
            Dialogs.info("Payment successful", String.format("Charged AED %.2f to %s.%nNew balance: AED %.2f%s",
                    t.farePaid(), card.getCardId(), card.getBalance(), capNote));
            onDataChanged.run();
            cardBox.getSelectionModel().select(service.findCard(card.getCardId()));
            cardBox.setButtonCell(cardBox.getCellFactory().call(null));   // refresh shown balance
            showJourney(current);
        } catch (TransitException e) {
            Dialogs.error("Payment failed", e.getMessage());
        }
    }

    private void export() {
        if (current == null) return;
        try {
            Path p = service.export(current);
            Dialogs.info("Exported", "Trip summary saved to:\n" + p.toAbsolutePath());
        } catch (Exception e) {
            Dialogs.error("Export failed", e.getMessage());
        }
    }

    // ----- result rendering -----

    private static String shortCard(Card c) {
        return String.format("%s  ·  %s  ·  AED %.2f", c.getType(), c.getHolderName(), c.getBalance());
    }

    private static Label fieldLabel(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("field-label");
        VBox.setMargin(l, new Insets(6, 0, 0, 0));
        return l;
    }

    private VBox emptyState() {
        Label head = new Label("Plan your first trip");
        head.getStyleClass().add("subtitle");
        Label body = new Label("Type two stations above (old names like GGICO or UAE Exchange work too), "
                + "or click the map: left-click sets From, right-click sets To.");
        body.setWrapText(true);
        body.getStyleClass().add("muted");
        VBox box = new VBox(6, head, body);
        box.getStyleClass().add("empty-state");
        return box;
    }

    private void showJourney(Journey j) {
        resultBox.getChildren().clear();
        Route route = j.getRoute();
        List<RouteLeg> legs = route.getLegs();

        Label header = new Label(route.getOrigin() + "  →  " + route.getDestination());
        header.getStyleClass().add("route-header");
        header.setWrapText(true);
        resultBox.getChildren().add(header);

        // 2 x 2 summary tiles
        javafx.scene.layout.GridPane tiles = new javafx.scene.layout.GridPane();
        tiles.setHgap(8);
        tiles.setVgap(8);
        tiles.add(tile("TIME", "~" + route.getTotalMinutes() + " min", false), 0, 0);
        tiles.add(tile("FARE", String.format("AED %.2f", j.getFare()), true), 1, 0);
        tiles.add(tile("TRANSFERS", String.valueOf(route.getTransfers()), false), 0, 1);
        tiles.add(tile("ZONES", String.valueOf(route.getZoneCount()), false), 1, 1);
        javafx.scene.layout.ColumnConstraints half = new javafx.scene.layout.ColumnConstraints();
        half.setPercentWidth(50);
        tiles.getColumnConstraints().addAll(half, half);
        resultBox.getChildren().add(tiles);

        for (int i = 0; i < legs.size(); i++) {
            resultBox.getChildren().add(legCard(legs.get(i)));
            if (i < legs.size() - 1) {
                Label change = new Label("⇄  Change at " + legs.get(i).getTo()
                        + "  ·  ~" + Route.TRANSFER_MINUTES + " min");
                change.getStyleClass().add("transfer");
                change.setMaxWidth(Double.MAX_VALUE);
                resultBox.getChildren().add(change);
            }
        }

        Card card = cardBox.getSelectionModel().getSelectedItem();
        if (card != null) {
            String text = String.format("%s fare · card balance AED %.2f", j.getCardType(), card.getBalance());
            try {
                if (card.getDailyCap() != null)
                    text += String.format(" · today AED %.2f of %.2f cap", service.spentToday(card), card.getDailyCap());
            } catch (TransitException ignored) { }
            Label info = new Label(text);
            info.setWrapText(true);
            info.getStyleClass().add("muted");
            resultBox.getChildren().add(info);
        }
    }

    private VBox tile(String label, String value, boolean fare) {
        Label l = new Label(label);
        l.getStyleClass().add("tile-label");
        Label v = new Label(value);
        v.getStyleClass().add("tile-value");
        VBox box = new VBox(2, l, v);
        box.getStyleClass().add("tile");
        if (fare) box.getStyleClass().add("fare");
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    private HBox legCard(RouteLeg leg) {
        Region bar = new Region();
        bar.setMinWidth(5);
        bar.setPrefWidth(5);
        bar.setStyle("-fx-background-color: " + leg.getLine().colorHex() + "; -fx-background-radius: 3;");

        Label pill = new Label(leg.getLine().name());
        pill.getStyleClass().add("line-pill");
        pill.setStyle("-fx-background-color: " + leg.getLine().colorHex() + ";");
        Label towards = new Label("towards " + leg.getDirection());
        towards.getStyleClass().add("direction");
        towards.setWrapText(true);

        Label board = new Label("●  " + leg.getFrom().getName());
        board.getStyleClass().add("stat-value");
        Label meta = new Label("     " + leg.getStopCount() + (leg.getStopCount() == 1 ? " stop" : " stops")
                + " · ~" + leg.getMinutes() + " min");
        meta.getStyleClass().add("muted");
        Label alight = new Label("●  " + leg.getTo().getName());
        alight.getStyleClass().add("stat-value");

        VBox text = new VBox(5, new HBox(8, pill), towards, board, meta);
        StringBuilder via = new StringBuilder();
        List<Station> stops = leg.getStops();
        for (int i = 1; i < stops.size() - 1; i++) via.append(i > 1 ? ", " : "").append(stops.get(i).getName());
        if (via.length() > 0) {
            Label viaLabel = new Label("via " + via);
            viaLabel.setWrapText(true);
            viaLabel.getStyleClass().add("muted");
            viaLabel.setPadding(new Insets(0, 0, 0, 18));
            text.getChildren().add(viaLabel);
        }
        text.getChildren().add(alight);

        HBox box = new HBox(12, bar, text);
        box.getStyleClass().add("leg-card");
        box.setAlignment(Pos.TOP_LEFT);
        return box;
    }
}
