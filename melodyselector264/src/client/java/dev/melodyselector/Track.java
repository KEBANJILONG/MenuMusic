package dev.melodyselector;

import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Locale;

/**
 * A playable entry: either a vanilla (or resource-pack provided) {@code .ogg}
 * file, or a song the player imported.
 */
public final class Track {
    public static final String CAT_MENU = "menu";
    public static final String CAT_OVERWORLD = "overworld";
    public static final String CAT_NETHER = "nether";
    public static final String CAT_END = "end";
    public static final String CAT_WATER = "water";
    public static final String CAT_CREATIVE = "creative";
    public static final String CAT_DISC = "disc";

    public final String id;
    public final boolean custom;
    public final Identifier soundEventId;
    public final Identifier soundLocation;

    public final String title;
    public final String titleZh;
    public final String artist;
    public final String version;
    public final String date;
    public final List<String> usage;
    public final String note;

    public final String category;
    public final String resourcePath;
    public final double duration;
    public final long addedAt;
    public final long size;
    public final CustomTrack entry;

    private Track(
            String id,
            boolean custom,
            Identifier soundEventId,
            Identifier soundLocation,
            String title,
            String titleZh,
            String artist,
            String version,
            String date,
            List<String> usage,
            String note,
            String category,
            String resourcePath,
            double duration,
            long addedAt,
            long size,
            CustomTrack entry) {
        this.id = id;
        this.custom = custom;
        this.soundEventId = soundEventId;
        this.soundLocation = soundLocation;
        this.title = title;
        this.titleZh = titleZh == null ? "" : titleZh;
        this.artist = artist == null ? "" : artist;
        this.version = version == null ? "" : version;
        this.date = date == null ? "" : date;
        this.usage = usage == null ? List.of() : usage;
        this.note = note == null ? "" : note;
        this.category = category;
        this.resourcePath = resourcePath == null ? "" : resourcePath;
        this.duration = duration;
        this.addedAt = addedAt;
        this.size = size;
        this.entry = entry;
    }

    public static Track vanilla(String namespace, String path, VanillaMeta meta) {
        String key = "vanilla:" + namespace + ":" + path;
        Identifier event = eventId(key);
        Identifier location = Identifier.fromNamespaceAndPath(namespace, path);
        String fallback = prettify(path);
        return new Track(
                key,
                false,
                event,
                location,
                meta != null && !meta.title.isEmpty() ? meta.title : fallback,
                meta != null ? meta.zh : "",
                meta != null ? meta.artist : "",
                meta != null ? meta.version : "",
                meta != null ? meta.date : "",
                meta != null ? meta.usage : List.of(),
                meta != null ? meta.note : "",
                categoryOf(path),
                path,
                -1.0,
                0L,
                0L,
                null);
    }

    public static Track custom(CustomTrack entry) {
        String key = "custom:" + entry.id;
        Identifier event = eventId(key);
        return new Track(
                key,
                true,
                event,
                event,
                entry.displayTitle(),
                "",
                entry.artist,
                "",
                "",
                List.of("custom"),
                entry.note,
                "custom",
                "tracks/" + entry.fileName,
                entry.duration,
                entry.addedAt,
                entry.size,
                entry);
    }

    public static Identifier eventId(String key) {
        String sanitized = key.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_");
        return Identifier.fromNamespaceAndPath(MelodySelector.MOD_ID, "track/" + sanitized);
    }

    public static String categoryOf(String path) {
        if (path.startsWith("records/")) {
            return CAT_DISC;
        }
        if (path.startsWith("music/menu/")) {
            return CAT_MENU;
        }
        if (path.startsWith("music/game/creative/")) {
            return CAT_CREATIVE;
        }
        if (path.startsWith("music/game/nether/")) {
            return CAT_NETHER;
        }
        if (path.startsWith("music/game/end/")) {
            return CAT_END;
        }
        if (path.startsWith("music/game/water/")) {
            return CAT_WATER;
        }
        if (path.startsWith("music/game/")) {
            return CAT_OVERWORLD;
        }
        return "other";
    }

    public static String prettify(String path) {
        String name = path.substring(path.lastIndexOf('/') + 1);
        StringBuilder sb = new StringBuilder(name.length());
        boolean upper = true;
        for (char c : name.toCharArray()) {
            if (c == '_' || c == '-') {
                sb.append(' ');
                upper = true;
            } else if (upper) {
                sb.append(Character.toUpperCase(c));
                upper = false;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    public String displayTitle() {
        return title;
    }

    public String searchText() {
        return (title + " " + titleZh + " " + artist + " " + resourcePath + " " + version).toLowerCase(Locale.ROOT);
    }

    public String durationText() {
        if (duration <= 0) {
            return "";
        }
        int total = (int) Math.round(duration);
        return String.format(Locale.ROOT, "%d:%02d", total / 60, total % 60);
    }
}
