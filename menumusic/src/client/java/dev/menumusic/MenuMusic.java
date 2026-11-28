package dev.menumusic;

import com.mojang.logging.LogUtils;
import dev.menumusic.mixin.MusicManagerAccessor;
import dev.menumusic.mixin.SoundManagerAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.MusicManager;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.Musics;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Util;
import net.minecraft.util.valueproviders.ConstantFloat;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * Central state: config, catalog, the music objects handed to the vanilla
 * {@link MusicManager} and the small amount of glue needed to make the sound
 * engine stream our own files.
 */
public final class MenuMusic {
    public static final String MOD_ID = "menumusic";
    public static final Logger LOG = LogUtils.getLogger();

    private static MenuMusicConfig config = new MenuMusicConfig();
    private static final Map<String, Music> MUSIC_CACHE = new HashMap<>();
    private static final Map<Identifier, Track> BY_EVENT = new HashMap<>();
    private static Track preview;
    private static int catalogVersion;
    private static final Map<String, Double> DURATIONS = new ConcurrentHashMap<>();
    private static final Set<String> DURATION_PENDING = ConcurrentHashMap.newKeySet();

    private MenuMusic() {
    }

    public static MenuMusicConfig config() {
        return config;
    }

    public static int catalogVersion() {
        return catalogVersion;
    }

    public static void bootstrap(Minecraft minecraft) {
        config = MenuMusicConfig.load(LOG);
        TrackCatalog.refresh(minecraft);
        rebuildIndex();
    }

    public static void rebuildIndex() {
        DURATIONS.clear();
        DURATION_PENDING.clear();
        MUSIC_CACHE.clear();
        BY_EVENT.clear();
        for (Track track : TrackCatalog.all()) {
            BY_EVENT.put(track.soundEventId, track);
        }
        catalogVersion++;
    }

    public static Track find(String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        for (Track track : TrackCatalog.all()) {
            if (track.id.equals(id)) {
                return track;
            }
        }
        return null;
    }

    public static Track byEvent(Identifier event) {
        return BY_EVENT.get(event);
    }

    public static List<Track> tracks() {
        return TrackCatalog.all();
    }

    public static Track preview() {
        return preview;
    }

    public static Music musicFor(Track track) {
        return MUSIC_CACHE.computeIfAbsent(track.id, id -> {
            SoundEvent event = SoundEvent.createVariableRangeEvent(track.soundEventId);
            return new Music(Holder.direct(event), 0, 0, true);
        });
    }

    /**
     * Called at the end of {@code Minecraft#getSituationalMusic}: replaces the
     * vanilla pick with the track selected in the config, or keeps vanilla when
     * nothing is configured.
     */
    public static @Nullable Music overrideSituational(Minecraft minecraft, @Nullable Music vanilla) {
        if (preview != null) {
            return musicFor(preview);
        }
        if (minecraft.player == null) {
            if (config.menuEnabled && !config.menuTrack.isEmpty() && vanilla == Musics.MENU) {
                Track track = find(config.menuTrack);
                return track == null ? null : musicFor(track);
            }
            return null;
        }
        if (!config.gameEnabled || config.gameTrack.isEmpty() || vanilla == null) {
            return null;
        }
        if (vanilla == Musics.END_BOSS || vanilla == Musics.CREDITS) {
            return null;
        }
        Screen screen = minecraft.gui.screen();
        if (screen != null && screen.getBackgroundMusic() != null) {
            return null;
        }
        Track track = find(config.gameTrack);
        return track == null ? null : musicFor(track);
    }

    /** Makes sure the vanilla sound registry knows the events we are about to play. */
    public static void ensureRegistered(Minecraft minecraft) {
        SoundManager manager = minecraft.getSoundManager();
        Map<Identifier, WeighedSoundEvents> registry = ((SoundManagerAccessor) manager).getMenuMusicRegistry();
        register(registry, find(config.menuTrack));
        register(registry, find(config.gameTrack));
        register(registry, preview);
    }

    private static void register(Map<Identifier, WeighedSoundEvents> registry, @Nullable Track track) {
        if (track == null || registry.containsKey(track.soundEventId)) {
            return;
        }
        Sound sound = new Sound(
                track.soundLocation,
                ConstantFloat.of(1.0F),
                ConstantFloat.of(1.0F),
                1,
                Sound.Type.FILE,
                true,
                false,
                0);
        WeighedSoundEvents events = new WeighedSoundEvents(track.soundEventId, null);
        events.addSound(sound);
        registry.put(track.soundEventId, events);
    }

