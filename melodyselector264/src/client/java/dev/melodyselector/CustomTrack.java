package dev.melodyselector;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * One song the player imported into {@code config/melodyselector/tracks/}.
 */
public final class CustomTrack {
    /** Short random id used inside sound event identifiers. */
    public String id = "";
    /** File name inside the tracks folder, e.g. {@code 1a2b3c4d.ogg}. */
    public String fileName = "";
    /** Display title, may be empty before the metadata probe finished. */
    public String title = "";
    /** Artist / composer, may be empty. */
    public String artist = "";
    /** Free-form note shown in the tooltip. */
    public String note = "";
    /** Epoch millis of the import. */
    public long addedAt;
    /** Duration in seconds, -1 while unknown. */
    public double duration = -1.0;
    /** File size in bytes. */
    public long size;
    /** Original file name for reference. */
    public String originalName = "";

    public Path path() {
        return MelodySelectorConfig.tracksDir().resolve(fileName);
    }

    public boolean exists() {
        return !fileName.isEmpty() && Files.isRegularFile(path());
    }

    public String displayTitle() {
        if (title != null && !title.isBlank()) {
            return title;
        }
        String base = originalName == null || originalName.isBlank() ? fileName : originalName;
        int dot = base.lastIndexOf('.');
        return dot > 0 ? base.substring(0, dot) : base;
    }
}
