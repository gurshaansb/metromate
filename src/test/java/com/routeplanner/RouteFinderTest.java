package com.routeplanner;

import com.routeplanner.data.CsvLoader;
import com.routeplanner.data.TransitNetwork;
import com.routeplanner.exceptions.NoRouteException;
import com.routeplanner.exceptions.StationNotFoundException;
import com.routeplanner.model.Route;
import com.routeplanner.model.RouteMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class RouteFinderTest {
    static TransitNetwork net;

    @BeforeAll
    static void load() throws Exception {
        net = TransitNetwork.load(new CsvLoader(Path.of("does-not-exist")));  // use built-in data
    }

    private Route route(String a, String b) throws Exception {
        return net.getRouteFinder().findRoute(net.findStation(a), net.findStation(b), RouteMode.FASTEST);
    }

    @Test void loadsWholeMetroNetwork() {
        long metro = net.getStations().stream().filter(s -> s.getTypeLabel().equals("Metro")).count();
        assertEquals(53, metro);   // 55 stations, Union & BurJuman shared by both lines
    }

    @Test void sameLineHasNoTransfer() throws Exception {
        Route r = route("DMCC", "Mall of the Emirates");
        assertEquals(0, r.getTransfers());
        assertEquals("Red Line", r.getLegs().get(0).getLine().name());
    }

    @Test void crossLineTripChangesOnce() throws Exception {
        Route r = route("Al Qusais", "Burj Khalifa/Dubai Mall");
        assertEquals(1, r.getTransfers());
        String change = r.getLegs().get(0).getTo().getName();
        assertTrue(change.equals("Union") || change.equals("BurJuman"));
    }

    @Test void expoTrainsRunThroughFromCentrepoint() throws Exception {
        Route r = route("Centrepoint", "Expo 2020");
        assertEquals(0, r.getTransfers());
    }

    @Test void expoToLifePharmacyChangesAtNationalPaints() throws Exception {
        Route r = route("Expo 2020", "Life Pharmacy");
        assertEquals(1, r.getTransfers());
        assertEquals("National Paints", r.getLegs().get(0).getTo().getName());
    }

    @Test void sharedRedTrunkIsNotAnInterchange() throws Exception {
        assertFalse(net.findStation("Business Bay").isInterchange());
        assertTrue(net.findStation("Union").isInterchange());
        assertTrue(net.findStation("Centrepoint").isInterchange());   // metro + bus 320
    }

    @Test void directionShowsBothRedBranches() throws Exception {
        assertEquals("Expo 2020 or Life Pharmacy", route("Union", "DMCC").getLegs().get(0).getDirection());
        assertEquals("Centrepoint", route("DMCC", "Union").getLegs().get(0).getDirection());
    }

    @Test void oldStationNamesStillWork() throws Exception {
        assertEquals("Al Garhoud", net.findStation("GGICO").getName());
        assertEquals("Life Pharmacy", net.findStation("uae exchange").getName());
        assertEquals("Garmin", net.findStation("Onpassive").getName());
        assertEquals("National Paints", net.findStation("Jebel Ali").getName());
    }

    @Test void unknownStationThrows() {
        assertThrows(StationNotFoundException.class, () -> net.findStation("Narnia"));
    }

    @Test void sameStationThrows() {
        assertThrows(NoRouteException.class, () -> route("Union", "Union"));
    }

    @Test void zonesAreCountedAlongPath() throws Exception {
        assertEquals(1, route("DMCC", "Sobha Realty").getZoneCount());
        assertTrue(route("Creek", "Expo 2020").getZoneCount() >= 3);
    }
}
