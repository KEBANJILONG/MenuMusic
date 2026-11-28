package dev.menumusic.gui;

import dev.menumusic.CustomTrack;
import dev.menumusic.MenuMusic;
import dev.menumusic.MenuMusicConfig;
import dev.menumusic.Track;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import dev.menumusic.util.FileOpener;

import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * The selection screen: browse every song the game knows about (vanilla,
 * resource packs, other mods and imported files), preview it, apply it to the
 * title screen or to the in-game music.
 */
public class MusicScreen extends Screen {
    private static final int ROW_HEIGHT = 36;
    private static final int PANEL_PADDING = 6;

    private final Screen parent;
    private boolean editingGame;
    private EditBox search;
    private Button tabMenu;
    private Button tabGame;
    private Button previewButton;
    private Button applyButton;
    private Button resetButton;

    private final List<Track> filtered = new ArrayList<>();
    private Track selected;
    private double scroll;
    private int seenVersion = -1;

    private int listX;
    private int listWidth;
    private int listTop;
    private int listBottom;

    public MusicScreen(Screen parent) {
        super(Component.translatable("menumusic.title"));
        this.parent = parent;
        this.selected = MenuMusic.find(this.currentId());
    }

    @Override
    protected void init() {
        this.clearWidgets();
        int contentWidth = Math.min(520, this.width - 40);
        this.listX = this.width / 2 - contentWidth / 2;
        this.listWidth = contentWidth;

        int top = 42;
        this.tabMenu = this.addRenderableWidget(Button.builder(Component.translatable("menumusic.tab.menu"), b -> this.switchTab(false))
                .bounds(this.listX, top, 92, 18).build());
        this.tabGame = this.addRenderableWidget(Button.builder(Component.translatable("menumusic.tab.game"), b -> this.switchTab(true))
                .bounds(this.listX + 96, top, 92, 18).build());

        this.search = this.addRenderableWidget(new EditBox(this.font, this.listX + contentWidth - 160, top, 160, 18, Component.translatable("menumusic.search")));
        this.search.setHint(Component.translatable("menumusic.search.hint"));
        this.search.setResponder(value -> {
            this.scroll = 0;
            this.rebuild();
        });
        if (!this.search.getValue().isEmpty()) {
            this.rebuild();
        }

        this.listTop = top + 26;
        this.listBottom = this.height - 64;

        int buttonY = this.height - 40;
        int gap = 6;
        int[] widths = {58, 70, 70, 70, 78, 50};
        int total = 0;
        for (int w : widths) {
            total += w;
        }
        total += gap * (widths.length - 1);
        int x = this.width / 2 - total / 2;

        this.previewButton = this.addRenderableWidget(Button.builder(Component.translatable("menumusic.preview"), b -> this.togglePreview())
                .bounds(x, buttonY, widths[0], 20).build());
        x += widths[0] + gap;
        this.applyButton = this.addRenderableWidget(Button.builder(Component.translatable("menumusic.apply"), b -> this.applySelected())
                .bounds(x, buttonY, widths[1], 20).build());
        x += widths[1] + gap;
        this.resetButton = this.addRenderableWidget(Button.builder(Component.translatable("menumusic.reset"), b -> this.resetOverride())
                .bounds(x, buttonY, widths[2], 20).build());
        x += widths[2] + gap;
        this.addRenderableWidget(Button.builder(Component.translatable("menumusic.add"), b -> this.minecraft.gui.setScreen(new AddMusicScreen(this)))
                .bounds(x, buttonY, widths[3], 20).build());
        x += widths[3] + gap;
        this.addRenderableWidget(Button.builder(Component.translatable("menumusic.folder"), b -> this.openFolder())
                .bounds(x, buttonY, widths[4], 20).build());
        x += widths[4] + gap;
        this.addRenderableWidget(Button.builder(Component.translatable("menumusic.done"), b -> this.onClose())
                .bounds(x, buttonY, widths[5], 20).build());

        this.rebuild();
        this.updateButtons();
    }

    private String currentId() {
        return this.editingGame ? MenuMusic.config().gameTrack : MenuMusic.config().menuTrack;
    }

    private void switchTab(boolean game) {
        if (this.editingGame == game) {
            return;
        }
        MenuMusic.clearPreview();
        this.editingGame = game;
        this.selected = MenuMusic.find(this.currentId());
        this.scroll = 0;
        this.rebuild();
        this.updateButtons();
    }

