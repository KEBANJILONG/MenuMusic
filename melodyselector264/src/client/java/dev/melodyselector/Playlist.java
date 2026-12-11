package dev.melodyselector;

import java.util.ArrayList;
import java.util.List;

/**
 * A named, ordered list of track ids. Two lists are always present and cannot
 * be deleted: the favourites list and the automatically maintained
 * "recently played" list.
 */
public final class Playlist {
    public static final String BUILTIN_FAVORITES = "favorites";
    public static final String BUILTIN_RECENT = "recent";

    public String id = "";
    public String name = "";
    public List<String> tracks = new ArrayList<>();
    /** {@code favorites} / {@code recent} for the two built-in lists, empty otherwise. */
    public String builtin = "";

    public Playlist() {
    }

    public Playlist(String id, String name) {
        this.id = id;
        this.name = name;
    }

    public static Playlist builtin(String kind) {
        Playlist playlist = new Playlist(kind, "");
        playlist.builtin = kind;
        return playlist;
    }

    public boolean isBuiltin() {
        return builtin != null && !builtin.isEmpty();
    }

    public boolean isFavorites() {
        return BUILTIN_FAVORITES.equals(builtin);
    }

    public boolean isRecent() {
        return BUILTIN_RECENT.equals(builtin);
    }

    public boolean editable() {
        return !isRecent();
    }

    public boolean contains(String trackId) {
        return trackId != null && tracks.contains(trackId);
    }

    public boolean add(String trackId) {
        if (trackId == null || trackId.isEmpty() || tracks.contains(trackId)) {
            return false;
        }
        tracks.add(trackId);
        return true;
    }

    public boolean remove(String trackId) {
        return tracks.remove(trackId);
    }

    /** Moves the entry at {@code from} to {@code to}, ignoring out-of-range calls. */
    public void move(int from, int to) {
        if (from < 0 || from >= tracks.size() || to < 0 || to >= tracks.size() || from == to) {
            return;
        }
        String value = tracks.remove(from);
        tracks.add(to, value);
    }

    /** Display name, falling back to a translation key for the built-in lists. */
    public String displayName() {
        if (isFavorites()) {
            return net.minecraft.network.chat.Component.translatable("melodyselector.playlist.favorites").getString();
        }
        if (isRecent()) {
            return net.minecraft.network.chat.Component.translatable("melodyselector.playlist.recent").getString();
        }
        return name == null || name.isBlank()
                ? net.minecraft.network.chat.Component.translatable("melodyselector.playlist.untitled").getString()
                : name;
    }
}
