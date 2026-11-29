package com.routeplanner.model;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Objects that can be written to a plain-text file. */
public interface Exportable {
    String toExportString();

    /** Default method: writes {@link #toExportString()} to the given file. */
    default Path exportTo(Path file) throws IOException {
        if (file.getParent() != null) Files.createDirectories(file.getParent());
        try (BufferedWriter w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            w.write(toExportString());
        }
        return file;
    }
}
