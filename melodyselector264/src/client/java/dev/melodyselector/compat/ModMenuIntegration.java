package dev.melodyselector.compat;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.melodyselector.MelodySelector;
import dev.melodyselector.gui.MusicScreen;

/**
 * Optional Mod Menu integration: adds a config button (gear icon) to the mod's entry in the
 * Mods list. This class is only loaded when Mod Menu is installed, because it is registered
 * under the {@code modmenu} entrypoint key which nothing else queries.
 */
public class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        MelodySelector.LOG.info("[MelodySelector] Mod Menu detected, exposing the music selector as config screen");
        return screen -> {
            MelodySelector.LOG.info("[MelodySelector] Opening music selector from Mod Menu");
            return new MusicScreen(screen);
        };
    }
}
