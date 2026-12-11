package dev.melodyselector;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Discovers every song the client currently has: all ogg files under
 * {@code sounds/music/**} and {@code sounds/records/**} (from vanilla, from
 * resource packs and from other mods) plus every file the player imported.
 */
public final class TrackCatalog {
    private static List<Track> cached = List.of();
    private static Map<String, VanillaMeta> meta = Map.of();

    private TrackCatalog() {
    }

    public static List<Track> all() {
        return cached;
    }

    public static void refresh(Minecraft minecraft) {
        if (meta.isEmpty()) {
            meta = VanillaMeta.load(minecraft);
        }
        List<Track> tracks = new ArrayList<>();
        Set<String> seen = new HashSet<>();

        ResourceManager manager = minecraft.getResourceManager();
        Map<Identifier, Resource> found = new LinkedHashMap<>();
        found.putAll(manager.listResources("sounds/music", id -> id.getPath().endsWith(".ogg")));
        found.putAll(manager.listResources("sounds/records", id -> id.getPath().endsWith(".ogg")));

        for (Identifier file : found.keySet()) {
            String path = file.getPath();
            if (!path.startsWith("sounds/") || !path.endsWith(".ogg")) {
                continue;
            }
            String stripped = path.substring("sounds/".length(), path.length() - 4);
            String key = file.getNamespace() + ":" + stripped;
            if (!seen.add(key)) {
                continue;
            }
            VanillaMeta info = "minecraft".equals(file.getNamespace()) ? meta.get(stripped) : null;
            tracks.add(Track.vanilla(file.getNamespace(), stripped, info));
        }

        for (CustomTrack entry : MelodySelector.config().custom) {
            if (entry.exists()) {
                tracks.add(Track.custom(entry));
            }
        }

        tracks.sort(Comparator
                .comparingInt((Track t) -> categoryOrder(t.category))
                .thenComparing(t -> t.title.toLowerCase(java.util.Locale.ROOT)));

        cached = tracks;
        // DEBUG on purpose: this runs once per imported file while probing.
        MelodySelector.LOG.debug("[MelodySelector] Catalog rebuilt: {} vanilla/resourcepack tracks, {} custom",
                tracks.stream().filter(t -> !t.custom).count(),
                tracks.stream().filter(t -> t.custom).count());
    }

    private static int categoryOrder(String category) {
        return switch (category) {
            case Track.CAT_MENU -> 0;
            case Track.CAT_OVERWORLD -> 1;
            case Track.CAT_NETHER -> 2;
            case Track.CAT_END -> 3;
            case Track.CAT_WATER -> 4;
            case Track.CAT_CREATIVE -> 5;
            case Track.CAT_DISC -> 6;
            case "custom" -> 7;
            default -> 8;
        };
    }

    /** Copies a file into the tracks folder and registers it in the config. */
    public static CustomTrack importFile(Path source, boolean move) throws Exception {
        String name = source.getFileName().toString();
        String ext = extension(name);
        if (!CustomAudio.isSupported(ext)) {
            throw new IllegalArgumentException("Unsupported format: ." + ext);
        }
        if (!Files.isRegularFile(source)) {
            throw new IllegalArgumentException("Not a file: " + source);
        }
        Path dir = MelodySelectorConfig.tracksDir();
        Files.createDirectories(dir);
        String id = Long.toHexString(System.nanoTime() & 0xFFFFFFFFL);
        while (MelodySelector.config().findCustom(id) != null) {
            id = Long.toHexString((long) (Math.random() * 0xFFFFFFFFL));
        }
        Path target = dir.resolve(id + "." + ext);
        if (move) {
            Files.move(source, target);
        } else {
            Files.copy(source, target);
        }

        CustomTrack entry = new CustomTrack();
        entry.id = id;
        entry.fileName = target.getFileName().toString();
        entry.originalName = name;
        entry.addedAt = System.currentTimeMillis();
        entry.size = Files.size(target);
        MelodySelector.config().custom.add(entry);
        return entry;
    }

    public static String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(java.util.Locale.ROOT);
    }
}
