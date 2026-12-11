package dev.melodyselector.gui;

import dev.melodyselector.MelodySelector;
import dev.melodyselector.MelodySelectorConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import dev.melodyselector.util.FileOpener;

import java.awt.FileDialog;
import java.awt.Frame;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Import helper: paste a path, use the native file picker, drop files into the
 * mod folder and rescan, or open the folder directly.
 */
public class AddMusicScreen extends Screen {
    private final MusicScreen parent;
    private EditBox pathBox;
    private Component status = Component.translatable("melodyselector.add.hint.path");

    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;

    public AddMusicScreen(MusicScreen parent) {
        super(Component.translatable("melodyselector.add.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.clearWidgets();

        this.panelWidth = Math.min(460, this.width - 40);
        this.panelHeight = 196;
        this.panelLeft = this.width / 2 - this.panelWidth / 2;
        this.panelTop = this.height / 2 - this.panelHeight / 2;

        int inner = this.panelWidth - 32;
        int x = this.panelLeft + 16;

        this.pathBox = this.addRenderableWidget(new EditBox(this.font, x, this.panelTop + 72, inner, 20, Component.translatable("melodyselector.add.path")));
        this.pathBox.setMaxLength(1024);
        this.pathBox.setHint(Component.translatable("melodyselector.add.path.hint"));

        int gap = 6;
        int buttonWidth = (inner - gap * 3) / 4;
        int y = this.panelTop + 100;
        this.addRenderableWidget(Button.builder(Component.translatable("melodyselector.add.import"), b -> this.importPath())
                .bounds(x, y, buttonWidth, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("melodyselector.add.browse"), b -> this.browse())
                .bounds(x + (buttonWidth + gap), y, buttonWidth, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("melodyselector.folder"), b -> this.openFolder())
                .bounds(x + (buttonWidth + gap) * 2, y, buttonWidth, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("melodyselector.add.scan"), b -> this.scan())
                .bounds(x + (buttonWidth + gap) * 3, y, buttonWidth, 20).build());

        this.addRenderableWidget(Button.builder(Component.translatable("melodyselector.done"), b -> this.onClose())
                .bounds(this.width / 2 - 50, this.panelTop + this.panelHeight - 32, 100, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(this.panelLeft, this.panelTop, this.panelLeft + this.panelWidth, this.panelTop + this.panelHeight, 0xC80C0E12);
        graphics.outline(this.panelLeft, this.panelTop, this.panelWidth, this.panelHeight, 0x30FFFFFF);

        graphics.centeredText(this.font, this.title, this.width / 2, this.panelTop + 14, 0xFFF4F6FA);

        int y = this.panelTop + 32;
        for (Component line : this.intro()) {
            graphics.centeredText(this.font, line, this.width / 2, y, 0xFF9AA3AF);
            y += 11;
        }

        graphics.centeredText(this.font, this.status, this.width / 2, this.panelTop + 130, 0xFF7EF0B5);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private List<Component> intro() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("melodyselector.add.intro1"));
        lines.add(Component.translatable("melodyselector.add.intro2"));
        lines.add(Component.translatable("melodyselector.add.intro3"));
        return lines;
    }

    private void importPath() {
        String raw = this.pathBox.getValue().trim();
        if (raw.isEmpty()) {
            this.status = Component.translatable("melodyselector.add.empty");
            return;
        }
        if (raw.startsWith("\"") && raw.endsWith("\"") && raw.length() > 1) {
            raw = raw.substring(1, raw.length() - 1);
        }
        try {
            Path path = Path.of(raw);
            int count = MelodySelector.importPaths(List.of(path));
            this.status = count > 0
                    ? Component.translatable("melodyselector.add.done", count)
                    : Component.translatable("melodyselector.add.failed");
            this.pathBox.setValue("");
        } catch (Exception e) {
            this.status = Component.translatable("melodyselector.add.failed");
            MelodySelector.LOG.warn("[MelodySelector] Import path failed: {}", raw, e);
        }
    }

    private void scan() {
        int count = MelodySelector.scanFolder();
        this.status = count > 0
                ? Component.translatable("melodyselector.add.done", count)
                : Component.translatable("melodyselector.add.nothing");
    }

    private void openFolder() {
        try {
            Path dir = MelodySelectorConfig.tracksDir();
            Files.createDirectories(dir);
            FileOpener.openFolder(dir);
            this.status = Component.translatable("melodyselector.add.hint.path");
        } catch (Exception e) {
            MelodySelector.LOG.warn("[MelodySelector] Could not open folder", e);
        }
    }

    private void browse() {
        Thread thread = new Thread(() -> {
            File[] files = null;
            try {
                Frame frame = new Frame();
                FileDialog dialog = new FileDialog(frame, Component.translatable("melodyselector.add.browse").getString(), FileDialog.LOAD);
                dialog.setMultipleMode(true);
                dialog.setVisible(true);
                files = dialog.getFiles();
                dialog.dispose();
                frame.dispose();
            } catch (Throwable t) {
                MelodySelector.LOG.warn("[MelodySelector] Native file dialog unavailable", t);
            }
            File[] result = files;
            this.minecraft.execute(() -> {
                if (result == null || result.length == 0) {
                    this.status = Component.translatable("melodyselector.add.manual");
                    return;
                }
                List<Path> paths = Arrays.stream(result).map(File::toPath).toList();
                int count = MelodySelector.importPaths(paths);
                this.status = count > 0
                        ? Component.translatable("melodyselector.add.done", count)
                        : Component.translatable("melodyselector.add.failed");
            });
        }, "melodyselector-filedialog");
        thread.setDaemon(true);
        thread.start();
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.parent);
    }
}
