package dev.melodyselector;

import dev.melodyselector.mixin.MusicManagerAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.MusicManager;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Playback state for the playlist mode: which list is loaded, which entry is
 * current, repeat/shuffle behaviour, pause and the wall-clock progress that
 * drives the transport bar.
 *
 * <p>The vanilla {@link MusicManager} only knows how to start and stop whole
 * songs, so every "next"/"previous" ends up as a {@link MelodySelector#restart()}
 * and the next {@code getSituationalMusic} call simply returns the new entry.
 */
public final class PlaylistPlayer {
    public enum RepeatMode {
        /** Play the list once, then hand control back to vanilla. */
        SEQUENTIAL,
        /** Loop the whole list. */
        LOOP,
        /** Repeat the current entry forever. */
        ONE,
        /** Jump to a random entry after every song. */
        SHUFFLE;

        public RepeatMode next() {
            return values()[(ordinal() + 1) % values().length];
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static RepeatMode parse(String raw) {
            if (raw != null) {
                for (RepeatMode value : values()) {
                    if (value.key().equalsIgnoreCase(raw)) {
                        return value;
                    }
                }
            }
            return LOOP;
        }
    }

    private static final Random RANDOM = new Random();
    private static final Deque<Integer> HISTORY = new ArrayDeque<>();

    private static final List<String> QUEUE = new ArrayList<>();
    private static String loadedPlaylist = "";
    private static int index = -1;
    private static RepeatMode mode = RepeatMode.LOOP;
    private static boolean paused;
    private static boolean finished;

    /** The track the sound engine is actually playing, as observed last tick. */
    private static Track observed;
    private static SoundInstance observedInstance;
    /** The instance we have actually seen active; guards natural-end detection. */
    private static SoundInstance audible;
    /** Seconds into the current stream that playback started at (seeks, resumes). */
    private static double baseOffset;
    /** The next observed instance is a seek of the same song, keep baseOffset. */
    private static boolean expectOffset;
    private static long startedAt;
    private static long elapsedAtPause;

    private PlaylistPlayer() {
    }

    // ------------------------------------------------------------------ state

    public static String loadedPlaylist() {
        return loadedPlaylist;
    }

    public static List<String> queue() {
        return QUEUE;
    }

    public static int index() {
        return index;
    }

    public static RepeatMode mode() {
        return mode;
    }

    public static void setMode(RepeatMode value) {
        mode = value == null ? RepeatMode.LOOP : value;
        MelodySelector.config().repeat = mode.key();
        MelodySelector.config().save(MelodySelector.LOG);
    }

    public static void cycleMode() {
        setMode(mode.next());
    }

    public static boolean paused() {
        return paused;
    }

    public static boolean active() {
        return !QUEUE.isEmpty() && !loadedPlaylist.isEmpty();
    }

    /** The entry the player should be on, regardless of whether it is audible right now. */
    public static Track currentTrack() {
        return trackAt(index);
    }

    /** The entry that is actually audible, or {@code null} when silent. */
    public static Track observedTrack() {
        return observed;
    }

    public static Track trackAt(int slot) {
        if (slot < 0 || slot >= QUEUE.size()) {
            return null;
        }
        return MelodySelector.find(QUEUE.get(slot));
    }

    private static String idAt(int slot) {
        return slot >= 0 && slot < QUEUE.size() ? QUEUE.get(slot) : "";
    }

    // ------------------------------------------------------------------ loading

    /** Called once at startup so the saved mode is applied before the first song. */
    public static void bootstrap() {
        mode = RepeatMode.parse(MelodySelector.config().repeat);
    }

    /** Makes sure the given playlist is the one driving playback. */
    public static Track serve(String playlistId) {
        String id = playlistId == null ? "" : playlistId;
        if (!id.equals(loadedPlaylist)) {
            load(id);
        }
        if (paused || finished) {
            return null;
        }
        return currentTrack();
    }

    private static void load(String playlistId) {
        loadedPlaylist = playlistId;
        QUEUE.clear();
        Playlist playlist = MelodySelector.config().playlist(playlistId);
        if (playlist != null) {
            QUEUE.addAll(playlist.tracks);
        }
        index = normalize(0, 1);
        HISTORY.clear();
        finished = index < 0;
        resetPosition();
        MelodySelector.LOG.info("[MelodySelector] Playlist '{}' loaded with {} entries", playlistId, QUEUE.size());
    }

    /** Rebuilds the queue after the list was edited, keeping the current entry if possible. */
    public static void reload() {
        if (loadedPlaylist.isEmpty()) {
            return;
        }
        String current = idAt(index);
        Playlist playlist = MelodySelector.config().playlist(loadedPlaylist);
        QUEUE.clear();
        if (playlist != null) {
            QUEUE.addAll(playlist.tracks);
        }
        int keep = QUEUE.indexOf(current);
        index = keep >= 0 ? keep : normalize(Math.min(index, QUEUE.size() - 1), 1);
        if (index < 0) {
            finished = true;
        }
    }

    /** Loads a list from the beginning (or at {@code slot}) and starts it. */
    public static void start(String playlistId, int slot) {
        paused = false;
        finished = false;
        load(playlistId);
        if (slot > 0 && slot < QUEUE.size()) {
            index = normalize(slot, 1);
        }
        MelodySelector.restart();
    }

    // --------------------------------------------------------------- transport

    public static void next() {
        paused = false;
        finished = false;
        resetPosition();
        advance(1, false);
    }

    public static void previous() {
        paused = false;
        finished = false;
        resetPosition();
        advance(-1, false);
    }

    public static void jumpTo(int slot) {
        if (slot < 0 || slot >= QUEUE.size()) {
            return;
        }
        paused = false;
        finished = false;
        int target = normalize(slot, 1);
        if (target >= 0) {
            HISTORY.push(index);
            index = target;
            resetPosition();
            MelodySelector.restart();
        }
    }

    /** Play/pause button: pauses what is audible, or resumes/starts the current entry. */
    public static void togglePlayback() {
        if (paused) {
            resume();
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null && MelodySelector.playing(minecraft) != null) {
            elapsedAtPause = (long) progressSeconds();
            baseOffset = elapsedAtPause;
            paused = true;
            MelodySelector.stopNow();
            return;
        }
        MelodySelector.restart();
    }

    /** Resumes from the exact position the pause happened at. */
    private static void resume() {
        paused = false;
        double target = elapsedAtPause;
        Track track = MelodySelector.playing(Minecraft.getInstance());
        if (track == null) {
            track = MelodySelector.preview() != null ? MelodySelector.preview() : currentTrack();
        }
        if (track != null) {
            double duration = track.duration > 0 ? track.duration : MelodySelector.durationOf(track);
            if (duration > 0) {
                target = Math.min(target, Math.max(0.0, duration - 1.0));
            }
        }
        baseOffset = target;
        elapsedAtPause = (long) target;
        expectOffset = true;
        MelodySelector.restartAt(baseOffset);
        startedAt = System.currentTimeMillis();
    }

    /**
     * Jumps to {@code seconds} in the current song. While paused this only moves
     * the stored position; resuming will start the stream there.
     */
    public static void seek(double seconds) {
        Track track = MelodySelector.playing(Minecraft.getInstance());
        if (track == null) {
            track = MelodySelector.preview() != null ? MelodySelector.preview() : currentTrack();
        }
        if (track == null) {
            return;
        }
        double duration = track.duration > 0 ? track.duration : MelodySelector.durationOf(track);
        double target = Math.max(0.0, seconds);
        if (duration > 0) {
            target = Math.min(target, Math.max(0.0, duration - 1.0));
        }
        baseOffset = target;
        elapsedAtPause = (long) target;
        if (paused) {
            return;
        }
        expectOffset = true;
        MelodySelector.restartAt(target);
        startedAt = System.currentTimeMillis();
    }

    private static void advance(int direction, boolean fromEnd) {
        if (QUEUE.isEmpty()) {
            return;
        }
        if (fromEnd && mode == RepeatMode.ONE) {
            MelodySelector.restart();
            return;
        }
        advanceIndex(direction, fromEnd);
        if (finished) {
            observed = null;
            startedAt = 0;
            MelodySelector.stopNow();
            return;
        }
        MelodySelector.restart();
    }

    /**
     * Moves the cursor without touching the music manager. Used when vanilla is
     * about to start the next song anyway, so no extra stop/start is needed.
     */
    private static void advanceIndex(int direction, boolean fromEnd) {
        int size = QUEUE.size();
        int target;
        if (direction > 0) {
            if (mode == RepeatMode.SHUFFLE && size > 1) {
                target = index;
                for (int attempt = 0; attempt < 8 && target == index; attempt++) {
                    target = RANDOM.nextInt(size);
                }
                HISTORY.push(index);
            } else {
                target = index + 1;
                if (target >= size) {
                    if (mode == RepeatMode.SEQUENTIAL && fromEnd) {
                        finished = true;
                        return;
                    }
                    target = 0;
                    HISTORY.clear();
                }
            }
        } else if (!HISTORY.isEmpty()) {
            target = HISTORY.pop();
        } else {
            target = index - 1;
            if (target < 0) {
                target = size - 1;
            }
        }
        int resolved = normalize(target, direction > 0 ? 1 : -1);
        if (resolved < 0) {
            finished = true;
            return;
        }
        index = resolved;
    }

    /** Finds the next playable entry starting at {@code from}, wrapping in {@code step} direction. */
    private static int normalize(int from, int step) {
        int size = QUEUE.size();
        if (size == 0) {
            return -1;
        }
        int slot = Math.floorMod(from, size);
        for (int i = 0; i < size; i++) {
            if (MelodySelector.find(QUEUE.get(slot)) != null) {
                return slot;
            }
            slot += step;
            if (slot < 0) {
                slot = size - 1;
            } else if (slot >= size) {
                slot = 0;
            }
        }
        return -1;
    }

    // ---------------------------------------------------------------- observing

    /**
     * Called from {@code getSituationalMusic} before the manager decides what to
     * do next. When the current sound instance is no longer active the song has
     * finished, so the cursor moves on and the caller returns the next entry.
     */
    public static void syncNaturalEnd(Minecraft minecraft) {
        if (paused || finished || QUEUE.isEmpty()) {
            return;
        }
        SoundInstance current = ((MusicManagerAccessor) minecraft.getMusicManager()).getMelodySelectorCurrent();
        if (current == null || !MelodySelector.MOD_ID.equals(current.getIdentifier().getNamespace())) {
            return;
        }
        if (minecraft.getSoundManager().isActive(current)) {
            return;
        }
        if (current != audible) {
            // Never heard this instance yet (still decoding after a seek, or just
            // handed to the engine); it cannot have finished.
            return;
        }
        long played = startedAt == 0 ? 0 : System.currentTimeMillis() - startedAt;
        if (played < 400L) {
            // Just started and not registered by the engine yet, or restarted by hand.
            return;
        }
        Track ended = MelodySelector.byEvent(current.getIdentifier());
        if (ended == null || !ended.id.equals(idAt(index))) {
            return;
        }
        MelodySelector.LOG.info("[MelodySelector] '{}' finished after {}s", ended.title, Math.round(played / 1000.0));
        observed = null;
        startedAt = 0;
        if (mode == RepeatMode.ONE) {
            return;
        }
        advanceIndex(1, true);
    }

    /** Runs once per client tick: records when a song actually becomes audible. */
    public static void observe(Minecraft minecraft) {
        if (minecraft == null || minecraft.getMusicManager() == null || paused) {
            return;
        }
        SoundInstance current = ((MusicManagerAccessor) minecraft.getMusicManager()).getMelodySelectorCurrent();
        Track actual = current == null ? null : MelodySelector.byEvent(current.getIdentifier());
        if (actual == null) {
            return;
        }
        boolean newTrack = observed == null || !observed.id.equals(actual.id);
        boolean newInstance = current != observedInstance;
        if (newTrack) {
            baseOffset = 0;
            elapsedAtPause = 0;
            finished = false;
            MelodySelector.rememberRecent(actual);
        }
        if (newInstance) {
            // A fresh instance without an explicit seek means the song restarted
            // from the top (preview loop, repeat-one, vanilla replay).
            if (!newTrack && !expectOffset) {
                baseOffset = 0;
            }
            expectOffset = false;
            startedAt = System.currentTimeMillis();
        }
        if (minecraft.getSoundManager().isActive(current)) {
            audible = current;
        }
        observed = actual;
        observedInstance = current;
    }

    /** The music manager was asked to swap songs; forget the observation. */
    public static void onRestart() {
        observedInstance = null;
        audible = null;
        startedAt = 0;
    }

    private static void resetPosition() {
        baseOffset = 0;
        elapsedAtPause = 0;
        expectOffset = false;
        observed = null;
        observedInstance = null;
        audible = null;
        startedAt = 0;
    }

    // ----------------------------------------------------------------- progress

    /** Seconds of the current song that have been heard, based on the wall clock. */
    public static double progressSeconds() {
        if (paused) {
            return elapsedAtPause;
        }
        if (startedAt == 0) {
            return baseOffset;
        }
        return baseOffset + (System.currentTimeMillis() - startedAt) / 1000.0;
    }

    public static double progressFraction(double duration) {
        if (duration <= 0) {
            return 0;
        }
        return Math.max(0.0, Math.min(1.0, progressSeconds() / duration));
    }
}
