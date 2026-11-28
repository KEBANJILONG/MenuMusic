package dev.menumusic.mixin;

import dev.menumusic.CustomAudio;
import dev.menumusic.MenuMusic;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.CompletableFuture;

/**
 * Feeds the sound engine a stream decoded from a local file whenever it asks
 * for one of our synthetic {@code menumusic:} sound paths.
 */
@Mixin(SoundBufferLibrary.class)
public abstract class SoundBufferLibraryMixin {
    @Inject(method = "getStream", at = @At("HEAD"), cancellable = true)
    private void menumusic$customStream(Identifier location, boolean looping, CallbackInfoReturnable<CompletableFuture<AudioStream>> cir) {
        if (!MenuMusic.MOD_ID.equals(location.getNamespace())) {
            return;
        }
        cir.setReturnValue(CompletableFuture.supplyAsync(() -> {
            try {
                return CustomAudio.open(location);
            } catch (Exception e) {
                MenuMusic.LOG.error("[MenuMusic] Could not open {}", location, e);
                return CustomAudio.silent();
            }
        }, Util.nonCriticalIoPool()));
    }
}
