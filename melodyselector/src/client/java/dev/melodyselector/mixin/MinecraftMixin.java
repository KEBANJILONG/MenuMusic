package dev.melodyselector.mixin;

import dev.melodyselector.MelodySelector;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.Music;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Replaces the vanilla situational music (title screen / in-game) with the
 * track picked in the config.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "getSituationalMusic", at = @At("RETURN"), cancellable = true)
    private void melodyselector$overrideSituationalMusic(CallbackInfoReturnable<Music> cir) {
        Music replaced = MelodySelector.overrideSituational((Minecraft) (Object) this, cir.getReturnValue());
        if (replaced != null) {
            cir.setReturnValue(replaced);
        }
    }
}