    private void rebuild() {
        String query = this.search == null ? "" : this.search.getValue().trim().toLowerCase(Locale.ROOT);
        this.filtered.clear();
        for (Track track : MenuMusic.tracks()) {
            if (!query.isEmpty() && !track.searchText().contains(query)) {
                continue;
            }
            this.filtered.add(track);
        }
        this.scroll = Mth.clamp(this.scroll, 0.0, this.maxScroll());
    }

    private double maxScroll() {
        int content = this.filtered.size() * ROW_HEIGHT;
        int visible = this.listBottom - this.listTop;
        return Math.max(0, content - visible);
    }

    private void updateButtons() {
        if (this.tabMenu == null) {
            return;
        }
        this.tabMenu.setMessage(Component.literal(this.editingGame ? "" : "> ").append(Component.translatable("menumusic.tab.menu")));
        this.tabGame.setMessage(Component.literal(this.editingGame ? "> " : "").append(Component.translatable("menumusic.tab.game")));

        Track preview = MenuMusic.preview();
        boolean previewing = preview != null && this.selected != null && preview.id.equals(this.selected.id);
        this.previewButton.setMessage(previewing ? Component.translatable("menumusic.preview.stop") : Component.translatable("menumusic.preview"));
        this.previewButton.active = this.selected != null;

        this.applyButton.active = this.selected != null && !this.selected.id.equals(this.currentId());
        this.resetButton.active = !this.currentId().isEmpty();
    }

    @Override
    public void tick() {
        if (MenuMusic.catalogVersion() != this.seenVersion) {
            this.seenVersion = MenuMusic.catalogVersion();
            if (this.selected != null) {
                Track refreshed = MenuMusic.find(this.selected.id);
                this.selected = refreshed;
            }
            this.rebuild();
        }
        this.updateButtons();
    }

    private void applySelected() {
        if (this.selected == null) {
            return;
        }
        MenuMusicConfig config = MenuMusic.config();
        if (this.editingGame) {
            config.gameTrack = this.selected.id;
            config.gameEnabled = true;
        } else {
            config.menuTrack = this.selected.id;
            config.menuEnabled = true;
        }
        config.save(MenuMusic.LOG);
        MenuMusic.setPreview(null);
        MenuMusic.restart();
        this.updateButtons();
    }

    private void resetOverride() {
        MenuMusicConfig config = MenuMusic.config();
        if (this.editingGame) {
            config.gameTrack = "";
            config.gameEnabled = false;
        } else {
            config.menuTrack = "";
            config.menuEnabled = false;
        }
        config.save(MenuMusic.LOG);
        MenuMusic.setPreview(null);
        MenuMusic.restart();
        this.selected = null;
        this.updateButtons();
    }

    private void togglePreview() {
        if (this.selected == null) {
            return;
        }
        Track preview = MenuMusic.preview();
        if (preview != null && preview.id.equals(this.selected.id)) {
            MenuMusic.clearPreview();
        } else {
            MenuMusic.setPreview(this.selected);
        }
        this.updateButtons();
    }

    private void openFolder() {
        try {
            Path dir = MenuMusicConfig.tracksDir();
            java.nio.file.Files.createDirectories(dir);
            FileOpener.openFolder(dir);
        } catch (Exception e) {
            MenuMusic.LOG.warn("[MenuMusic] Could not open folder", e);
        }
    }

    @Override
    public void onClose() {
        MenuMusic.clearPreview();
        this.minecraft.gui.setScreen(this.parent);
    }

    // ------------------------------------------------------------- rendering

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int panelTop = this.listTop - PANEL_PADDING;
        int panelBottom = this.listBottom + PANEL_PADDING;
        graphics.fill(this.listX - PANEL_PADDING, panelTop, this.listX + this.listWidth + PANEL_PADDING, panelBottom, 0xC80C0E12);
        graphics.outline(this.listX - PANEL_PADDING, panelTop, this.listWidth + PANEL_PADDING * 2, panelBottom - panelTop, 0x30FFFFFF);

        graphics.centeredText(this.font, this.title, this.width / 2, 12, 0xFFF4F6FA);
        String subtitle = Component.translatable("menumusic.subtitle").getString() + "  \u00b7  by Rix";
        graphics.centeredText(this.font, subtitle, this.width / 2, 25, 0xFF7F8794);

        Track hovered = this.drawRows(graphics, mouseX, mouseY);

