package com.routeplanner;

import com.routeplanner.data.CsvLoader;
import com.routeplanner.data.DatabaseManager;
import com.routeplanner.data.TransitNetwork;
import com.routeplanner.exceptions.DataLoadException;
import com.routeplanner.service.PlannerService;

import java.nio.file.Path;

/** Wires everything together once; shared by the GUI and the console app. */
public final class AppContext {
    private AppContext() {}

    public static PlannerService create() throws DataLoadException {
        TransitNetwork network = TransitNetwork.load(new CsvLoader());
        DatabaseManager db = new DatabaseManager(DatabaseManager.defaultPath());
        Runtime.getRuntime().addShutdownHook(new Thread(db::close));
        return new PlannerService(network, db, Path.of("exports"));
    }
}
