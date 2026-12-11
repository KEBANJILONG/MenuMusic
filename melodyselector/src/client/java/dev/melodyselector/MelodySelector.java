package dev.melodyselector;

import com.mojang.logging.LogUtils;
import dev.melodyselector.mixin.MusicManagerAccessor;
import dev.melodyselector.mixin.SoundManagerAccessor;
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
public final class MelodySelector {
    public static final String MOD_ID = "melodyselector";
    public static final Logger LOG = LogUtils.getLogger();

    private static MelodySelectorConfig config = new MelodySelectorConfig();
    private static final Map<String, Music> MUSIC_CACHE = new HashMap<>();
    private static final Map<Identifier, Track> BY_EVENT = new HashMap<>();
    private static Track preview;
    private static int catalogVersion;
    private static final Map<String, Double> DURATIONS = new ConcurrentHashMap<>();
    private static final Set<String> DURATION_PENDING = ConcurrentHashMap.newKeySet();
    /** One-shot "start this event at N seconds" requests, consumed by the stream factory. */
    private static final Map<Identifier, Double> PENDING_SEEK = new ConcurrentHashMap<>();

    private MelodySelector() {
    }

    public static MelodySelectorConfig config() {
        return config;
    }

    public static int catalogVersion() {
        return catalogVersion;
    }

    public static void bootstrap(Minecraft minecraft) {
        config = MelodySelectorConfig.load(LOG);
        TrackCatalog.refresh(minecraft);
        rebuildIndex();
        PlaylistPlayer.bootstrap();
        LOG.info("[MelodySelector] {} tracks available ({} custom), {} playlist(s)",
                TrackCatalog.all().size(),
                TrackCatalog.all().stream().filter(track -> track.custom).count(),
                config.playlists.size());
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
        if (event == null || !event.getNamespace().equals(MOD_ID)) {
            return null;
        }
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
        if (PlaylistPlayer.paused()) {
            return null;
        }
        if (minecraft.player == null) {
            if (!config.menuEnabled || vanilla != Musics.MENU) {
                return null;
            }
            if (!config.menuPlaylist.isEmpty()) {
                PlaylistPlayer.syncNaturalEnd(minecraft);
                return registerAndWrap(minecraft, PlaylistPlayer.serve(config.menuPlaylist));
            }
            return registerAndWrap(minecraft, find(config.menuTrack));
        }
        if (!config.gameEnabled) {
            return null;
        }
        if (vanilla == Musics.END_BOSS || vanilla == Musics.CREDITS) {
            return null;
        }
        Screen screen = minecraft.gui.screen();
        if (screen != null && screen.getBackgroundMusic() != null) {
            return null;
        }
        if (!config.gamePlaylist.isEmpty()) {
            // A playlist keeps playing between vanilla's long random gaps, so a
            // null situational pick is not a reason to fall silent here.
            PlaylistPlayer.syncNaturalEnd(minecraft);
            return registerAndWrap(minecraft, PlaylistPlayer.serve(config.gamePlaylist));
        }
        if (vanilla == null || config.gameTrack.isEmpty()) {
            return null;
        }
        return registerAndWrap(minecraft, find(config.gameTrack));
    }

    private static @Nullable Music registerAndWrap(Minecraft minecraft, @Nullable Track track) {
        if (track == null) {
            return null;
        }
        ensureRegistered(minecraft, track);
        return musicFor(track);
    }

    /** Makes sure the vanilla sound registry knows the events we are about to play. */
    public static void ensureRegistered(Minecraft minecraft) {
        SoundManager manager = minecraft.getSoundManager();
        if (manager == null) {
            return;
        }
        Map<Identifier, WeighedSoundEvents> registry = ((SoundManagerAccessor) manager).getMelodySelectorRegistry();
        register(registry, find(config.menuTrack));
        register(registry, find(config.gameTrack));
        register(registry, preview);
        register(registry, PlaylistPlayer.currentTrack());
        for (String id : PlaylistPlayer.queue()) {
            register(registry, find(id));
        }
    }

    private static void ensureRegistered(Minecraft minecraft, Track track) {
        SoundManager manager = minecraft.getSoundManager();
        if (manager == null) {
            return;
        }
        Map<Identifier, WeighedSoundEvents> registry = ((SoundManagerAccessor) manager).getMelodySelectorRegistry();
        register(registry, track);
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
        if (manager == null) {
            return;
        }
        manager.stopPlaying();
        ((MusicManagerAccessor) manager).setMelodySelectorNextSongDelay(0);
        PlaylistPlayer.onRestart();
    }

