package com.routeplanner.ui;

import com.routeplanner.exceptions.TransitException;
import com.routeplanner.model.TripRecord;
import com.routeplanner.service.PlannerService;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Function;

/** Shows saved trips from the database. */
public class HistoryView extends BorderPane {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private final PlannerService service;
    private final TableView<TripRecord> table = new TableView<>();
    private final Label tripsValue = new Label("0");
    private final Label spentValue = new Label("AED 0.00");
    private final Label timeValue = new Label("0 min");

    public HistoryView(PlannerService service) {
        this.service = service;

        table.getColumns().add(col("When", t -> t.travelledAt().format(FMT)));
        table.getColumns().add(col("Card", TripRecord::cardId));
        table.getColumns().add(col("From", TripRecord::fromStation));
        table.getColumns().add(col("To", TripRecord::toStation));
        table.getColumns().add(col("Time", t -> "~" + t.minutes() + " min"));
        table.getColumns().add(col("Transfers", t -> String.valueOf(t.transfers())));
        table.getColumns().add(col("Zones", t -> String.valueOf(t.zones())));
        table.getColumns().add(col("Paid (AED)", t -> String.format("%.2f", t.farePaid())));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("No trips yet. Plan a route and press \"Pay & Save Trip\"."));

        Button refresh = new Button("Refresh");
        refresh.setOnAction(e -> refresh());
        Button clear = new Button("Clear history");
        clear.setOnAction(e -> {
            if (!Dialogs.confirm("Clear history", "Delete all saved trips?")) return;
            try { service.clearHistory(); refresh(); }
            catch (TransitException ex) { Dialogs.error("Could not clear", ex.getMessage()); }
        });

        Label title = new Label("Trip History");
        title.getStyleClass().add("title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox titleRow = new HBox(10, title, spacer, refresh, clear);
        titleRow.setAlignment(Pos.CENTER_LEFT);

        HBox stats = new HBox(12, stat("TRIPS", tripsValue), stat("TOTAL SPENT", spentValue),
                stat("TIME ON THE NETWORK", timeValue));
        javafx.scene.layout.VBox top = new javafx.scene.layout.VBox(14, titleRow, stats);
        top.setPadding(new Insets(0, 0, 14, 0));

        setTop(top);
        setCenter(table);
        setPadding(new Insets(20));
        refresh();
    }

    public void refresh() {
        try {
            List<TripRecord> trips = service.history(null);
            table.getItems().setAll(trips);
            double spent = trips.stream().mapToDouble(TripRecord::farePaid).sum();
            int minutes = trips.stream().mapToInt(TripRecord::minutes).sum();
            tripsValue.setText(String.valueOf(trips.size()));
            spentValue.setText(String.format("AED %.2f", spent));
            timeValue.setText("~" + minutes + " min");
        } catch (TransitException e) {
            Dialogs.error("Could not load history", e.getMessage());
        }
    }

    private static javafx.scene.layout.VBox stat(String label, Label value) {
        Label l = new Label(label);
        l.getStyleClass().add("tile-label");
        value.getStyleClass().add("tile-value");
        javafx.scene.layout.VBox box = new javafx.scene.layout.VBox(2, l, value);
        box.getStyleClass().add("tile");
        box.setStyle("-fx-background-color: white;");
        box.setPrefWidth(220);
        return box;
    }

    private static TableColumn<TripRecord, String> col(String title, Function<TripRecord, String> f) {
        TableColumn<TripRecord, String> col = new TableColumn<>(title);
        col.setCellValueFactory(cd -> new SimpleStringProperty(f.apply(cd.getValue())));
        return col;
    }
}
