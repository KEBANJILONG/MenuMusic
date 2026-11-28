package dev.menumusic;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.Reader;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Curated information about every vanilla song: official title, composer,
 * the version the song shipped with and where the game originally used it.
 * Loaded from {@code assets/menumusic/vanilla_music.json} so it can be updated
 * without touching code.
 */
public final class VanillaMeta {
    private static final Type MAP_TYPE = new TypeToken<Map<String, VanillaMeta>>() {
    }.getType();

    public String title = "";
    public String zh = "";
    public String artist = "";
    public String version = "";
    public String date = "";
    public List<String> usage = new ArrayList<>();
    public String note = "";

    public static Map<String, VanillaMeta> load(Minecraft minecraft) {
        Map<String, VanillaMeta> result = new HashMap<>();
        ResourceManager manager = minecraft.getResourceManager();
        Optional<Resource> resource = manager.getResource(Identifier.fromNamespaceAndPath(MenuMusic.MOD_ID, "vanilla_music.json"));
        if (resource.isEmpty()) {
            MenuMusic.LOG.warn("[MenuMusic] vanilla_music.json is missing");
            return result;
        }
        try (Reader reader = resource.get().openAsReader()) {
            Map<String, VanillaMeta> parsed = new Gson().fromJson(reader, MAP_TYPE);
            if (parsed != null) {
                result.putAll(parsed);
            }
        } catch (Exception e) {
            MenuMusic.LOG.warn("[MenuMusic] Could not parse vanilla_music.json", e);
        }
        return result;
    }

    private VanillaMeta() {
    }
}
