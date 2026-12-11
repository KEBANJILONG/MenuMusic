package dev.melodyselector;

import com.mojang.blaze3d.platform.InputConstants;
import dev.melodyselector.gui.MusicScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;

import net.minecraft.resources.Identifier;

public class MelodySelectorClient implements ClientModInitializer {
    public static KeyMapping openKey;
    public static KeyMapping playKey;
    public static KeyMapping nextKey;
    public static KeyMapping previousKey;
    private static boolean bootstrapped;


    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MelodySelector.MOD_ID, "main"));
        openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.melodyselector.open", InputConstants.UNKNOWN.getValue(), category));
        playKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.melodyselector.play", InputConstants.UNKNOWN.getValue(), category));
        nextKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.melodyselector.next", InputConstants.UNKNOWN.getValue(), category));
        previousKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.melodyselector.previous", InputConstants.UNKNOWN.getValue(), category));

        // The entry point lives in the vanilla "Options..." screen (see OptionsScreenMixin), so the
        // title screen keeps its original layout. The key binding is just a shortcut.
        ClientTickEvents.START_CLIENT_TICK.register(client -> MelodySelector.ensureRegistered(client));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!bootstrapped) {
                if (client.getResourceManager() == null || client.getSoundManager() == null) {
                    return;
                }
                MelodySelector.bootstrap(client);
                bootstrapped = true;
            }

            MelodySelector.tick(client);

            while (openKey.consumeClick()) {
                Screen current = client.gui.screen();
                if (current == null || current instanceof TitleScreen) {
                    client.gui.setScreen(new MusicScreen(current));
                }
            }
            while (playKey.consumeClick()) {
                if (PlaylistPlayer.active() || MelodySelector.playing(client) != null) {
                    PlaylistPlayer.togglePlayback();
                }
            }
            while (nextKey.consumeClick()) {
                if (PlaylistPlayer.active()) {
                    PlaylistPlayer.next();
                }
            }
            while (previousKey.consumeClick()) {
                if (PlaylistPlayer.active()) {
                    PlaylistPlayer.previous();
                }
            }
        });
    }
}
