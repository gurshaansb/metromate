package com.routeplanner.data;

import com.routeplanner.exceptions.DataLoadException;
import com.routeplanner.model.Card;
import com.routeplanner.model.CardFactory;
import com.routeplanner.model.CardType;
import com.routeplanner.model.FareTable;
import com.routeplanner.model.TripRecord;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * All SQLite access through JDBC. One instance per app run.
 * Methods are synchronized because the app has more than one thread
 * (JavaFX UI thread + background worker), and a single JDBC Connection
 * must not be used by two threads at the same time.
 */
public class DatabaseManager implements AutoCloseable {

    private final Connection conn;

    public DatabaseManager(Path dbFile) throws DataLoadException {
        try {
            if (dbFile.getParent() != null) Files.createDirectories(dbFile.getParent());
            conn = DriverManager.getConnection("jdbc:sqlite:" + dbFile.toAbsolutePath());
            createTables();
        } catch (Exception e) {
            throw new DataLoadException("Could not open database: " + e.getMessage(), e);
        }
    }

    /** Default location: ~/.dubai-route-planner/planner.db */
    public static Path defaultPath() {
        return Path.of(System.getProperty("user.home"), ".dubai-route-planner", "planner.db");
    }

    private void createTables() throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.execute("""
                CREATE TABLE IF NOT EXISTS cards (
                    card_id  TEXT PRIMARY KEY,
                    holder   TEXT NOT NULL,
                    type     TEXT NOT NULL,
                    balance  REAL NOT NULL
                )""");
            st.execute("""
                CREATE TABLE IF NOT EXISTS trips (
                    id            INTEGER PRIMARY KEY AUTOINCREMENT,
                    card_id       TEXT NOT NULL REFERENCES cards(card_id),
                    from_station  TEXT NOT NULL,
                    to_station    TEXT NOT NULL,
                    minutes       INTEGER NOT NULL,
                    transfers     INTEGER NOT NULL,
                    zones         INTEGER NOT NULL,
                    fare          REAL NOT NULL,
                    travelled_at  TEXT NOT NULL
                )""");
        }
    }

    public synchronized void saveCard(Card card) throws DataLoadException {
        String sql = "INSERT INTO cards(card_id, holder, type, balance) VALUES(?,?,?,?) "
                + "ON CONFLICT(card_id) DO UPDATE SET holder=excluded.holder, type=excluded.type, balance=excluded.balance";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, card.getCardId());
            ps.setString(2, card.getHolderName());
            ps.setString(3, card.getType().name());
            ps.setDouble(4, card.getBalance());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataLoadException("Could not save card: " + e.getMessage(), e);
        }
    }

    public synchronized List<Card> loadCards(FareTable fares) throws DataLoadException {
        List<Card> cards = new ArrayList<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT card_id, holder, type, balance FROM cards ORDER BY card_id")) {
            while (rs.next()) {
                cards.add(CardFactory.create(CardType.valueOf(rs.getString("type")),
                        rs.getString("card_id"), rs.getString("holder"), rs.getDouble("balance"), fares));
            }
        } catch (SQLException e) {
            throw new DataLoadException("Could not load cards: " + e.getMessage(), e);
        }
        return cards;
    }

    public synchronized void insertTrip(TripRecord t) throws DataLoadException {
        String sql = "INSERT INTO trips(card_id, from_station, to_station, minutes, "
                + "transfers, zones, fare, travelled_at) VALUES(?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, t.cardId());
            ps.setString(2, t.fromStation());
            ps.setString(3, t.toStation());
            ps.setInt(4, t.minutes());
            ps.setInt(5, t.transfers());
            ps.setInt(6, t.zones());
            ps.setDouble(7, t.farePaid());
            ps.setString(8, t.travelledAt().toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataLoadException("Could not save trip: " + e.getMessage(), e);
        }
    }

    /** Pass null for all cards. Newest first. */
    public synchronized List<TripRecord> loadTrips(String cardId) throws DataLoadException {
        String sql = "SELECT * FROM trips " + (cardId == null ? "" : "WHERE card_id = ? ") + "ORDER BY id DESC";
        List<TripRecord> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (cardId != null) ps.setString(1, cardId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new TripRecord(rs.getLong("id"), rs.getString("card_id"),
                            rs.getString("from_station"), rs.getString("to_station"),
                            rs.getInt("minutes"), rs.getInt("transfers"), rs.getInt("zones"),
                            rs.getDouble("fare"), LocalDateTime.parse(rs.getString("travelled_at"))));
                }
            }
        } catch (SQLException e) {
            throw new DataLoadException("Could not load trips: " + e.getMessage(), e);
        }
        return list;
    }

    /** Total charged on a card on a given day (used for the daily cap). */
    public synchronized double spentOn(String cardId, LocalDate day) throws DataLoadException {
        String sql = "SELECT COALESCE(SUM(fare),0) FROM trips WHERE card_id = ? AND travelled_at LIKE ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, cardId);
            ps.setString(2, day + "%");
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getDouble(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataLoadException("Could not compute daily spend: " + e.getMessage(), e);
        }
    }

    public synchronized void clearTrips() throws DataLoadException {
        try (Statement st = conn.createStatement()) {
            st.execute("DELETE FROM trips");
        } catch (SQLException e) {
            throw new DataLoadException("Could not clear history: " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized void close() {
        try { conn.close(); } catch (SQLException ignored) { }
    }
}
