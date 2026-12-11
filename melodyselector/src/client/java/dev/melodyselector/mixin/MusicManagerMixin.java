package dev.melodyselector.mixin;

import dev.melodyselector.MelodySelector;
import dev.melodyselector.Track;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.MusicManager;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MusicManager.class)
public abstract class MusicManagerMixin {
    @Shadow
    @Nullable
    private SoundInstance currentMusic;

    @Inject(method = "getCurrentMusicTranslationKey", at = @At("HEAD"), cancellable = true)
    private void melodyselector$displayName(CallbackInfoReturnable<String> cir) {
        if (this.currentMusic == null) {
            return;
        }
        Track track = MelodySelector.byEvent(this.currentMusic.getIdentifier());
        if (track != null) {
            cir.setReturnValue(track.artist.isEmpty() ? track.title : track.title + " - " + track.artist);
        }
    }

    /**
     * While the transport bar is paused the music manager must not pick a new
     * song; otherwise vanilla would restart the title screen music behind our
     * back as soon as the current one is stopped.
     */
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void melodyselector$holdWhilePaused(CallbackInfo ci) {
        if (MelodySelector.isPaused()) {
            ci.cancel();
        }
    }
}
