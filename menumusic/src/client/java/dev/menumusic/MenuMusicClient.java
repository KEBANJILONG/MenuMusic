package dev.menumusic;

import com.mojang.blaze3d.platform.InputConstants;
import dev.menumusic.gui.MusicScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;

import net.minecraft.resources.Identifier;

public class MenuMusicClient implements ClientModInitializer {
    public static KeyMapping openKey;
    private static boolean bootstrapped;


    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MenuMusic.MOD_ID, "main"));
        openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.menumusic.open", InputConstants.UNKNOWN.getValue(), category));

        // The entry point lives in the vanilla "Options..." screen (see OptionsScreenMixin), so the
        // title screen keeps its original layout. The key binding is just a shortcut.
        ClientTickEvents.START_CLIENT_TICK.register(client -> MenuMusic.ensureRegistered(client));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!bootstrapped) {
                if (client.getResourceManager() == null || client.getSoundManager() == null) {
                    return;
                }
                MenuMusic.bootstrap(client);
                bootstrapped = true;
            }

            while (openKey.consumeClick()) {
                Screen current = client.gui.screen();
                if (current == null || current instanceof TitleScreen) {
                    client.gui.setScreen(new MusicScreen(current));
                }
            }
        });
    }
}
