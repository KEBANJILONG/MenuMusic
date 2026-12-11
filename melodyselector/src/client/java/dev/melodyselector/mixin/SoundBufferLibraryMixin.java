package dev.melodyselector.mixin;

import dev.melodyselector.CustomAudio;
import dev.melodyselector.MelodySelector;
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
 * for one of our synthetic {@code melodyselector:} sound paths. Also takes over a
 * single stream when a seek was requested for it, including vanilla tracks,
 * because those normally never reach this code path.
 */
@Mixin(SoundBufferLibrary.class)
public abstract class SoundBufferLibraryMixin {
    @Inject(method = "getStream", at = @At("HEAD"), cancellable = true)
    private void melodyselector$customStream(Identifier location, boolean looping, CallbackInfoReturnable<CompletableFuture<AudioStream>> cir) {
        Double pending = MelodySelector.pendingSeek(location);
        if (pending != null) {
            MelodySelector.takePendingSeek(location);
            cir.setReturnValue(CompletableFuture.supplyAsync(() -> {
                try {
                    return CustomAudio.openSeeked(location, pending);
                } catch (Exception e) {
                    MelodySelector.LOG.error("[MelodySelector] Could not seek into {}", location, e);
                    return CustomAudio.silent();
                }
            }, Util.nonCriticalIoPool()));
            return;
        }
        if (!MelodySelector.MOD_ID.equals(location.getNamespace())) {
            return;
        }
        cir.setReturnValue(CompletableFuture.supplyAsync(() -> {
            try {
                return CustomAudio.open(location);
            } catch (Exception e) {
                MelodySelector.LOG.error("[MelodySelector] Could not open {}", location, e);
                return CustomAudio.silent();
            }
        }, Util.nonCriticalIoPool()));
    }
}
