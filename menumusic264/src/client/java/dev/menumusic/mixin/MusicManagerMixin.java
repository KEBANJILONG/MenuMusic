package dev.menumusic.mixin;

import dev.menumusic.MenuMusic;
import dev.menumusic.Track;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.MusicManager;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Makes the vanilla "now playing" toast show our title instead of a raw key. */
@Mixin(MusicManager.class)
public abstract class MusicManagerMixin {
    @Shadow
    @Nullable
    private SoundInstance currentMusic;

    @Inject(method = "getCurrentMusicTranslationKey", at = @At("HEAD"), cancellable = true)
    private void menumusic$displayName(CallbackInfoReturnable<String> cir) {
        if (this.currentMusic == null) {
            return;
        }
        Track track = MenuMusic.byEvent(this.currentMusic.getIdentifier());
        if (track != null) {
            cir.setReturnValue(track.artist.isEmpty() ? track.title : track.title + " - " + track.artist);
        }
    }
}
