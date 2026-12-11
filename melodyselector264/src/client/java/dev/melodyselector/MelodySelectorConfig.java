package dev.melodyselector;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Persistent settings for the mod. Stored as pretty-printed JSON in
 * {@code config/melodyselector.json} next to a {@code tracks/} folder that holds
 * every file the player imported.
 */
public final class MelodySelectorConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    /** Track id currently used for the title screen, empty = vanilla behaviour. */
    public String menuTrack = "";
    /** Track id currently used while playing in a world, empty = vanilla behaviour. */
    public String gameTrack = "";
    /** Master switch for the title screen override. */
    public boolean menuEnabled = true;
    /** Master switch for the in-game override. */
    public boolean gameEnabled = false;
    /** Whether hovering a row shows the detailed tooltip. */
    public boolean detailedTooltips = true;
    /** Imported files. */
    public List<CustomTrack> custom = new ArrayList<>();

    /** Player made playlists, plus the two built-in ones (favourites / recent). */
    public List<Playlist> playlists = new ArrayList<>();
    /** Playlist shown in the playlist tab. */
    public String currentPlaylist = "";
    /** Playlist driving the title screen, empty = play {@link #menuTrack} instead. */
    public String menuPlaylist = "";
    /** Playlist driving the in-game music, empty = play {@link #gameTrack} instead. */
    public String gamePlaylist = "";
    /** sequential / loop / one / shuffle. */
    public String repeat = "loop";

    public static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("melodyselector.json");
    }

    public static Path tracksDir() {
        return FabricLoader.getInstance().getConfigDir().resolve("melodyselector").resolve("tracks");
    }

    public static MelodySelectorConfig load(Logger log) {
        migrateLegacy(log);
        Path path = configPath();
        MelodySelectorConfig cfg = null;
        if (Files.isRegularFile(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                cfg = GSON.fromJson(reader, MelodySelectorConfig.class);
            } catch (IOException | JsonSyntaxException e) {
                log.warn("[MelodySelector] Failed to read config, using defaults", e);
            }
        }
        if (cfg == null) {
            cfg = new MelodySelectorConfig();
        }
        if (cfg.custom == null) {
            cfg.custom = new ArrayList<>();
        }
        cfg.sanitize();
        return cfg;
    }

    /**
     * One-time, non-destructive import of the pre-rename {@code menumusic}
     * config and tracks folder. The old files are left untouched so a player can
     * go back to an older jar without losing anything.
     */
    private static void migrateLegacy(Logger log) {
        Path dir = FabricLoader.getInstance().getConfigDir();
        Path legacyConfig = dir.resolve("menumusic.json");
        if (!Files.exists(configPath()) && Files.isRegularFile(legacyConfig)) {
            try {
                Files.copy(legacyConfig, configPath());
                log.info("[MelodySelector] Imported legacy config from menumusic.json");
            } catch (IOException e) {
                log.warn("[MelodySelector] Could not import legacy config", e);
            }
        }
        Path legacyTracks = dir.resolve("menumusic").resolve("tracks");
        if (!Files.isDirectory(legacyTracks)) {
            return;
        }
        try {
            Files.createDirectories(tracksDir());
            int copied = 0;
            try (var stream = Files.list(legacyTracks)) {
                for (Path file : stream.toList()) {
                    Path target = tracksDir().resolve(file.getFileName().toString());
                    if (Files.isRegularFile(file) && !Files.exists(target)) {
                        Files.copy(file, target);
                        copied++;
                    }
                }
            }
            if (copied > 0) {
                log.info("[MelodySelector] Imported {} track file(s) from the old folder", copied);
            }
        } catch (IOException e) {
            log.warn("[MelodySelector] Could not import legacy tracks", e);
        }
    }

    private void sanitize() {
        if (menuTrack == null) {
            menuTrack = "";
        }
        if (gameTrack == null) {
            gameTrack = "";
        }
        if (menuPlaylist == null) {
            menuPlaylist = "";
        }
        if (gamePlaylist == null) {
            gamePlaylist = "";
        }
        if (currentPlaylist == null) {
            currentPlaylist = "";
        }
        if (repeat == null || repeat.isBlank()) {
            repeat = "loop";
        }
        custom.removeIf(entry -> entry == null || entry.id == null || entry.fileName == null);

        if (playlists == null) {
            playlists = new ArrayList<>();
        }
        playlists.removeIf(playlist -> playlist == null || playlist.id == null || playlist.id.isEmpty());
        Set<String> ids = new HashSet<>();
        playlists.removeIf(playlist -> !ids.add(playlist.id));
        for (Playlist playlist : playlists) {
            if (playlist.tracks == null) {
                playlist.tracks = new ArrayList<>();
            }
            if (playlist.name == null) {
                playlist.name = "";
            }
            if (playlist.builtin == null) {
                playlist.builtin = "";
            }
            playlist.tracks.removeIf(id -> id == null || id.isEmpty());
        }
        if (playlist(Playlist.BUILTIN_FAVORITES) == null) {
            playlists.add(0, Playlist.builtin(Playlist.BUILTIN_FAVORITES));
        }
        if (playlist(Playlist.BUILTIN_RECENT) == null) {
            playlists.add(1, Playlist.builtin(Playlist.BUILTIN_RECENT));
        }
        if (playlist(menuPlaylist) == null) {
            menuPlaylist = "";
        }
        if (playlist(gamePlaylist) == null) {
            gamePlaylist = "";
        }
        if (playlist(currentPlaylist) == null) {
            currentPlaylist = playlists.isEmpty() ? "" : playlists.get(0).id;
        }
    }

    public void save(Logger log) {
        Path path = configPath();
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(this, writer);
            }
        } catch (IOException e) {
            log.error("[MelodySelector] Failed to save config", e);
        }
    }

    public CustomTrack findCustom(String id) {
        for (CustomTrack entry : custom) {
            if (entry.id.equals(id)) {
                return entry;
            }
        }
        return null;
    }

    // -------------------------------------------------------------- playlists

    public Playlist playlist(String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        for (Playlist playlist : playlists) {
            if (id.equals(playlist.id)) {
                return playlist;
            }
        }
        return null;
    }

    public Playlist favorites() {
        Playlist playlist = playlist(Playlist.BUILTIN_FAVORITES);
        return playlist == null ? Playlist.builtin(Playlist.BUILTIN_FAVORITES) : playlist;
    }

    public Playlist recent() {
        Playlist playlist = playlist(Playlist.BUILTIN_RECENT);
        return playlist == null ? Playlist.builtin(Playlist.BUILTIN_RECENT) : playlist;
    }

    /** The list the playlist tab is showing; never {@code null} once sanitised. */
    public Playlist shownPlaylist() {
        Playlist playlist = playlist(currentPlaylist);
        if (playlist != null) {
            return playlist;
        }
        if (playlists.isEmpty()) {
            return favorites();
        }
        return playlists.get(0);
    }

    public Playlist createPlaylist(String name) {
        String base = "pl" + Long.toHexString(System.nanoTime() & 0xFFFFFFFFL);
        String id = base;
        int counter = 0;
        while (playlist(id) != null) {
            id = base + (counter++);
        }
        String clean = name == null || name.isBlank()
                ? net.minecraft.network.chat.Component.translatable("melodyselector.playlist.new").getString()
                : name.trim();
        Playlist playlist = new Playlist(id, clean);
        playlists.add(playlist);
        return playlist;
    }

    public void deletePlaylist(Playlist playlist) {
        if (playlist == null || playlist.isBuiltin()) {
            return;
        }
        playlists.remove(playlist);
        if (playlist.id.equals(menuPlaylist)) {
            menuPlaylist = "";
        }
        if (playlist.id.equals(gamePlaylist)) {
            gamePlaylist = "";
        }
        if (playlist.id.equals(currentPlaylist)) {
            currentPlaylist = shownPlaylist().id;
        }
    }

    public boolean isFavorite(String trackId) {
        return favorites().contains(trackId);
    }

    /** Adds or removes a track from the favourites and reports the new state. */
    public boolean toggleFavorite(String trackId) {
        Playlist favorites = favorites();
        if (favorites.contains(trackId)) {
            favorites.remove(trackId);
            return false;
        }
        favorites.add(trackId);
        return true;
    }

    /** True when this playlist is currently feeding the title screen. */
    public boolean drivesMenu(Playlist playlist) {
        return menuEnabled && playlist != null && playlist.id.equals(menuPlaylist);
    }

    /** True when this playlist is currently feeding the in-game music. */
    public boolean drivesGame(Playlist playlist) {
        return gameEnabled && playlist != null && playlist.id.equals(gamePlaylist);
    }

    /** Short "menu: X · in-game: Y" summary used by the playlist tab. */
    public String describeBound() {
        Playlist menuPl = menuEnabled && !menuPlaylist.isEmpty() ? playlist(menuPlaylist) : null;
        Playlist gamePl = gameEnabled && !gamePlaylist.isEmpty() ? playlist(gamePlaylist) : null;
        if (menuPl != null && gamePl != null && menuPl.id.equals(gamePl.id)) {
            // One list driving both contexts — say it once instead of twice.
            String label = net.minecraft.network.chat.Component.translatable("melodyselector.tab.menu").getString()
                    + " + "
                    + net.minecraft.network.chat.Component.translatable("melodyselector.tab.game").getString();
            return label + ": " + menuPl.displayName();
        }
        StringBuilder sb = new StringBuilder();
        if (menuPl != null) {
            sb.append(boundName("melodyselector.tab.menu", menuPl));
        }
        if (gamePl != null) {
            if (sb.length() > 0) {
                sb.append("  \u00b7  ");
            }
            sb.append(boundName("melodyselector.tab.game", gamePl));
        }
        if (sb.length() == 0) {
            return net.minecraft.network.chat.Component.translatable("melodyselector.playlist.unbound").getString();
        }
        return sb.toString();
    }

    private static String boundName(String labelKey, Playlist playlist) {
        String label = net.minecraft.network.chat.Component.translatable(labelKey).getString();
        return label + ": " + (playlist == null ? "?" : playlist.displayName());
    }
}
