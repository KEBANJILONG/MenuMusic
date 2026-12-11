package dev.melodyselector.gui;

import dev.melodyselector.MelodySelector;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.function.Consumer;

/** Tiny modal used to name a new playlist or rename an existing one. */
public class PlaylistNameScreen extends Screen {
    private final Screen parent;
    private final String initial;
    private final Consumer<String> onConfirm;
    private EditBox input;
    private Button confirm;

    public PlaylistNameScreen(Screen parent, String initial, Consumer<String> onConfirm) {
        super(Component.translatable(initial == null || initial.isEmpty()
                ? "melodyselector.playlist.create.title"
                : "melodyselector.playlist.rename.title"));
        this.parent = parent;
        this.initial = initial == null ? "" : initial;
        this.onConfirm = onConfirm;
    }

    @Override
    protected void init() {
        this.clearWidgets();
        int panelWidth = Math.min(260, this.width - 40);
        int x = this.width / 2 - panelWidth / 2;
        int y = this.height / 2 - 48;

        this.input = this.addRenderableWidget(new EditBox(this.font, x + 10, y + 38, panelWidth - 20, 20, Component.translatable("melodyselector.playlist.name")));
        this.input.setMaxLength(48);
        this.input.setValue(this.initial);
        this.input.setHint(Component.translatable("melodyselector.playlist.name.hint"));
        this.setInitialFocus(this.input);

        int buttonY = y + 64;
        int buttonWidth = (panelWidth - 26) / 2;
        this.confirm = this.addRenderableWidget(Button.builder(Component.translatable("melodyselector.playlist.confirm"), b -> this.apply())
                .bounds(x + 10, buttonY, buttonWidth, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("melodyselector.playlist.cancel"), b -> this.onClose())
                .bounds(x + 16 + buttonWidth, buttonY, buttonWidth, 20).build());
    }

    private void apply() {
        String value = this.input == null ? "" : this.input.getValue().trim();
        if (value.isEmpty()) {
            return;
        }
        this.onConfirm.accept(value);
        this.onClose();
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.parent);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
            this.apply();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int panelWidth = Math.min(260, this.width - 40);
        int panelHeight = 96;
        int x = this.width / 2 - panelWidth / 2;
        int y = this.height / 2 - 48;

        graphics.fill(0, 0, this.width, this.height, 0x50000000);
        graphics.fill(x, y, x + panelWidth, y + panelHeight, 0xF00C0E12);
        graphics.outline(x, y, panelWidth, panelHeight, 0x45FFFFFF);
        graphics.centeredText(this.font, this.title, this.width / 2, y + 10, 0xFFF4F6FA);
        graphics.centeredText(this.font, Component.translatable("melodyselector.playlist.name.help"), this.width / 2, y + 24, 0xFF7F8794);

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        // EditBox hides its hint while focused, but the box is focused from the
        // start here, so draw the placeholder ourselves.
        if (this.input != null && this.input.getValue().isEmpty()) {
            graphics.text(this.font, Component.translatable("melodyselector.playlist.name.hint"),
                    this.input.getX() + 6, this.input.getY() + 6, 0xFF5A6270);
        }
    }
}