    /** Restarts whichever track is currently selected. */
    public static void restart() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return;
        }
        MusicManager manager = minecraft.getMusicManager();
        manager.stopPlaying();
        ((MusicManagerAccessor) manager).setMenuMusicNextSongDelay(0);
    }

    public static void setPreview(@Nullable Track track) {
        preview = track;
        restart();
    }

    public static void clearPreview() {
        if (preview != null) {
            preview = null;
            restart();
        }
    }

    public static @Nullable Track playing(Minecraft minecraft) {
        SoundInstance current = ((MusicManagerAccessor) minecraft.getMusicManager()).getMenuMusicCurrent();
        if (current == null) {
            return null;
        }
        return current.getIdentifier().getNamespace().equals(MOD_ID) ? byEvent(current.getIdentifier()) : null;
    }

    // ---------------------------------------------------------------- imports

    public static int importPaths(List<Path> sources) {
        int count = 0;
        for (Path source : sources) {
            try {
                if (Files.isDirectory(source)) {
                    count += importDirectory(source);
                } else {
                    CustomTrack entry = TrackCatalog.importFile(source, false);
                    probeAsync(entry);
                    count++;
                }
            } catch (Exception e) {
                LOG.warn("[MenuMusic] Import failed for {}", source, e);
            }
        }
        if (count > 0) {
            config.save(LOG);
            TrackCatalog.refresh(Minecraft.getInstance());
            rebuildIndex();
        }
        return count;
    }

    private static int importDirectory(Path directory) throws Exception {
        List<Path> files = new ArrayList<>();
        try (Stream<Path> stream = Files.list(directory)) {
            stream.filter(Files::isRegularFile)
                    .filter(p -> CustomAudio.isSupported(TrackCatalog.extension(p.getFileName().toString())))
                    .forEach(files::add);
        }
        int count = 0;
        for (Path file : files) {
            CustomTrack entry = TrackCatalog.importFile(file, false);
            probeAsync(entry);
            count++;
        }
        return count;
    }

    /** Picks up files the player dropped into {@code config/menumusic/tracks}. */
    public static int scanFolder() {
        Path dir = MenuMusicConfig.tracksDir();
        int added = 0;
        try {
            Files.createDirectories(dir);
            try (Stream<Path> stream = Files.list(dir)) {
                for (Path file : stream.filter(Files::isRegularFile).toList()) {
                    String name = file.getFileName().toString();
                    if (!CustomAudio.isSupported(TrackCatalog.extension(name))) {
                        continue;
                    }
                    boolean known = config.custom.stream().anyMatch(c -> name.equals(c.fileName));
                    if (known) {
                        continue;
                    }
                    CustomTrack entry = new CustomTrack();
                    entry.id = uniqueId(name);
                    entry.fileName = name;
                    entry.originalName = name;
                    entry.addedAt = Files.getLastModifiedTime(file).toMillis();
                    entry.size = Files.size(file);
                    config.custom.add(entry);
                    probeAsync(entry);
                    added++;
                }
            }
        } catch (IOException e) {
            LOG.warn("[MenuMusic] Folder scan failed", e);
        }
        if (added > 0) {
            config.save(LOG);
            TrackCatalog.refresh(Minecraft.getInstance());
            rebuildIndex();
        }
        return added;
    }

    private static String uniqueId(String seed) {
        String base = Integer.toHexString(seed.hashCode() & 0x7FFFFFFF);
        String id = base;
        int i = 0;
        while (config.findCustom(id) != null) {
            id = base + (i++);
        }
        return id;
    }

    public static void removeCustom(CustomTrack entry) {
        config.custom.remove(entry);
        try {
            Files.deleteIfExists(entry.path());
        } catch (IOException e) {
            LOG.warn("[MenuMusic] Could not delete {}", entry.path(), e);
        }
        String key = "custom:" + entry.id;
        if (key.equals(config.menuTrack)) {
            config.menuTrack = "";
        }
        if (key.equals(config.gameTrack)) {
            config.gameTrack = "";
        }
        if (preview != null && key.equals(preview.id)) {
            preview = null;
        }
        config.save(LOG);
        TrackCatalog.refresh(Minecraft.getInstance());
        rebuildIndex();
        restart();
    }

    /** Reads tags and the exact length off the main thread, then refreshes the UI. */
    public static void probeAsync(CustomTrack entry) {
        Path file = entry.path();
        Thread thread = new Thread(() -> {
            MediaProbe probe = MediaProbe.probe(file);
            double duration = CustomAudio.measureDuration(file);
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft == null) {
                return;
            }
            minecraft.execute(() -> {
                if (entry.title == null || entry.title.isBlank()) {
                    entry.title = probe.title;
                }
                if (entry.artist == null || entry.artist.isBlank()) {
                    entry.artist = probe.artist;
                }
                entry.duration = duration;
                config.save(LOG);
                TrackCatalog.refresh(minecraft);
                rebuildIndex();
            });
        }, "menumusic-metadata");
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * Length of a vanilla track, decoded lazily in the background the first time
     * it is actually needed (hovering a row). Returns -1 while unknown.
     */
    public static double durationOf(Track track) {
        if (track.duration > 0) {
            return track.duration;
        }
        Double cached = DURATIONS.get(track.id);
        if (cached != null) {
            return cached;
        }
        if (track.custom || !DURATION_PENDING.add(track.id)) {
            return -1.0;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Identifier file = Sound.SOUND_LISTER.idToFile(track.soundLocation);
        CompletableFuture.runAsync(() -> {
            double seconds = -1.0;
            try (var stream = minecraft.getResourceManager().open(file)) {
                seconds = dev.menumusic.util.OggInfo.durationSeconds(stream);
            } catch (Exception e) {
                LOG.debug("[MenuMusic] Could not measure {}", file, e);
            }
            DURATIONS.put(track.id, seconds);
        }, Util.nonCriticalIoPool());
        return -1.0;
    }

    public static String describeDuration(double seconds) {
        if (seconds <= 0) {
            return "--:--";
        }
        int total = (int) Math.round(seconds);
        return String.format(Locale.ROOT, "%d:%02d", total / 60, total % 60);
    }
}
