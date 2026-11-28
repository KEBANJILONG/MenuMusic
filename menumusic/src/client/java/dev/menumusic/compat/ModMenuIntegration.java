package dev.menumusic.compat;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.menumusic.MenuMusic;
import dev.menumusic.gui.MusicScreen;

/**
 * Optional Mod Menu integration: adds a config button (gear icon) to the mod's entry in the
 * Mods list. This class is only loaded when Mod Menu is installed, because it is registered
 * under the {@code modmenu} entrypoint key which nothing else queries.
 */
public class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        MenuMusic.LOG.info("[MenuMusic] Mod Menu detected, exposing the music selector as config screen");
        return screen -> {
            MenuMusic.LOG.info("[MenuMusic] Opening music selector from Mod Menu");
            return new MusicScreen(screen);
        };
    }
}
