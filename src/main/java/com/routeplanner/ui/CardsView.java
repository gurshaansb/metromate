package com.routeplanner.ui;

import com.routeplanner.exceptions.TransitException;
import com.routeplanner.model.Card;
import com.routeplanner.model.CardType;
import com.routeplanner.service.PlannerService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.function.Function;

/** Shows each Nol card as a card graphic, plus a table, a new-card form and top-up. */
public class CardsView extends BorderPane {

    private final PlannerService service;
    private final Runnable onDataChanged;
    private final ObservableList<Card> cards;
    private final TableView<Card> table = new TableView<>();
    private final FlowPane cardTiles = new FlowPane(16, 16);
    private final Label details = new Label();

    public CardsView(PlannerService service, ObservableList<Card> cards, Runnable onDataChanged) {
        this.service = service;
        this.cards = cards;
        this.onDataChanged = onDataChanged;

        // ---- table ----
        table.setItems(cards);
        table.getColumns().add(col("Card ID", Card::getCardId));
        table.getColumns().add(col("Holder", Card::getHolderName));
        table.getColumns().add(col("Type", c -> c.getType().toString()));
        table.getColumns().add(col("Balance (AED)", c -> String.format("%.2f", c.getBalance())));
        table.getColumns().add(col("Fare 1 / 2 / 3+ zones", c -> String.format("%.2f / %.2f / %.2f",
                c.calculateFare(1), c.calculateFare(2), c.calculateFare(3))));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPrefHeight(200);
        table.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> { showDetails(b); drawTiles(); });
        cards.addListener((ListChangeListener<Card>) ch -> drawTiles());

        // ---- add card form ----
        TextField name = new TextField();
        name.setPromptText("Holder name");
        ComboBox<CardType> type = new ComboBox<>();
        type.getItems().addAll(CardType.values());
        type.getSelectionModel().select(CardType.SILVER);
        TextField initial = new TextField("25");
        initial.setPrefColumnCount(5);
        Button add = new Button("Add card");
        add.getStyleClass().add("primary");
        add.setOnAction(e -> {
            try {
                Card c = service.addCard(name.getText(), type.getValue(), Double.parseDouble(initial.getText().trim()));
                onDataChanged.run();
                name.clear();
                table.getSelectionModel().select(service.findCard(c.getCardId()));
            } catch (NumberFormatException ex) {
                Dialogs.error("Invalid amount", "Initial balance must be a number");
            } catch (IllegalArgumentException | TransitException ex) {
                Dialogs.error("Could not add card", ex.getMessage());
            }
        });

        // ---- top up ----
        TextField amount = new TextField();
        amount.setPromptText("Amount (AED)");
        amount.setPrefColumnCount(8);
        Button topUp = new Button("Top up selected card");
        topUp.getStyleClass().add("primary");
        topUp.setOnAction(e -> {
            Card c = table.getSelectionModel().getSelectedItem();
            if (c == null) { Dialogs.error("No card selected", "Click a card first"); return; }
            try {
                service.topUp(c, Double.parseDouble(amount.getText().trim()));
                amount.clear();
                String id = c.getCardId();
                onDataChanged.run();
                table.getSelectionModel().select(service.findCard(id));
            } catch (NumberFormatException ex) {
                Dialogs.error("Invalid amount", "Enter a number");
            } catch (TransitException ex) {
                Dialogs.error("Top-up failed", ex.getMessage());
            }
        });

        Label title = new Label("My Nol Cards");
        title.getStyleClass().add("title");
        details.setWrapText(true);
        details.getStyleClass().add("muted");

        HBox newRow = new HBox(8, name, type, new Label("AED"), initial, add);
        HBox topRow = new HBox(8, amount, topUp);
        newRow.setAlignment(Pos.CENTER_LEFT);
        topRow.setAlignment(Pos.CENTER_LEFT);
        VBox newCard = panel("New card", newRow);
        VBox topUpBox = panel("Top up", topRow, details);
        HBox.setHgrow(newCard, Priority.ALWAYS);
        HBox.setHgrow(topUpBox, Priority.ALWAYS);
        HBox forms = new HBox(16, newCard, topUpBox);

        VBox content = new VBox(16, title, cardTiles, table, forms);
        content.setPadding(new Insets(20));
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: transparent; -fx-background: #F5F3EF;");
        setCenter(scroll);

        drawTiles();
        if (!cards.isEmpty()) table.getSelectionModel().select(0);
    }

    private VBox panel(String heading, javafx.scene.Node... children) {
        Label h = new Label(heading);
        h.getStyleClass().add("subtitle");
        VBox box = new VBox(10, h);
        box.getChildren().addAll(children);
        box.getStyleClass().add("panel");
        return box;
    }

    /** Draws one Nol-card graphic per card; clicking one selects it. */
    private void drawTiles() {
        cardTiles.getChildren().clear();
        Card selected = table.getSelectionModel().getSelectedItem();
        for (Card c : cards) {
            Label brand = new Label("nol");
            brand.getStyleClass().add("nol-brand");
            Label kind = new Label(c.getType().toString().toUpperCase());
            kind.getStyleClass().add("nol-type");
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            HBox top = new HBox(brand, spacer, kind);
            top.setAlignment(Pos.CENTER_LEFT);

            Region chip = new Region();
            chip.getStyleClass().add("nol-chip");
            Label balance = new Label(String.format("AED %.2f", c.getBalance()));
            balance.getStyleClass().add("nol-balance");
            Label meta = new Label(c.getHolderName() + "   ·   " + c.getCardId());
            meta.getStyleClass().add("nol-meta");

            Region grow = new Region();
            VBox.setVgrow(grow, Priority.ALWAYS);
            VBox tile = new VBox(8, top, chip, grow, balance, meta);
            tile.getStyleClass().addAll("nol-card", switch (c.getType()) {
                case SILVER -> "nol-silver";
                case GOLD -> "nol-gold";
                case STUDENT -> "nol-student";
            });
            if (c == selected) tile.getStyleClass().add("selected");
            tile.setMinSize(250, 150);
            tile.setMaxSize(250, 150);
            tile.setOnMouseClicked(e -> table.getSelectionModel().select(c));
            cardTiles.getChildren().add(tile);
        }
    }

    private void showDetails(Card c) {
        if (c == null) { details.setText("Select a card to see its daily cap and today's spend."); return; }
        try {
            String cap = c.getDailyCap() == null ? "No daily cap on this card type."
                    : String.format("Daily cap AED %.2f · spent today AED %.2f", c.getDailyCap(), service.spentToday(c));
            details.setText(c.getCardId() + ": " + cap);
        } catch (TransitException e) {
            details.setText(e.getMessage());
        }
    }

    private static TableColumn<Card, String> col(String title, Function<Card, String> f) {
        TableColumn<Card, String> col = new TableColumn<>(title);
        col.setCellValueFactory(cd -> new SimpleStringProperty(f.apply(cd.getValue())));
        return col;
    }
}
