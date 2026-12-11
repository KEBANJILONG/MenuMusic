package dev.melodyselector.mixin;

import dev.melodyselector.gui.MusicScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a "Music Selection..." entry to the vanilla Options screen.
 *
 * <p>26.x builds the options screen from a two column {@link GridLayout} created through
 * {@code GridLayout#createRowHelper}. We capture that helper and insert our button right after
 * the "Music &amp; Sounds..." cell, so it lines up with the other option buttons, scrolls and
 * reflows with them and is registered by the vanilla {@code layout.visitWidgets(...)} pass.
 */
@Mixin(OptionsScreen.class)
public abstract class OptionsScreenMixin {
    @Unique
    private GridLayout.RowHelper melodyselector$rowHelper;

    @Redirect(
            method = "init",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/layouts/GridLayout;createRowHelper(I)Lnet/minecraft/client/gui/layouts/GridLayout$RowHelper;"))
    private GridLayout.RowHelper melodyselector$captureRowHelper(GridLayout grid, int columns) {
        GridLayout.RowHelper helper = grid.createRowHelper(columns);
        this.melodyselector$rowHelper = helper;
        return helper;
    }

    @Inject(
            method = "init",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/layouts/GridLayout$RowHelper;addChild(Lnet/minecraft/client/gui/layouts/LayoutElement;)Lnet/minecraft/client/gui/layouts/LayoutElement;",
                    ordinal = 1,
                    shift = At.Shift.AFTER))
    private void melodyselector$addMusicButton(CallbackInfo ci) {
        if (this.melodyselector$rowHelper == null) {
            return;
        }

        Object self = this;
        Button button = Button.builder(
                        Component.translatable("melodyselector.options.button"),
                        b -> {
                            Minecraft client = Minecraft.getInstance();
                            if (client != null) {
                                client.gui.setScreen(new MusicScreen((Screen) self));
                            }
                        })
                .tooltip(Tooltip.create(Component.translatable("melodyselector.button.tip")))
                .build();

        this.melodyselector$rowHelper.addChild(button);
    }
}