        this.drawStatus(graphics);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        if (hovered != null && MenuMusic.config().detailedTooltips) {
            this.drawTooltip(graphics, this.buildTooltip(hovered), mouseX, mouseY);
        }
    }

    /**
     * Renders the metadata card ourselves instead of handing it to the vanilla
     * tooltip renderer: the vanilla box is positioned/sized by the screen and
     * clips the last line on short windows, and it also ignores the list scissor
     * state while a row is hovered.
     */
    private void drawTooltip(GuiGraphicsExtractor graphics, List<Component> lines, int mouseX, int mouseY) {
        int padding = 5;
        int lineHeight = 10;
        int textWidth = 0;
        for (Component line : lines) {
            textWidth = Math.max(textWidth, this.font.width(line));
        }
        int boxWidth = textWidth + padding * 2;
        int boxHeight = lines.size() * lineHeight + padding * 2 + 2;

        int x = mouseX + 12;
        int y = mouseY + 10;
        if (x + boxWidth > this.width - 3) {
            x = mouseX - boxWidth - 8;
        }
        // Prefer opening upwards when there is more room above the cursor, so the
        // card never gets squeezed against the bottom bar on short windows.
        if (y + boxHeight > this.height - 3) {
            int above = mouseY - boxHeight - 8;
            y = above >= 3 ? above : this.height - boxHeight - 3;
        }
        x = Mth.clamp(x, 3, Math.max(3, this.width - boxWidth - 3));
        y = Mth.clamp(y, 3, Math.max(3, this.height - boxHeight - 3));

        graphics.fill(x, y, x + boxWidth, y + boxHeight, 0xF00B0C10);
        graphics.outline(x, y, boxWidth, boxHeight, 0x45FFFFFF);
        int textY = y + padding;
        for (Component line : lines) {
            graphics.text(this.font, line, x + padding, textY, 0xFFFFFFFF);
            textY += lineHeight;
        }
    }

    private void drawStatus(GuiGraphicsExtractor graphics) {
        int y = this.listBottom + 7;
        Track playing = MenuMusic.playing(this.minecraft);
        Component status;
        if (playing != null) {
            status = Component.translatable("menumusic.status.playing", playing.title);
        } else {
            status = Component.translatable("menumusic.status.idle");
        }
        Component count = Component.translatable("menumusic.status.count", this.filtered.size());
        graphics.text(this.font, status, this.listX, y, 0xFF8B93A1);
        graphics.text(this.font, count, this.listX + this.font.width(status) + 8, y, 0xFF6A7280);

        String current = this.currentId();
        Component currentText = current.isEmpty()
                ? Component.translatable("menumusic.status.vanilla")
                : Component.literal(this.trackName(current));
        Component label = Component.translatable("menumusic.status.current", currentText);
        graphics.text(this.font, label, this.listX + this.listWidth - this.font.width(label), y, 0xFF8B93A1);
    }

    private String trackName(String id) {
        Track track = MenuMusic.find(id);
        return track == null ? id : track.title;
    }

    private Track drawRows(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (this.filtered.isEmpty()) {
            graphics.centeredText(this.font, Component.translatable("menumusic.empty"), this.width / 2, (this.listTop + this.listBottom) / 2, 0xFF8B93A1);
            return null;
        }
        Track preview = MenuMusic.preview();
        Track playing = MenuMusic.playing(this.minecraft);
        String currentId = this.currentId();
        Track hovered = null;

        graphics.enableScissor(this.listX - PANEL_PADDING, this.listTop, this.listX + this.listWidth + PANEL_PADDING, this.listBottom);
        int first = (int) (this.scroll / ROW_HEIGHT);
        int last = Math.min(this.filtered.size(), first + (this.listBottom - this.listTop) / ROW_HEIGHT + 2);
        for (int i = first; i < last; i++) {
            Track track = this.filtered.get(i);
            int y = this.listTop + i * ROW_HEIGHT - (int) this.scroll;
            if (y + ROW_HEIGHT < this.listTop || y > this.listBottom) {
                continue;
            }
            boolean isHovered = mouseX >= this.listX && mouseX <= this.listX + this.listWidth && mouseY >= y && mouseY < y + ROW_HEIGHT;
            boolean isSelected = this.selected != null && this.selected.id.equals(track.id);
            boolean isCurrent = track.id.equals(currentId);
            boolean isPreview = preview != null && preview.id.equals(track.id);
            boolean isPlaying = playing != null && playing.id.equals(track.id);

            if (isHovered) {
                graphics.fill(this.listX, y, this.listX + this.listWidth, y + ROW_HEIGHT, 0x22FFFFFF);
            }
            if (isSelected) {
                graphics.fill(this.listX, y, this.listX + this.listWidth, y + ROW_HEIGHT, 0x2A35C98A);
                graphics.fill(this.listX, y, this.listX + 2, y + ROW_HEIGHT, 0xFF45D68F);
            }
            if (isPreview) {
                graphics.fill(this.listX, y, this.listX + this.listWidth, y + ROW_HEIGHT, 0x1A45D68F);
            }
            if (i > first) {
                graphics.fill(this.listX + 26, y, this.listX + this.listWidth - 8, y + 1, 0x18FFFFFF);
            }

            int iconColor = isPlaying ? 0xFF45D68F : isCurrent ? 0xFFB9C4D2 : 0xFF5C646F;
            if (isPlaying) {
                this.drawEqualizer(graphics, this.listX + 8, y + 13, iconColor);
            } else {
                this.drawNote(graphics, this.listX + 8, y + 12, iconColor);
            }

            int textX = this.listX + 26;
            int maxTextWidth = this.listWidth - 26 - 66;
            String title = this.font.plainSubstrByWidth(track.title, maxTextWidth);
            int titleColor = isCurrent ? 0xFF7EF0B5 : 0xFFF2F4F8;
            graphics.text(this.font, title, textX, y + 7, titleColor);

            String artist = track.artist.isEmpty() ? Component.translatable("menumusic.unknown.artist").getString() : track.artist;
            graphics.text(this.font, this.font.plainSubstrByWidth(artist, maxTextWidth), textX, y + 19, 0xFF8B93A1);

            double seconds = MenuMusic.durationOf(track);
            if (seconds > 0) {
                String duration = MenuMusic.describeDuration(seconds);
                graphics.text(this.font, duration, this.listX + this.listWidth - 8 - this.font.width(duration), y + 19, 0xFF6A7280);
            }

            String badge;
            int badgeColor;
            if (track.custom) {
                badge = Component.translatable("menumusic.badge.custom").getString();
                badgeColor = 0xFFE0A85C;
            } else if (!track.version.isEmpty()) {
                badge = track.version;
                badgeColor = 0xFF7FB2FF;
            } else {
                badge = Component.translatable("menumusic.badge.vanilla").getString();
                badgeColor = 0xFF7FB2FF;
            }
            int badgeWidth = this.font.width(badge) + 6;
            int badgeX = this.listX + this.listWidth - 8 - badgeWidth;
            graphics.fill(badgeX, y + 6, badgeX + badgeWidth, y + 16, 0x33000000);
            graphics.text(this.font, badge, badgeX + 3, y + 7, badgeColor);

            if (isHovered) {
                hovered = track;
            }
        }
        graphics.disableScissor();
        this.drawScrollbar(graphics);
        return hovered;
    }

    private void drawScrollbar(GuiGraphicsExtractor graphics) {
        double max = this.maxScroll();
        if (max <= 0) {
            return;
        }
        int trackHeight = this.listBottom - this.listTop;
        int thumbHeight = Math.max(18, (int) (trackHeight * (trackHeight / (double) (this.filtered.size() * ROW_HEIGHT))));
        int thumbY = this.listTop + (int) ((trackHeight - thumbHeight) * (this.scroll / max));
        int x = this.listX + this.listWidth + 2;
        graphics.fill(x, this.listTop, x + 3, this.listBottom, 0x22000000);
        graphics.fill(x, thumbY, x + 3, thumbY + thumbHeight, 0x66FFFFFF);
    }

    private void drawNote(GuiGraphicsExtractor graphics, int x, int y, int color) {
        graphics.fill(x + 3, y, x + 5, y + 9, color);
        graphics.fill(x + 5, y, x + 9, y + 2, color);
        graphics.fill(x, y + 9, x + 5, y + 12, color);
    }

    private void drawEqualizer(GuiGraphicsExtractor graphics, int x, int y, int color) {
        double time = (System.currentTimeMillis() % 900L) / 900.0;
        for (int i = 0; i < 3; i++) {
            double phase = time * Math.PI * 2 + i * 1.6;
            int height = 4 + (int) (5 * (Math.sin(phase) * 0.5 + 0.5));
            graphics.fill(x + i * 4, y + 10 - height, x + i * 4 + 2, y + 10, color);
        }
    }

    // --------------------------------------------------------------- tooltip

    private List<Component> buildTooltip(Track track) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(track.title).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
        if (!track.titleZh.isEmpty()) {
            lines.add(Component.literal(track.titleZh).withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.literal(track.artist.isEmpty() ? Component.translatable("menumusic.unknown.artist").getString() : track.artist)
                .withStyle(ChatFormatting.AQUA));
        lines.add(Component.literal(" "));

        lines.add(this.row("menumusic.tip.category", Component.translatable("menumusic.cat." + track.category).getString()));
        if (track.custom) {
            lines.add(this.row("menumusic.tip.added.personal", this.formatDate(track.addedAt)));
            lines.add(this.row("menumusic.tip.source", Component.translatable("menumusic.source.custom").getString()));
            if (track.size > 0) {
                lines.add(this.row("menumusic.tip.size", String.format(Locale.ROOT, "%.1f MB", track.size / 1048576.0)));
            }
            CustomTrack entry = track.entry;
            if (entry != null && !entry.originalName.isEmpty()) {
                lines.add(this.row("menumusic.tip.original", entry.originalName));
            }
        } else {
            if (!track.version.isEmpty()) {
                lines.add(this.row("menumusic.tip.version", track.version));
            }
            lines.add(this.row("menumusic.tip.added.official", track.date.isEmpty() ? "-" : track.date));
            lines.add(this.row("menumusic.tip.source", Component.translatable("menumusic.source.vanilla").getString()));
        }

        if (!track.usage.isEmpty()) {
            List<String> tags = new ArrayList<>();
            for (String usage : track.usage) {
                tags.add(Component.translatable("menumusic.usage." + usage).getString());
            }
            lines.add(this.row("menumusic.tip.usage", tags.get(0)));
            StringBuilder rest = new StringBuilder();
            for (int i = 1; i < tags.size(); i++) {
                if (rest.length() > 0) {
                    rest.append(" · ");
                }
                rest.append(tags.get(i));
                if (rest.length() > 26) {
                    lines.add(Component.literal("    " + rest).withStyle(ChatFormatting.GRAY));
                    rest.setLength(0);
                }
            }
            if (rest.length() > 0) {
                lines.add(Component.literal("    " + rest).withStyle(ChatFormatting.GRAY));
            }
        } else if (track.custom) {
            lines.add(this.row("menumusic.tip.usage", Component.translatable("menumusic.usage.custom").getString()));
        }

        double seconds = MenuMusic.durationOf(track);
        lines.add(this.row("menumusic.tip.duration", seconds > 0 ? MenuMusic.describeDuration(seconds) : Component.translatable("menumusic.tip.calculating").getString()));
        lines.add(this.row("menumusic.tip.path", track.resourcePath.isEmpty() ? "-" : track.resourcePath));
        if (!track.note.isEmpty()) {
            lines.add(Component.literal(" "));
            for (String part : this.wrap(track.note, 190)) {
                lines.add(Component.literal(part).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
        }
        return lines;
    }

    private Component row(String labelKey, String value) {
        return Component.translatable(labelKey).withStyle(ChatFormatting.GRAY)
                .append(Component.literal(value).withStyle(ChatFormatting.WHITE));
    }

    /** Wraps text so that no line is wider than {@code maxPixels}, which keeps
     *  the vanilla tooltip box from clipping the last line. */
    private List<String> wrap(String text, int maxPixels) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (line.length() > 0 && this.font.width(line.toString() + c) > maxPixels) {
                out.add(line.toString());
                line.setLength(0);
                if (c == ' ') {
                    continue;
                }
            }
            line.append(c);
        }
        if (line.length() > 0) {
            out.add(line.toString());
        }
        return out;
    }

    private String formatDate(long millis) {
        if (millis <= 0) {
            return "-";
        }
        return new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date(millis));
    }

    // ---------------------------------------------------------------- events

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        int index = this.indexAt(event.x(), event.y());
        if (index < 0) {
            return false;
        }
        Track track = this.filtered.get(index);
        this.selected = track;
        if (doubleClick) {
            this.applySelected();
        } else {
            MenuMusic.setPreview(track);
        }
        this.updateButtons();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= this.listX - PANEL_PADDING && mouseX <= this.listX + this.listWidth + PANEL_PADDING
                && mouseY >= this.listTop && mouseY <= this.listBottom) {
            this.scroll = Mth.clamp(this.scroll - scrollY * 24.0, 0.0, this.maxScroll());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private int indexAt(double mouseX, double mouseY) {
        if (mouseX < this.listX || mouseX > this.listX + this.listWidth || mouseY < this.listTop || mouseY >= this.listBottom) {
            return -1;
        }
        int index = (int) ((mouseY - this.listTop + this.scroll) / ROW_HEIGHT);
        return index >= 0 && index < this.filtered.size() ? index : -1;
    }
}
