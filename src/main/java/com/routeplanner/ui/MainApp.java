package com.routeplanner.ui;

import com.routeplanner.AppContext;
import com.routeplanner.exceptions.DataLoadException;
import com.routeplanner.model.Card;
import com.routeplanner.service.PlannerService;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.VBox;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.Scene;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.stage.Stage;

/** JavaFX entry point. Run with:  mvn javafx:run */
public class MainApp extends Application {

    static final String TITLE = "MetroMate - Dubai Metro & Bus Route Planner";

    /** Bundled fonts (Inter + Manrope, SIL Open Font License) so the app looks the same on every machine. */
    static void loadFonts() {
        for (String f : new String[]{"Inter-400", "Inter-500", "Inter-600", "Inter-700",
                                     "Manrope-600", "Manrope-700", "Manrope-800"}) {
            try (java.io.InputStream in = MainApp.class.getResourceAsStream("/fonts/" + f + ".ttf")) {
                if (in != null) javafx.scene.text.Font.loadFont(in, 13);
            } catch (java.io.IOException ignored) { }   // falls back to the system font
        }
    }

    @Override
    public void start(Stage stage) {
        loadFonts();
        // 1. Show a loading screen immediately.
        Label status = new Label("Loading stations, lines and fares...");
        VBox loading = new VBox(14, new ProgressIndicator(), status);
        loading.setAlignment(Pos.CENTER);
        stage.setTitle(TITLE);
        Scene loadingScene = new Scene(loading, 1280, 800);
        loadingScene.getStylesheets().add(MainApp.class.getResource("/styles.css").toExternalForm());
        stage.setScene(loadingScene);
        stage.show();

        // 2. Read the CSVs, build the graph and open SQLite on a background thread.
        Task<PlannerService> loader = new Task<>() {
            @Override protected PlannerService call() throws DataLoadException {
                return AppContext.create();
            }
        };
        loader.setOnSucceeded(e -> buildUi(stage, loader.getValue()));   // back on the JavaFX thread
        loader.setOnFailed(e -> {
            Dialogs.error("Could not start", loader.getException().getMessage());
            Platform.exit();
        });
        Thread t = new Thread(loader, "startup-loader");
        t.setDaemon(true);
        t.start();
    }

    private void buildUi(Stage stage, PlannerService service) {
        ObservableList<Card> cards = FXCollections.observableArrayList(service.getCards());

        HistoryView historyView = new HistoryView(service);
        Runnable onDataChanged = () -> {
            Card[] snapshot = service.getCards().toArray(new Card[0]);
            cards.setAll(snapshot);
            historyView.refresh();
        };

        PlannerView plannerView = new PlannerView(service, cards, onDataChanged);
        CardsView cardsView = new CardsView(service, cards, onDataChanged);

        Tab planner = new Tab("Plan a Journey", plannerView);
        Tab cardTab = new Tab("My Nol Cards", cardsView);
        Tab history = new Tab("Trip History", historyView);
        TabPane tabs = new TabPane(planner, cardTab, history);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> {
            if (now == history) historyView.refresh();
        });

        javafx.scene.layout.BorderPane root = new javafx.scene.layout.BorderPane(tabs);
        root.setTop(header(service));
        Scene scene = new Scene(root, 1280, 800);
        scene.getStylesheets().add(MainApp.class.getResource("/styles.css").toExternalForm());
        stage.setScene(scene);
        stage.setMinWidth(1000);
        stage.setMinHeight(650);
        stage.show();
    }

    /** Dark brand bar across the top of the window. */
    private javafx.scene.Node header(PlannerService service) {
        Label metro = new Label("Metro");
        metro.getStyleClass().add("brand");
        Label mate = new Label("Mate");
        mate.getStyleClass().add("brand-accent");
        Label tagline = new Label("Dubai Metro & Bus route planner");
        tagline.getStyleClass().add("tagline");
        VBox brand = new VBox(0, new javafx.scene.layout.HBox(0, metro, mate), tagline);

        long metroStations = service.getNetwork().getStations().stream()
                .filter(st -> st instanceof com.routeplanner.model.MetroStation).count();
        Label chip1 = new Label(metroStations + " metro stations");
        Label chip2 = new Label("Red · Green · Bus 320");
        Label chip3 = new Label("RTA fares 2026");
        for (Label c : new Label[]{chip1, chip2, chip3}) c.getStyleClass().add("header-chip");

        javafx.scene.layout.Region spacer = new javafx.scene.layout.Region();
        javafx.scene.layout.HBox.setHgrow(spacer, javafx.scene.layout.Priority.ALWAYS);
        javafx.scene.layout.HBox bar = new javafx.scene.layout.HBox(12, brand, spacer, chip1, chip2, chip3);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("header");
        return bar;
    }

    public static void main(String[] args) {
        launch(args);
    }
}