    /**
     * Restarts the current track at {@code seconds} instead of at the beginning.
     * The offset is attached to the synthetic sound event and picked up by
     * {@code SoundBufferLibraryMixin} when the engine opens the PCM stream.
     */
    public static void restartAt(double seconds) {
        Minecraft minecraft = Minecraft.getInstance();
        Track source = playbackSource(minecraft);
        if (source != null && seconds > 0.05) {
            // The stream factory is asked for the *file* location (prefixed and
            // with .ogg), which is not the same identifier we store on the track.
            PENDING_SEEK.put(Sound.SOUND_LISTER.idToFile(source.soundLocation), seconds);
        }
        restart();
    }

    /** Looks up an offset request without consuming it. */
    public static @Nullable Double pendingSeek(Identifier location) {
        return PENDING_SEEK.get(location);
    }

    /** Consumes the offset request for an event, if any. Called on the sound IO thread. */
    public static double takePendingSeek(Identifier location) {
        Double value = PENDING_SEEK.remove(location);
        return value == null ? 0.0 : value;
    }

    /** The track that a seek would apply to: what is audible, else what is queued. */
    private static @Nullable Track playbackSource(Minecraft minecraft) {
        if (minecraft != null) {
            Track audible = playing(minecraft);
            if (audible != null) {
                return audible;
            }
        }
        if (preview != null) {
            return preview;
        }
        return PlaylistPlayer.currentTrack();
    }

    /** Stops the current song without scheduling a new one (used by pause). */
    public static void stopNow() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return;
        }
        MusicManager manager = minecraft.getMusicManager();
        if (manager != null) {
            manager.stopPlaying();
        }
        PlaylistPlayer.onRestart();
    }

    public static boolean isPaused() {
        return PlaylistPlayer.paused();
    }

    /** Called once per client tick, keeps the playlist state in sync with the sound engine. */
    public static void tick(Minecraft minecraft) {
        PlaylistPlayer.observe(minecraft);
    }

    /** Remembers a song in the "recently played" list. */
    public static void rememberRecent(Track track) {
        if (track == null) {
            return;
        }
        Playlist recent = config.recent();
        if (Playlist.BUILTIN_RECENT.equals(PlaylistPlayer.loadedPlaylist())) {
            return;
        }
        if (!recent.tracks.isEmpty() && track.id.equals(recent.tracks.get(0))) {
            return;
        }
        recent.tracks.remove(track.id);
        recent.tracks.add(0, track.id);
        while (recent.tracks.size() > 30) {
            recent.tracks.remove(recent.tracks.size() - 1);
        }
        config.save(LOG);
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
        SoundInstance current = ((MusicManagerAccessor) minecraft.getMusicManager()).getMelodySelectorCurrent();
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
                LOG.warn("[MelodySelector] Import failed for {}", source, e);
            }
        }
        if (count > 0) {
            config.save(LOG);
            TrackCatalog.refresh(Minecraft.getInstance());
            rebuildIndex();
            LOG.info("[MelodySelector] Imported {} file(s), {} custom tracks total", count, config.custom.size());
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

    /** Picks up files the player dropped into {@code config/melodyselector/tracks}. */
    public static int scanFolder() {
        Path dir = MelodySelectorConfig.tracksDir();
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
            LOG.warn("[MelodySelector] Folder scan failed", e);
        }
        if (added > 0) {
            config.save(LOG);
            TrackCatalog.refresh(Minecraft.getInstance());
            rebuildIndex();
            LOG.info("[MelodySelector] Folder scan found {} new file(s), {} custom tracks total", added, config.custom.size());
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
            LOG.warn("[MelodySelector] Could not delete {}", entry.path(), e);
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
        // Drop dangling ids from every playlist so the lists stay playable.
        for (Playlist playlist : config.playlists) {
            playlist.tracks.remove(key);
        }
        PlaylistPlayer.reload();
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
        }, "melodyselector-metadata");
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
                seconds = dev.melodyselector.util.OggInfo.durationSeconds(stream);
            } catch (Exception e) {
                LOG.debug("[MelodySelector] Could not measure {}", file, e);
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
