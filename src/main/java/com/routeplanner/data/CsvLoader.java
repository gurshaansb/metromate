package com.routeplanner.data;

import com.routeplanner.exceptions.DataLoadException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the CSV data files. If a ./data folder exists next to where the app is
 * run, files there override the built-in copies, so data can be edited
 * without recompiling.
 */
public class CsvLoader {

    /** One parsed row: column name -> value. */
    public static final class Row {
        private final Map<String, String> values;
        private final int lineNumber;
        private final String file;

        Row(Map<String, String> values, int lineNumber, String file) {
            this.values = values;
            this.lineNumber = lineNumber;
            this.file = file;
        }

        public String get(String column) throws DataLoadException {
            String v = values.get(column);
            if (v == null) throw error("missing column '" + column + "'");
            return v.trim();
        }

        public int getInt(String column) throws DataLoadException {
            try { return Integer.parseInt(get(column)); }
            catch (NumberFormatException e) { throw error("'" + column + "' is not a whole number"); }
        }

        public double getDouble(String column) throws DataLoadException {
            try { return Double.parseDouble(get(column)); }
            catch (NumberFormatException e) { throw error("'" + column + "' is not a number"); }
        }

        /** Returns null for an empty cell. */
        public Double getOptionalDouble(String column) throws DataLoadException {
            String v = get(column);
            return v.isEmpty() ? null : getDouble(column);
        }

        private DataLoadException error(String msg) {
            return new DataLoadException(file + " line " + lineNumber + ": " + msg);
        }
    }

    private final Path overrideDir;

    public CsvLoader() { this(Path.of("data")); }
    public CsvLoader(Path overrideDir) { this.overrideDir = overrideDir; }

    public List<Row> read(String fileName) throws DataLoadException {
        try (InputStream in = open(fileName);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {

            List<Row> rows = new ArrayList<>();
            String[] header = null;
            String line;
            int lineNo = 0;
            while ((line = reader.readLine()) != null) {
                lineNo++;
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] cells = line.split(",", -1);
                if (header == null) { header = cells; continue; }
                if (cells.length != header.length)
                    throw new DataLoadException(fileName + " line " + lineNo + ": expected "
                            + header.length + " columns but found " + cells.length);
                Map<String, String> map = new HashMap<>();
                for (int i = 0; i < header.length; i++) map.put(header[i].trim(), cells[i]);
                rows.add(new Row(map, lineNo, fileName));
            }
            if (header == null) throw new DataLoadException(fileName + " is empty");
            return rows;
        } catch (IOException e) {
            throw new DataLoadException("Could not read " + fileName + ": " + e.getMessage(), e);
        }
    }

    private InputStream open(String fileName) throws IOException, DataLoadException {
        Path external = overrideDir.resolve(fileName);
        if (Files.isRegularFile(external)) return Files.newInputStream(external);
        InputStream in = CsvLoader.class.getResourceAsStream("/data/" + fileName);
        if (in == null) throw new DataLoadException("Data file not found: " + fileName);
        return in;
    }
}
