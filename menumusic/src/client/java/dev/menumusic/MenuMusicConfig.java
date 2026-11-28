package dev.menumusic;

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
import java.util.List;

/**
 * Persistent settings for the mod. Stored as pretty-printed JSON in
 * {@code config/menumusic.json} next to a {@code tracks/} folder that holds
 * every file the player imported.
 */
public final class MenuMusicConfig {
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

    public static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("menumusic.json");
    }

    public static Path tracksDir() {
        return FabricLoader.getInstance().getConfigDir().resolve("menumusic").resolve("tracks");
    }

    public static MenuMusicConfig load(Logger log) {
        Path path = configPath();
        MenuMusicConfig cfg = null;
        if (Files.isRegularFile(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                cfg = GSON.fromJson(reader, MenuMusicConfig.class);
            } catch (IOException | JsonSyntaxException e) {
                log.warn("[MenuMusic] Failed to read config, using defaults", e);
            }
        }
        if (cfg == null) {
            cfg = new MenuMusicConfig();
        }
        if (cfg.custom == null) {
            cfg.custom = new ArrayList<>();
        }
        cfg.sanitize();
        return cfg;
    }

    private void sanitize() {
        if (menuTrack == null) {
            menuTrack = "";
        }
        if (gameTrack == null) {
            gameTrack = "";
        }
        custom.removeIf(entry -> entry == null || entry.id == null || entry.fileName == null);
    }

    public void save(Logger log) {
        Path path = configPath();
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(this, writer);
            }
        } catch (IOException e) {
            log.error("[MenuMusic] Failed to save config", e);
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
}
