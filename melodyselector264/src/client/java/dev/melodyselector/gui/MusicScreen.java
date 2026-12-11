package dev.melodyselector.gui;

import dev.melodyselector.CustomTrack;
import dev.melodyselector.MelodySelector;
import dev.melodyselector.MelodySelectorConfig;
import dev.melodyselector.Playlist;
import dev.melodyselector.PlaylistPlayer;
import dev.melodyselector.Track;
import dev.melodyselector.util.FileOpener;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundSource;
import com.mojang.blaze3d.platform.InputConstants;

import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * The selection screen: browse every song the game knows about (vanilla,
 * resource packs, other mods and imported files), preview it, apply it to the
 * title screen or to the in-game music, and manage playlists with a transport
 * bar at the bottom.
 */
public class MusicScreen extends Screen {
    private static final int LIBRARY_ROW = 36;
    private static final int PLAYLIST_ROW = 32;
    private static final int PANEL_PADDING = 6;
    private static final int TRANSPORT = 14;

    private enum Tab {
        MENU, GAME, PLAYLIST
    }

    private final Screen parent;
    private Tab tab = Tab.MENU;

    private EditBox search;
    private Button tabMenu;
    private Button tabGame;
    private Button tabPlaylist;
    private Button listPrev;
    private Button listNext;
    private Button listNew;
    private Button listRename;
    private Button listDelete;
    private Button bindMenu;
    private Button bindGame;
    private Button actionPrimary;
    private Button actionSecond;
    private Button actionThird;
    private Button actionFourth;
    private Button actionAdd;
    private Button actionDone;

    private final List<Track> filtered = new ArrayList<>();
    private final List<String> playlistRows = new ArrayList<>();
    private Track selected;
    private int selectedSlot = -1;
    private Track hovered;
    private double scroll;
    private int seenVersion = -1;
    private String message;
    private long messageAt;

    private int tabsEnd;
    private int selectorX;
    private int selectorWidth;
    private int tabY;
    private int listX;
    private int listWidth;
    private int listTop;
    private int listBottom;
    private int playerTop;
    private int playerBottom;
    private int buttonY;

    private int prevX;
    private int playX;
    private int nextX;
    private int transportY;
    private int modeX;
    private int modeY;
    private int modeW;
    private int modeH;
    private int volumeX;
    private int volumeY;
    private int volumeW;
    private int volumeH;
    private boolean draggingVolume;
    private boolean draggingProgress;
    /** 0..1 preview while the player drags the progress bar; -1 when idle. */
    private double progressPreview = -1;

    public MusicScreen(Screen parent) {
        super(Component.translatable("melodyselector.title"));
        this.parent = parent;
        // While in a world the in-game tab is what people open this screen for.
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null && minecraft.player != null) {
            this.tab = Tab.GAME;
        }
        this.selected = MelodySelector.find(this.currentId());
    }

    // ---------------------------------------------------------------- layout

    @Override
    protected void init() {
        this.clearWidgets();
        this.layout();

        int x = this.listX;
        this.tabMenu = this.addRenderableWidget(Button.builder(Component.translatable("melodyselector.tab.menu"), b -> this.setTab(Tab.MENU))
                .bounds(x, this.tabY, this.tabWidth("melodyselector.tab.menu"), 18).build());
        x += this.tabMenu.getWidth() + 4;
        this.tabGame = this.addRenderableWidget(Button.builder(Component.translatable("melodyselector.tab.game"), b -> this.setTab(Tab.GAME))
                .bounds(x, this.tabY, this.tabWidth("melodyselector.tab.game"), 18).build());
        x += this.tabGame.getWidth() + 4;
        this.tabPlaylist = this.addRenderableWidget(Button.builder(Component.translatable("melodyselector.tab.playlist"), b -> this.setTab(Tab.PLAYLIST))
                .bounds(x, this.tabY, this.tabWidth("melodyselector.tab.playlist"), 18).build());
        this.tabsEnd = x + this.tabPlaylist.getWidth();

        this.search = this.addRenderableWidget(new EditBox(this.font, this.listX + this.listWidth - 156, this.tabY, 156, 18, Component.translatable("melodyselector.search")));
        this.search.setHint(Component.translatable("melodyselector.search.hint"));
        this.search.setResponder(value -> {
            this.scroll = 0;
            this.refreshRows();
        });

        int selX = this.tabsEnd + 8;
        // Keep the selector compact instead of stretching it across the whole row.
        int selWidth = Math.max(120, Math.min(200, this.listX + this.listWidth - selX));
        this.selectorX = selX;
        this.selectorWidth = selWidth;
        this.listPrev = this.addRenderableWidget(Button.builder(Component.literal("<"), b -> this.cyclePlaylist(-1))
                .bounds(selX, this.tabY, 14, 18).build());
        this.listNext = this.addRenderableWidget(Button.builder(Component.literal(">"), b -> this.cyclePlaylist(1))
                .bounds(selX + selWidth - 14, this.tabY, 14, 18).build());

        int row2 = this.tabY + 24;
        int editWidth = Math.max(34, this.font.width(Component.translatable("melodyselector.playlist.rename")) + 8);
        this.listNew = this.addRenderableWidget(Button.builder(Component.translatable("melodyselector.playlist.create"), b -> this.createPlaylist())
                .bounds(this.listX, row2, editWidth, 16).build());
        this.listRename = this.addRenderableWidget(Button.builder(Component.translatable("melodyselector.playlist.rename"), b -> this.renamePlaylist())
                .bounds(this.listX + editWidth + 4, row2, editWidth, 16).build());
        this.listDelete = this.addRenderableWidget(Button.builder(Component.translatable("melodyselector.playlist.delete"), b -> this.deletePlaylist())
                .bounds(this.listX + (editWidth + 4) * 2, row2, editWidth, 16).build());

        int bindWidth = Math.max(58, this.font.width(Component.literal("\u2713 ").append(Component.translatable("melodyselector.playlist.bind.menu"))) + 10);
        this.bindMenu = this.addRenderableWidget(Button.builder(Component.translatable("melodyselector.playlist.bind.menu"), b -> this.toggleBind(true))
                .bounds(this.listX + this.listWidth - bindWidth * 2 - 4, row2, bindWidth, 16).build());
        this.bindGame = this.addRenderableWidget(Button.builder(Component.translatable("melodyselector.playlist.bind.game"), b -> this.toggleBind(false))
                .bounds(this.listX + this.listWidth - bindWidth, row2, bindWidth, 16).build());

        // Size every button from its longest possible label so translations never
        // get clipped, then only shrink when the window is genuinely too narrow.
        String[] longest = {
                "melodyselector.preview.stop",
                "melodyselector.playlist.add.to",
                "melodyselector.apply",
                "melodyselector.reset",
                "melodyselector.add",
                "melodyselector.done"
        };
        int[] widths = new int[longest.length];
        for (int i = 0; i < longest.length; i++) {
            widths[i] = Math.max(34, this.font.width(Component.translatable(longest[i])) + 10);
        }
        int gap = 4;
        int total = gap * (widths.length - 1);
        for (int width : widths) {
            total += width;
        }
        // Never let the action row run off the window on small GUI scales.
        int available = this.width - 12;
        if (total > available) {
            int flexible = 0;
            int fixed = gap * (widths.length - 1);
            for (int i = 0; i < 4; i++) {
                flexible += widths[i];
            }
            fixed += widths[4] + widths[5];
            int budget = Math.max(4 * 34, available - fixed);
            double factor = budget / (double) flexible;
            for (int i = 0; i < 4; i++) {
                widths[i] = Math.max(34, (int) (widths[i] * factor));
            }
            total = fixed;
            for (int i = 0; i < 4; i++) {
                total += widths[i];
            }
        }
        int buttonX = this.width / 2 - total / 2;
        this.actionPrimary = this.addRenderableWidget(Button.builder(Component.empty(), b -> this.primaryAction())
                .bounds(buttonX, this.buttonY, widths[0], 18).build());
        buttonX += widths[0] + gap;
        this.actionSecond = this.addRenderableWidget(Button.builder(Component.empty(), b -> this.secondAction())
                .bounds(buttonX, this.buttonY, widths[1], 18).build());
        buttonX += widths[1] + gap;
        this.actionThird = this.addRenderableWidget(Button.builder(Component.empty(), b -> this.thirdAction())
                .bounds(buttonX, this.buttonY, widths[2], 18).build());
        buttonX += widths[2] + gap;
        this.actionFourth = this.addRenderableWidget(Button.builder(Component.empty(), b -> this.fourthAction())
                .bounds(buttonX, this.buttonY, widths[3], 18).build());
        buttonX += widths[3] + gap;
        this.actionAdd = this.addRenderableWidget(Button.builder(Component.translatable("melodyselector.add"), b -> this.minecraft.gui.setScreen(new AddMusicScreen(this)))
                .bounds(buttonX, this.buttonY, widths[4], 18).build());
        buttonX += widths[4] + gap;
        this.actionDone = this.addRenderableWidget(Button.builder(Component.translatable("melodyselector.done"), b -> this.onClose())
                .bounds(buttonX, this.buttonY, widths[5], 18).build());

        this.applyTab();
        this.refreshRows();
        this.updateButtons();
    }

    private int tabWidth(String key) {
        // The active tab is prefixed with "> " — reserve room for it so the arrow
        // never ends up hidden behind the button border.
        int text = this.font.width(Component.literal("> ").append(Component.translatable(key)));
        return Math.max(54, text + 14);
    }

    private void layout() {
        int content = Math.max(300, Math.min(620, this.width - 32));
        this.listX = this.width / 2 - content / 2;
        this.listWidth = content;
        this.tabY = 30;

        int barHeight = this.height < 300 ? 44 : 50;
        int buttons = this.height - 22;
        int bottom = buttons - 5;
        int top = bottom - barHeight;
        int listStart = this.tab == Tab.PLAYLIST ? this.tabY + 44 : this.tabY + 24;
        if (top < listStart + 54) {
            top = listStart + 54;
            bottom = top + barHeight;
            buttons = bottom + 5;
        }
        this.buttonY = buttons;
        this.playerTop = top;
        this.playerBottom = bottom;
        this.listTop = listStart;
        this.listBottom = top - 6;

        boolean compact = barHeight < 48;
        this.transportY = this.playerTop + (compact ? 11 : 14);
        this.prevX = this.listX + 8;
        this.playX = this.listX + 30;
        this.nextX = this.playX + 22;
        this.modeX = this.listX + 8;
        this.modeY = this.playerTop + (compact ? 26 : 32);
        int modeWidth = 40;
        for (PlaylistPlayer.RepeatMode value : PlaylistPlayer.RepeatMode.values()) {
            modeWidth = Math.max(modeWidth, this.font.width(Component.translatable("melodyselector.mode." + value.key())) + 8);
        }
        this.modeW = modeWidth;
        this.modeH = 14;
        this.volumeX = this.modeX + this.modeW + 10;
        this.volumeY = this.modeY + 4;
        this.volumeW = 62;
        this.volumeH = 8;
    }

    private void setTab(Tab next) {
        if (this.tab == next) {
            return;
        }
        MelodySelector.clearPreview();
        this.tab = next;
        this.scroll = 0;
        this.selectedSlot = -1;
        this.layout();
        this.applyTab();
        this.refreshRows();
        this.updateButtons();
    }

    private void applyTab() {
        boolean playlist = this.tab == Tab.PLAYLIST;
        if (this.search != null) {
            if (playlist && this.search.isFocused()) {
                this.setFocused(null);
            }
            this.search.setVisible(!playlist);
        }
        this.listPrev.setVisible(playlist);
        this.listNext.setVisible(playlist);
        this.listNew.setVisible(playlist);
        this.listRename.setVisible(playlist);
        this.listDelete.setVisible(playlist);
        this.bindMenu.setVisible(playlist);
        this.bindGame.setVisible(playlist);

        this.tabMenu.setMessage(prefix(this.tab == Tab.MENU).append(Component.translatable("melodyselector.tab.menu")));
        this.tabGame.setMessage(prefix(this.tab == Tab.GAME).append(Component.translatable("melodyselector.tab.game")));
        this.tabPlaylist.setMessage(prefix(playlist).append(Component.translatable("melodyselector.tab.playlist")));
    }

    private static MutableComponent prefix(boolean active) {
        return Component.literal(active ? "> " : "");
    }

    // ------------------------------------------------------------------ state

    private String currentId() {
        return this.tab == Tab.GAME ? MelodySelector.config().gameTrack : MelodySelector.config().menuTrack;
    }

    private Playlist shownPlaylist() {
        return MelodySelector.config().shownPlaylist();
    }

    private int rowHeight() {
        return this.tab == Tab.PLAYLIST ? PLAYLIST_ROW : LIBRARY_ROW;
    }

    private int rowCount() {
        return this.tab == Tab.PLAYLIST ? this.playlistRows.size() : this.filtered.size();
    }

    private void refreshRows() {
        this.filtered.clear();
        this.playlistRows.clear();
        if (this.tab == Tab.PLAYLIST) {
            this.playlistRows.addAll(this.shownPlaylist().tracks);
        } else {
            String query = this.search == null ? "" : this.search.getValue().trim().toLowerCase(Locale.ROOT);
            for (Track track : MelodySelector.tracks()) {
                if (!query.isEmpty() && !track.searchText().contains(query)) {
                    continue;
                }
                this.filtered.add(track);
            }
        }
        this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll()));
    }

    private double maxScroll() {
        int content = this.rowCount() * this.rowHeight();
        int visible = this.listBottom - this.listTop;
        return Math.max(0, content - visible);
    }

    private void updateButtons() {
        if (this.actionPrimary == null) {
            return;
        }
        MelodySelectorConfig config = MelodySelector.config();
        boolean playlist = this.tab == Tab.PLAYLIST;
        Playlist shown = this.shownPlaylist();

        if (playlist) {
            this.actionPrimary.setMessage(Component.translatable("melodyselector.playlist.play"));
            this.actionPrimary.active = this.selectedSlot >= 0;
            this.actionSecond.setMessage(Component.translatable("melodyselector.playlist.up"));
            this.actionSecond.active = shown.editable() && this.selectedSlot > 0;
            this.actionThird.setMessage(Component.translatable("melodyselector.playlist.down"));
            this.actionThird.active = shown.editable() && this.selectedSlot >= 0 && this.selectedSlot < this.playlistRows.size() - 1;
            this.actionFourth.setMessage(Component.translatable("melodyselector.playlist.remove"));
            this.actionFourth.active = shown.editable() && this.selectedSlot >= 0;
        } else {
            Track preview = MelodySelector.preview();
            boolean previewing = preview != null && this.selected != null && preview.id.equals(this.selected.id);
            this.actionPrimary.setMessage(Component.translatable(previewing ? "melodyselector.preview.stop" : "melodyselector.preview"));
            this.actionPrimary.active = this.selected != null;
            this.actionSecond.setMessage(Component.translatable("melodyselector.playlist.add.to"));
            this.actionSecond.active = this.selected != null && shown.editable();
            this.actionThird.setMessage(Component.translatable("melodyselector.apply"));
            this.actionThird.active = this.selected != null && !this.selected.id.equals(this.currentId());
            this.actionFourth.setMessage(Component.translatable("melodyselector.reset"));
            this.actionFourth.active = !this.currentId().isEmpty() || !this.boundFor(this.tab).isEmpty();
        }

        this.listPrev.active = config.playlists.size() > 1;
        this.listNext.active = config.playlists.size() > 1;
        this.listRename.active = !shown.isBuiltin();
        this.listDelete.active = !shown.isBuiltin();
        this.bindMenu.setMessage(Component.literal(config.drivesMenu(shown) ? "\u2713 " : "").append(Component.translatable("melodyselector.playlist.bind.menu")));
        this.bindGame.setMessage(Component.literal(config.drivesGame(shown) ? "\u2713 " : "").append(Component.translatable("melodyselector.playlist.bind.game")));
    }

    private String boundFor(Tab which) {
        MelodySelectorConfig config = MelodySelector.config();
        if (which == Tab.GAME) {
            return config.gameEnabled ? config.gamePlaylist : "";
        }
        return config.menuEnabled ? config.menuPlaylist : "";
    }

    @Override
    public void tick() {
        if (MelodySelector.catalogVersion() != this.seenVersion) {
            this.seenVersion = MelodySelector.catalogVersion();
            if (this.selected != null) {
                this.selected = MelodySelector.find(this.selected.id);
            }
            this.refreshRows();
        }
        this.updateButtons();
    }

    // ---------------------------------------------------------------- actions

    private void primaryAction() {
        if (this.tab == Tab.PLAYLIST) {
            this.playSlot();
        } else {
            this.togglePreview();
        }
    }

    private void secondAction() {
        if (this.tab == Tab.PLAYLIST) {
            this.moveSlot(-1);
        } else {
            this.addToPlaylist();
        }
    }

    private void thirdAction() {
        if (this.tab == Tab.PLAYLIST) {
            this.moveSlot(1);
        } else {
            this.applySelected();
        }
    }

    private void fourthAction() {
        if (this.tab == Tab.PLAYLIST) {
            this.removeSlot();
        } else {
            this.resetOverride();
        }
    }

    private void applySelected() {
        if (this.selected == null) {
            return;
        }
        MelodySelectorConfig config = MelodySelector.config();
        if (this.tab == Tab.GAME) {
            config.gameTrack = this.selected.id;
            config.gameEnabled = true;
            config.gamePlaylist = "";
        } else {
            config.menuTrack = this.selected.id;
            config.menuEnabled = true;
            config.menuPlaylist = "";
        }
        config.save(MelodySelector.LOG);
        MelodySelector.setPreview(null);
        MelodySelector.restart();
        this.notify(Component.translatable("melodyselector.message.applied", this.selected.displayTitle()));
        this.updateButtons();
    }

    private void resetOverride() {
        MelodySelectorConfig config = MelodySelector.config();
        if (this.tab == Tab.GAME) {
            config.gameTrack = "";
            config.gameEnabled = false;
            config.gamePlaylist = "";
        } else {
            config.menuTrack = "";
            config.menuEnabled = false;
            config.menuPlaylist = "";
        }
        config.save(MelodySelector.LOG);
        MelodySelector.setPreview(null);
        MelodySelector.restart();
        this.selected = null;
        this.notify(Component.translatable("melodyselector.message.vanilla"));
        this.updateButtons();
    }

    private void togglePreview() {
        if (this.selected == null) {
            return;
        }
        Track preview = MelodySelector.preview();
        if (preview != null && preview.id.equals(this.selected.id)) {
            MelodySelector.clearPreview();
        } else {
            MelodySelector.setPreview(this.selected);
        }
        this.updateButtons();
    }

    private void addToPlaylist() {
        if (this.selected == null) {
            return;
        }
        Playlist playlist = this.shownPlaylist();
        if (!playlist.editable()) {
            this.notify(Component.translatable("melodyselector.message.readonly"));
            return;
        }
        if (!playlist.add(this.selected.id)) {
            this.notify(Component.translatable("melodyselector.message.duplicate"));
            return;
        }
        MelodySelector.config().save(MelodySelector.LOG);
        if (playlist.id.equals(PlaylistPlayer.loadedPlaylist())) {
            PlaylistPlayer.reload();
        }
        this.refreshRows();
        this.notify(Component.translatable("melodyselector.message.added", playlist.displayName(), playlist.tracks.size()));
    }

    private void playSlot() {
        if (this.selectedSlot < 0) {
            return;
        }
        Playlist playlist = this.shownPlaylist();
        MelodySelectorConfig config = MelodySelector.config();
        // Pressing play means "use this list now": bind it to whichever screen we are on,
        // otherwise nothing would be audible because the list is not the active source.
        boolean inGame = this.minecraft.player != null;
        if (inGame && !playlist.id.equals(config.gamePlaylist)) {
            config.gamePlaylist = playlist.id;
            config.gameEnabled = true;
            config.save(MelodySelector.LOG);
        } else if (!inGame && !playlist.id.equals(config.menuPlaylist)) {
            config.menuPlaylist = playlist.id;
            config.menuEnabled = true;
            config.save(MelodySelector.LOG);
        }
        PlaylistPlayer.start(playlist.id, this.selectedSlot);
        MelodySelector.clearPreview();
        this.notify(Component.translatable("melodyselector.message.playing", playlist.displayName()));
        this.updateButtons();
    }

    private void moveSlot(int delta) {
        Playlist playlist = this.shownPlaylist();
        if (!playlist.editable() || this.selectedSlot < 0) {
            return;
        }
        int target = this.selectedSlot + delta;
        if (target < 0 || target >= playlist.tracks.size()) {
            return;
        }
        playlist.move(this.selectedSlot, target);
        this.selectedSlot = target;
        MelodySelector.config().save(MelodySelector.LOG);
        PlaylistPlayer.reload();
        this.refreshRows();
        this.updateButtons();
    }

    private void removeSlot() {
        Playlist playlist = this.shownPlaylist();
        if (!playlist.editable() || this.selectedSlot < 0 || this.selectedSlot >= this.playlistRows.size()) {
            return;
        }
        String id = this.playlistRows.remove(this.selectedSlot);
        playlist.remove(id);
        if (this.selectedSlot >= this.playlistRows.size()) {
            this.selectedSlot = this.playlistRows.size() - 1;
        }
        MelodySelector.config().save(MelodySelector.LOG);
        PlaylistPlayer.reload();
        this.refreshRows();
        this.notify(Component.translatable("melodyselector.message.removed"));
        this.updateButtons();
    }

    private void cyclePlaylist(int direction) {
        List<Playlist> playlists = MelodySelector.config().playlists;
        if (playlists.size() < 2) {
            return;
        }
        int current = 0;
        for (int i = 0; i < playlists.size(); i++) {
            if (playlists.get(i).id.equals(this.shownPlaylist().id)) {
                current = i;
                break;
            }
        }
        int next = Math.floorMod(current + direction, playlists.size());
        MelodySelector.config().currentPlaylist = playlists.get(next).id;
        MelodySelector.config().save(MelodySelector.LOG);
        this.selectedSlot = -1;
        this.scroll = 0;
        this.refreshRows();
        this.updateButtons();
    }

    private void createPlaylist() {
        this.minecraft.gui.setScreen(new PlaylistNameScreen(this, "", name -> {
            Playlist playlist = MelodySelector.config().createPlaylist(name);
            MelodySelector.config().currentPlaylist = playlist.id;
            MelodySelector.config().save(MelodySelector.LOG);
            this.refreshRows();
            this.updateButtons();
        }));
    }

    private void renamePlaylist() {
        Playlist playlist = this.shownPlaylist();
        if (playlist.isBuiltin()) {
            return;
        }
        this.minecraft.gui.setScreen(new PlaylistNameScreen(this, playlist.name, name -> {
            playlist.name = name;
            MelodySelector.config().save(MelodySelector.LOG);
            this.updateButtons();
        }));
    }

    private void deletePlaylist() {
        Playlist playlist = this.shownPlaylist();
        if (playlist.isBuiltin()) {
            return;
        }
        MelodySelector.config().deletePlaylist(playlist);
        MelodySelector.config().save(MelodySelector.LOG);
        if (playlist.id.equals(PlaylistPlayer.loadedPlaylist())) {
            PlaylistPlayer.reload();
        }
        this.selectedSlot = -1;
        this.refreshRows();
        this.updateButtons();
        this.notify(Component.translatable("melodyselector.message.deleted"));
    }

    private void toggleBind(boolean menu) {
        MelodySelectorConfig config = MelodySelector.config();
        Playlist playlist = this.shownPlaylist();
        String bound = menu ? config.menuPlaylist : config.gamePlaylist;
        if (playlist.id.equals(bound)) {
            if (menu) {
                config.menuPlaylist = "";
            } else {
                config.gamePlaylist = "";
            }
        } else if (menu) {
            config.menuPlaylist = playlist.id;
            config.menuEnabled = true;
        } else {
            config.gamePlaylist = playlist.id;
            config.gameEnabled = true;
        }
        config.save(MelodySelector.LOG);
        MelodySelector.restart();
        this.updateButtons();
    }

    private void openFolder() {
        try {
            Path dir = MelodySelectorConfig.tracksDir();
            java.nio.file.Files.createDirectories(dir);
            FileOpener.openFolder(dir);
        } catch (Exception e) {
            MelodySelector.LOG.warn("[MelodySelector] Could not open folder", e);
        }
    }

    private void notify(Component text) {
        this.message = text.getString();
        this.messageAt = System.currentTimeMillis();
    }

    @Override
    public void onClose() {
        MelodySelector.clearPreview();
        this.minecraft.gui.setScreen(this.parent);
    }

    // ------------------------------------------------------------- rendering

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        graphics.centeredText(this.font, this.title, this.width / 2, 8, 0xFFF4F6FA);
        String subtitle = Component.translatable("melodyselector.subtitle").getString() + "  \u00b7  by Rix";
        graphics.centeredText(this.font, subtitle, this.width / 2, 20, 0xFF7F8794);

        if (this.tab == Tab.PLAYLIST) {
            Playlist shown = this.shownPlaylist();
            int left = this.selectorX + 16;
            int right = this.selectorX + this.selectorWidth - 16;
            String name = this.font.plainSubstrByWidth(shown.displayName(), Math.max(10, right - left));
            graphics.centeredText(this.font, name, (left + right) / 2, this.tabY + 5, 0xFFF2F4F8);
        }

        int panelTop = this.listTop - PANEL_PADDING;
        graphics.fill(this.listX - PANEL_PADDING, panelTop, this.listX + this.listWidth + PANEL_PADDING, this.listBottom + PANEL_PADDING, 0xC80C0E12);
        graphics.outline(this.listX - PANEL_PADDING, panelTop, this.listWidth + PANEL_PADDING * 2, this.listBottom + PANEL_PADDING - panelTop, 0x30FFFFFF);

        this.drawRows(graphics, mouseX, mouseY);
        this.drawPlayer(graphics, mouseX, mouseY);
        super.extractRenderState(graphics);

        if (this.hovered != null && MelodySelector.config().detailedTooltips) {
            this.drawTooltip(graphics, this.buildTooltip(this.hovered), mouseX, mouseY);
        }
    }

    private void drawRows(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        this.hovered = null;
        int rowHeight = this.rowHeight();
        int count = this.rowCount();
        if (count == 0) {
            Component hint = this.tab == Tab.PLAYLIST
                    ? Component.translatable("melodyselector.playlist.empty")
                    : Component.translatable("melodyselector.empty");
            graphics.centeredText(this.font, hint, this.width / 2, (this.listTop + this.listBottom) / 2 - 4, 0xFF8B93A1);
            return;
        }
        graphics.enableScissor(this.listX - PANEL_PADDING, this.listTop, this.listX + this.listWidth + PANEL_PADDING, this.listBottom);
        int first = (int) (this.scroll / rowHeight);
        int visible = (this.listBottom - this.listTop) / rowHeight + 2;
        for (int i = first; i < Math.min(count, first + visible); i++) {
            int y = this.listTop + i * rowHeight - (int) this.scroll;
            if (y + rowHeight < this.listTop || y > this.listBottom) {
                continue;
            }
            boolean inList = mouseX >= this.listX && mouseX <= this.listX + this.listWidth && mouseY >= this.listTop && mouseY < this.listBottom;
            boolean isHovered = inList && mouseY >= y && mouseY < y + rowHeight;
            if (this.tab == Tab.PLAYLIST) {
                this.drawPlaylistRow(graphics, i, y, rowHeight, isHovered);
            } else {
                this.drawLibraryRow(graphics, i, y, rowHeight, isHovered);
            }
        }
        graphics.disableScissor();
        this.drawScrollbar(graphics);
    }

    private void drawLibraryRow(GuiGraphicsExtractor graphics, int i, int y, int rowHeight, boolean isHovered) {
        Track track = this.filtered.get(i);
        boolean isSelected = this.selected != null && this.selected.id.equals(track.id);
        Track preview = MelodySelector.preview();
        boolean isPreview = preview != null && preview.id.equals(track.id);
        Track playing = MelodySelector.playing(this.minecraft);
        boolean isPlaying = playing != null && playing.id.equals(track.id);
        boolean isCurrent = track.id.equals(this.currentId());

        if (isHovered) {
            graphics.fill(this.listX, y, this.listX + this.listWidth, y + rowHeight, 0x22FFFFFF);
        }
        if (isPreview) {
            graphics.fill(this.listX, y, this.listX + this.listWidth, y + rowHeight, 0x1A45D68F);
        }
        if (isSelected) {
            graphics.fill(this.listX, y, this.listX + this.listWidth, y + rowHeight, 0x2A35C98A);
            graphics.fill(this.listX, y, this.listX + 2, y + rowHeight, 0xFF45D68F);
        }
        if (i > 0) {
            graphics.fill(this.listX + 26, y, this.listX + this.listWidth - 8, y + 1, 0x18FFFFFF);
        }

        int iconColor = isPlaying ? 0xFF45D68F : isCurrent ? 0xFFB9C4D2 : 0xFF5C646F;
        if (isPlaying) {
            this.drawEqualizer(graphics, this.listX + 8, y + 11, iconColor);
        } else {
            this.drawNote(graphics, this.listX + 8, y + 10, iconColor);
        }

        int textX = this.listX + 26;
        boolean favorite = MelodySelector.config().isFavorite(track.id);
        int maxTextWidth = this.listWidth - 26 - 86;
        String title = this.font.plainSubstrByWidth(track.title, maxTextWidth);
        graphics.text(this.font, title, textX, y + 6, isCurrent ? 0xFF7EF0B5 : 0xFFF2F4F8);

        String artist = track.artist.isEmpty() ? Component.translatable("melodyselector.unknown.artist").getString() : track.artist;
        graphics.text(this.font, this.font.plainSubstrByWidth(artist, maxTextWidth), textX, y + 18, 0xFF8B93A1);

        double seconds = MelodySelector.durationOf(track);
        if (seconds > 0) {
            String duration = MelodySelector.describeDuration(seconds);
            graphics.text(this.font, duration, this.listX + this.listWidth - 26 - this.font.width(duration), y + 18, 0xFF6A7280);
        }

        String badge;
        int badgeColor;
        if (track.custom) {
            badge = Component.translatable("melodyselector.badge.custom").getString();
            badgeColor = 0xFFE0A85C;
        } else if (!track.version.isEmpty()) {
            badge = track.version;
            badgeColor = 0xFF7FB2FF;
        } else {
            badge = Component.translatable("melodyselector.badge.vanilla").getString();
            badgeColor = 0xFF7FB2FF;
        }
        int badgeWidth = this.font.width(badge) + 6;
        int badgeX = this.listX + this.listWidth - 24 - badgeWidth;
        graphics.fill(badgeX, y + 5, badgeX + badgeWidth, y + 15, 0x33000000);
        graphics.text(this.font, badge, badgeX + 3, y + 6, badgeColor);

        this.drawHeart(graphics, this.listX + this.listWidth - 18, y + 13, favorite);

        if (isHovered) {
            this.hovered = track;
        }
    }

    private void drawPlaylistRow(GuiGraphicsExtractor graphics, int i, int y, int rowHeight, boolean isHovered) {
        String id = this.playlistRows.get(i);
        Track track = MelodySelector.find(id);
        boolean playing = PlaylistPlayer.active() && PlaylistPlayer.index() == i
                && PlaylistPlayer.loadedPlaylist().equals(this.shownPlaylist().id);
        boolean isSelected = this.selectedSlot == i;

        if (isHovered) {
            graphics.fill(this.listX, y, this.listX + this.listWidth, y + rowHeight, 0x22FFFFFF);
        }
        if (isSelected) {
            graphics.fill(this.listX, y, this.listX + this.listWidth, y + rowHeight, 0x2A35C98A);
            graphics.fill(this.listX, y, this.listX + 2, y + rowHeight, 0xFF45D68F);
        }
        if (i > 0) {
            graphics.fill(this.listX + 26, y, this.listX + this.listWidth - 8, y + 1, 0x18FFFFFF);
        }

        String slot = String.format(Locale.ROOT, "%02d", i + 1);
        graphics.text(this.font, slot, this.listX + 8, y + 10, playing ? 0xFF45D68F : 0xFF5C646F);
        if (playing) {
            this.drawEqualizer(graphics, this.listX + 24, y + 8, 0xFF45D68F);
        }

        int textX = this.listX + 38;
        int maxTextWidth = this.listWidth - 38 - 70;
        String title = track == null ? id : track.title;
        int color = track == null ? 0xFFE06C6C : playing ? 0xFF7EF0B5 : 0xFFF2F4F8;
        graphics.text(this.font, this.font.plainSubstrByWidth(title, maxTextWidth), textX, y + 5, color);
        if (track != null) {
            String artist = track.artist.isEmpty() ? Component.translatable("melodyselector.unknown.artist").getString() : track.artist;
            graphics.text(this.font, this.font.plainSubstrByWidth(artist, maxTextWidth), textX, y + 16, 0xFF8B93A1);
            double seconds = MelodySelector.durationOf(track);
            if (seconds > 0) {
                String duration = MelodySelector.describeDuration(seconds);
                graphics.text(this.font, duration, this.listX + this.listWidth - 64 - this.font.width(duration), y + 16, 0xFF6A7280);
            }
        } else {
            graphics.text(this.font, Component.translatable("melodyselector.playlist.missing"), textX, y + 16, 0xFFB46A6A);
        }

        if (this.shownPlaylist().editable()) {
            this.drawArrow(graphics, this.listX + this.listWidth - 56, y + 10, false, 0xFF9AA4B2);
            this.drawArrow(graphics, this.listX + this.listWidth - 36, y + 10, true, 0xFF9AA4B2);
            this.drawCross(graphics, this.listX + this.listWidth - 18, y + 9, 0xFF9AA4B2);
        }

        if (isHovered && track != null) {
            this.hovered = track;
        }
    }

    private void drawScrollbar(GuiGraphicsExtractor graphics) {
        double max = this.maxScroll();
        if (max <= 0) {
            return;
        }
        int trackHeight = this.listBottom - this.listTop;
        int content = this.rowCount() * this.rowHeight();
        int thumbHeight = Math.max(18, (int) (trackHeight * (trackHeight / (double) content)));
        int thumbY = this.listTop + (int) ((trackHeight - thumbHeight) * (this.scroll / max));
        int x = this.listX + this.listWidth + 2;
        graphics.fill(x, this.listTop, x + 3, this.listBottom, 0x22000000);
        graphics.fill(x, thumbY, x + 3, thumbY + thumbHeight, 0x66FFFFFF);
    }

    // ------------------------------------------------------------- transport

    private void drawPlayer(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.fill(this.listX - PANEL_PADDING, this.playerTop, this.listX + this.listWidth + PANEL_PADDING, this.playerBottom, 0xE60A0C10);
        graphics.outline(this.listX - PANEL_PADDING, this.playerTop, this.listWidth + PANEL_PADDING * 2, this.playerBottom - this.playerTop, 0x3AFFFFFF);
        graphics.fill(this.listX - PANEL_PADDING, this.playerTop, this.listX + this.listWidth + PANEL_PADDING, this.playerTop + 1, 0x28FFFFFF);

        Track playing = MelodySelector.playing(this.minecraft);
        Track shown = playing != null ? playing : PlaylistPlayer.currentTrack();
        double total = shown == null ? -1 : MelodySelector.durationOf(shown);
        double elapsed = PlaylistPlayer.progressSeconds();
        if (total > 0) {
            // Previews and repeat-one restart the same sound instance, so the wall
            // clock keeps running past the end of the track — fold it back.
            if (PlaylistPlayer.paused()) {
                elapsed = Math.min(elapsed, total);
            } else if (elapsed > total) {
                elapsed %= total;
            }
        }
        double fraction = total > 0 ? Math.min(1.0, elapsed / total) : 0;
        boolean seekable = total > 0 && (playing != null || PlaylistPlayer.paused());
        if (this.draggingProgress && this.progressPreview >= 0) {
            fraction = this.progressPreview;
            if (total > 0) {
                elapsed = total * fraction;
            }
        }

        int barLeft = this.progressLeft();
        int barRight = this.progressRight();
        int barY = this.progressY();
        graphics.fill(barLeft, barY, barRight, barY + 3, 0x33FFFFFF);
        int filled = barLeft + (int) ((barRight - barLeft) * fraction);
        if (filled > barLeft) {
            graphics.fill(barLeft, barY, filled, barY + 3, 0xFF45D68F);
        }
        if (seekable && filled >= barLeft) {
            graphics.fill(filled - 2, barY - 2, filled + 2, barY + 5, 0xFFE6EAF2);
        }

        boolean active = PlaylistPlayer.active();
        int iconColor = active ? 0xFFE6EAF2 : 0xFF4A525E;
        graphics.fill(this.prevX, this.transportY - 1, this.prevX + 2, this.transportY + TRANSPORT - 1, iconColor);
        this.drawTriangle(graphics, this.prevX + 3, this.transportY, 8, TRANSPORT - 2, false, iconColor);
        this.drawPlayPause(graphics, this.playX, this.transportY - 1, PlaylistPlayer.paused() || playing == null, 0xFFE6EAF2);
        this.drawTriangle(graphics, this.nextX, this.transportY, 8, TRANSPORT - 2, true, iconColor);
        graphics.fill(this.nextX + 9, this.transportY - 1, this.nextX + 11, this.transportY + TRANSPORT - 1, iconColor);

        int textX = this.nextX + 20;
        String title = shown == null ? Component.translatable("melodyselector.status.idle").getString() : shown.displayTitle();
        String artist = shown == null || shown.artist.isEmpty() ? "" : "  \u00b7  " + shown.artist;
        String time = MelodySelector.describeDuration(elapsed) + " / " + (total > 0 ? MelodySelector.describeDuration(total) : "--:--");
        int timeWidth = this.font.width(time);
        int available = this.listX + this.listWidth - 6 - timeWidth - 8 - textX;
        graphics.text(this.font, this.font.plainSubstrByWidth(title + artist, Math.max(20, available)), textX, this.transportY + 2, 0xFFF2F4F8);
        graphics.text(this.font, time, this.listX + this.listWidth - 6 - timeWidth, this.transportY + 2, 0xFF8B93A1);

        boolean modeHover = this.inBox(mouseX, mouseY, this.modeX, this.modeY, this.modeW, this.modeH);
        graphics.fill(this.modeX, this.modeY, this.modeX + this.modeW, this.modeY + this.modeH, modeHover ? 0x33FFFFFF : 0x22000000);
        graphics.outline(this.modeX, this.modeY, this.modeW, this.modeH, 0x30FFFFFF);
        graphics.text(this.font, Component.translatable("melodyselector.mode." + PlaylistPlayer.mode().key()), this.modeX + 4, this.modeY + 3, 0xFFB9C4D2);

        this.drawSpeaker(graphics, this.volumeX, this.volumeY - 3, 0xFF9AA4B2);
        int sliderX = this.volumeX + 12;
        double volume = this.musicVolume();
        graphics.fill(sliderX, this.volumeY + 2, sliderX + this.volumeW, this.volumeY + 4, 0x33FFFFFF);
        int knob = sliderX + (int) (this.volumeW * volume);
        graphics.fill(sliderX, this.volumeY + 2, knob, this.volumeY + 4, 0xFF45D68F);
        graphics.fill(knob - 2, this.volumeY - 1, knob + 2, this.volumeY + 7, 0xFFE6EAF2);

        boolean showingMessage = this.message != null && System.currentTimeMillis() - this.messageAt < 3200L;
        String info;
        if (showingMessage) {
            info = this.message;
        } else if (this.tab == Tab.PLAYLIST) {
            info = PlaylistPlayer.active() && PlaylistPlayer.loadedPlaylist().equals(this.shownPlaylist().id)
                    ? (PlaylistPlayer.index() + 1) + " / " + PlaylistPlayer.queue().size()
                    : this.shownPlaylist().tracks.size() + "";
        } else {
            info = MelodySelector.config().describeBound();
        }
        int maxInfo = this.listX + this.listWidth - 6 - (sliderX + this.volumeW + 8);
        int infoWidth = Math.min(this.font.width(info), Math.max(20, maxInfo));
        graphics.text(this.font, this.font.plainSubstrByWidth(info, Math.max(20, maxInfo)),
                this.listX + this.listWidth - 6 - infoWidth, this.modeY + 4,
                showingMessage ? 0xFF7EF0B5 : 0xFF6A7280);
    }

    private double musicVolume() {
        try {
            return this.minecraft.options.getSoundSourceOptionInstance(SoundSource.MUSIC).get();
        } catch (Exception e) {
            return 0.0;
        }
    }

    private void setMusicVolume(double value) {
        double clamped = Math.max(0.0, Math.min(1.0, value));
        this.minecraft.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(clamped);
        this.minecraft.options.save();
    }

    private boolean inBox(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    // ---------------------------------------------------------------- icons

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

    private void drawHeart(GuiGraphicsExtractor graphics, int x, int y, boolean filled) {
        int color = filled ? 0xFFFF6B9A : 0xFF4A525E;
        graphics.fill(x + 1, y, x + 4, y + 2, color);
        graphics.fill(x + 5, y, x + 8, y + 2, color);
        graphics.fill(x, y + 1, x + 9, y + 4, color);
        graphics.fill(x + 1, y + 4, x + 8, y + 5, color);
        graphics.fill(x + 2, y + 5, x + 7, y + 6, color);
        graphics.fill(x + 3, y + 6, x + 6, y + 7, color);
        graphics.fill(x + 4, y + 7, x + 5, y + 8, color);
    }

    private void drawTriangle(GuiGraphicsExtractor graphics, int x, int y, int width, int height, boolean right, int color) {
        for (int row = 0; row < height; row++) {
            int edge = Math.min(row, height - 1 - row);
            int w = 2 + (int) ((width - 2) * (edge / ((height - 1) / 2.0)));
            if (right) {
                graphics.fill(x, y + row, x + w, y + row + 1, color);
            } else {
                graphics.fill(x + width - w, y + row, x + width, y + row + 1, color);
            }
        }
    }

    private void drawPlayPause(GuiGraphicsExtractor graphics, int x, int y, boolean paused, int color) {
        if (paused) {
            this.drawTriangle(graphics, x + 1, y + 1, 10, 12, true, color);
        } else {
            graphics.fill(x + 3, y + 1, x + 6, y + 13, color);
            graphics.fill(x + 9, y + 1, x + 12, y + 13, color);
        }
    }

    private void drawArrow(GuiGraphicsExtractor graphics, int x, int y, boolean down, int color) {
        for (int row = 0; row < 4; row++) {
            int inset = down ? row : 3 - row;
            int yy = y + row * 2;
            graphics.fill(x + inset, yy, x + inset + 2, yy + 2, color);
            graphics.fill(x + 8 - inset, yy, x + 10 - inset, yy + 2, color);
        }
    }

    private void drawCross(GuiGraphicsExtractor graphics, int x, int y, int color) {
        for (int i = 0; i < 7; i++) {
            graphics.fill(x + i, y + i, x + i + 1, y + i + 1, color);
            graphics.fill(x + 6 - i, y + i, x + 7 - i, y + i + 1, color);
        }
    }

    private void drawSpeaker(GuiGraphicsExtractor graphics, int x, int y, int color) {
        graphics.fill(x, y + 3, x + 3, y + 7, color);
        graphics.fill(x + 3, y + 1, x + 5, y + 9, color);
        graphics.fill(x + 6, y + 2, x + 7, y + 4, color);
        graphics.fill(x + 6, y + 6, x + 7, y + 8, color);
    }

    // --------------------------------------------------------------- tooltip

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
        if (y + boxHeight > this.height - 3) {
            int above = mouseY - boxHeight - 8;
            y = above >= 3 ? above : this.height - boxHeight - 3;
        }
        x = Math.max(3, Math.min(x, Math.max(3, this.width - boxWidth - 3)));
        y = Math.max(3, Math.min(y, Math.max(3, this.height - boxHeight - 3)));

        graphics.fill(x, y, x + boxWidth, y + boxHeight, 0xF00B0C10);
        graphics.outline(x, y, boxWidth, boxHeight, 0x45FFFFFF);
        int textY = y + padding;
        for (Component line : lines) {
            graphics.text(this.font, line, x + padding, textY, 0xFFFFFFFF);
            textY += lineHeight;
        }
    }

    private List<Component> buildTooltip(Track track) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(track.title).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
        if (!track.titleZh.isEmpty()) {
            lines.add(Component.literal(track.titleZh).withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.literal(track.artist.isEmpty() ? Component.translatable("melodyselector.unknown.artist").getString() : track.artist)
                .withStyle(ChatFormatting.AQUA));
        lines.add(Component.literal(" "));

        lines.add(this.row("melodyselector.tip.category", Component.translatable("melodyselector.cat." + track.category).getString()));
        if (track.custom) {
            lines.add(this.row("melodyselector.tip.added.personal", this.formatDate(track.addedAt)));
            lines.add(this.row("melodyselector.tip.source", Component.translatable("melodyselector.source.custom").getString()));
            if (track.size > 0) {
                lines.add(this.row("melodyselector.tip.size", String.format(Locale.ROOT, "%.1f MB", track.size / 1048576.0)));
            }
            CustomTrack entry = track.entry;
            if (entry != null && !entry.originalName.isEmpty()) {
                lines.add(this.row("melodyselector.tip.original", entry.originalName));
            }
        } else {
            if (!track.version.isEmpty()) {
                lines.add(this.row("melodyselector.tip.version", track.version));
            }
            lines.add(this.row("melodyselector.tip.added.official", track.date.isEmpty() ? "-" : track.date));
            lines.add(this.row("melodyselector.tip.source", Component.translatable("melodyselector.source.vanilla").getString()));
        }

        if (!track.usage.isEmpty()) {
            List<String> tags = new ArrayList<>();
            for (String usage : track.usage) {
                tags.add(Component.translatable("melodyselector.usage." + usage).getString());
            }
            lines.add(this.row("melodyselector.tip.usage", tags.get(0)));
            StringBuilder rest = new StringBuilder();
            for (int i = 1; i < tags.size(); i++) {
                if (rest.length() > 0) {
                    rest.append(" \u00b7 ");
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
            lines.add(this.row("melodyselector.tip.usage", Component.translatable("melodyselector.usage.custom").getString()));
        }

        double seconds = MelodySelector.durationOf(track);
        lines.add(this.row("melodyselector.tip.duration", seconds > 0 ? MelodySelector.describeDuration(seconds) : Component.translatable("melodyselector.tip.calculating").getString()));
        lines.add(this.row("melodyselector.tip.path", track.resourcePath.isEmpty() ? "-" : track.resourcePath));
        if (MelodySelector.config().isFavorite(track.id)) {
            lines.add(this.row("melodyselector.tip.favorite", Component.translatable("melodyselector.tip.favorite.yes").getString()));
        }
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
        double mouseX = event.x();
        double mouseY = event.y();

        if (mouseY >= this.playerTop && mouseY <= this.playerBottom) {
            if (this.inBox(mouseX, mouseY, this.prevX, this.transportY - 2, 14, TRANSPORT + 4)) {
                if (PlaylistPlayer.active()) {
                    PlaylistPlayer.previous();
                }
                return true;
            }
            if (this.inBox(mouseX, mouseY, this.playX, this.transportY - 2, 16, TRANSPORT + 4)) {
                PlaylistPlayer.togglePlayback();
                return true;
            }
            if (this.inBox(mouseX, mouseY, this.nextX, this.transportY - 2, 14, TRANSPORT + 4)) {
                if (PlaylistPlayer.active()) {
                    PlaylistPlayer.next();
                }
                return true;
            }
            if (this.inBox(mouseX, mouseY, this.modeX, this.modeY, this.modeW, this.modeH)) {
                PlaylistPlayer.cycleMode();
                return true;
            }
            if (this.inBox(mouseX, mouseY, this.volumeX - 2, this.volumeY - 4, this.volumeW + 16, this.volumeH + 8)) {
                this.draggingVolume = true;
                this.volumeFromMouse(mouseX);
                return true;
            }
            if (this.currentDuration() > 0
                    && (MelodySelector.playing(this.minecraft) != null || PlaylistPlayer.paused())
                    && this.inBox(mouseX, mouseY, this.progressLeft(), this.progressY() - 4,
                            this.progressRight() - this.progressLeft(), 11)) {
                this.draggingProgress = true;
                this.progressPreview = this.fractionAt(mouseX);
                return true;
            }
            return false;
        }

        int index = this.rowIndexAt(mouseX, mouseY);
        if (index < 0) {
            return false;
        }
        if (this.tab == Tab.PLAYLIST) {
            int y = this.listTop + index * PLAYLIST_ROW - (int) this.scroll;
            Playlist playlist = this.shownPlaylist();
            if (playlist.editable()) {
                if (this.inBox(mouseX, mouseY, this.listX + this.listWidth - 58, y + 8, 16, 16)) {
                    this.selectedSlot = index;
                    this.moveSlot(-1);
                    return true;
                }
                if (this.inBox(mouseX, mouseY, this.listX + this.listWidth - 40, y + 8, 16, 16)) {
                    this.selectedSlot = index;
                    this.moveSlot(1);
                    return true;
                }
                if (this.inBox(mouseX, mouseY, this.listX + this.listWidth - 22, y + 8, 16, 16)) {
                    this.selectedSlot = index;
                    this.removeSlot();
                    return true;
                }
            }
            this.selectedSlot = index;
            if (doubleClick) {
                this.playSlot();
            }
            this.updateButtons();
            return true;
        }

        Track track = this.filtered.get(index);
        int y = this.listTop + index * LIBRARY_ROW - (int) this.scroll;
        if (this.inBox(mouseX, mouseY, this.listX + this.listWidth - 20, y + 10, 16, 14)) {
            boolean favorite = MelodySelector.config().toggleFavorite(track.id);
            MelodySelector.config().save(MelodySelector.LOG);
            this.notify(Component.translatable(favorite ? "melodyselector.message.favorited" : "melodyselector.message.unfavorited"));
            return true;
        }
        this.selected = track;
        if (doubleClick) {
            this.applySelected();
        } else {
            MelodySelector.setPreview(track);
        }
        this.updateButtons();
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.draggingVolume = false;
        if (this.draggingProgress) {
            double total = this.currentDuration();
            double target = this.progressPreview;
            this.draggingProgress = false;
            this.progressPreview = -1;
            if (total > 0 && target >= 0) {
                PlaylistPlayer.seek(total * target);
            }
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (this.draggingProgress) {
            this.progressPreview = this.fractionAt(event.x());
            return true;
        }
        if (this.draggingVolume) {
            this.volumeFromMouse(event.x());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    private int progressLeft() {
        return this.listX + 4;
    }

    private int progressRight() {
        return this.listX + this.listWidth - 4;
    }

    private int progressY() {
        return this.playerTop + 5;
    }

    private double fractionAt(double mouseX) {
        double width = Math.max(1, this.progressRight() - this.progressLeft());
        return Math.max(0.0, Math.min(1.0, (mouseX - this.progressLeft()) / width));
    }

    /** Length of the song the transport is currently showing, or -1 while unknown. */
    private double currentDuration() {
        Track playing = MelodySelector.playing(this.minecraft);
        Track shown = playing != null ? playing : PlaylistPlayer.currentTrack();
        return shown == null ? -1 : MelodySelector.durationOf(shown);
    }

    private void volumeFromMouse(double mouseX) {
        int sliderX = this.volumeX + 12;
        this.setMusicVolume((mouseX - sliderX) / (double) this.volumeW);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= this.listX - PANEL_PADDING && mouseX <= this.listX + this.listWidth + PANEL_PADDING
                && mouseY >= this.listTop && mouseY <= this.listBottom) {
            this.scroll = Math.max(0, Math.min(this.scroll - scrollY * 24.0, this.maxScroll()));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        // A focused button eats the space key on 26.4, which would silently
        // re-trigger that button instead of pausing. Claim it first.
        if ((this.search == null || !this.search.isFocused())
                && event.key() == InputConstants.KEY_SPACE) {
            PlaylistPlayer.togglePlayback();
            return true;
        }
        if (super.keyPressed(event)) {
            return true;
        }
        if (this.search != null && this.search.isFocused()) {
            return false;
        }
        switch (event.key()) {
            case InputConstants.KEY_RIGHT:
                if (PlaylistPlayer.active()) {
                    PlaylistPlayer.next();
                }
                return true;
            case InputConstants.KEY_LEFT:
                if (PlaylistPlayer.active()) {
                    PlaylistPlayer.previous();
                }
                return true;
            case InputConstants.KEY_RETURN:
            case InputConstants.KEY_NUMPADENTER:
                this.primaryAction();
                return true;
            case InputConstants.KEY_F:
                if (this.tab != Tab.PLAYLIST && this.selected != null) {
                    boolean favorite = MelodySelector.config().toggleFavorite(this.selected.id);
                    MelodySelector.config().save(MelodySelector.LOG);
                    this.notify(Component.translatable(favorite ? "melodyselector.message.favorited" : "melodyselector.message.unfavorited"));
                    return true;
                }
                return false;
            default:
                return false;
        }
    }

    private int rowIndexAt(double mouseX, double mouseY) {
        if (mouseX < this.listX || mouseX > this.listX + this.listWidth || mouseY < this.listTop || mouseY >= this.listBottom) {
            return -1;
        }
        int index = (int) ((mouseY - this.listTop + this.scroll) / this.rowHeight());
        return index >= 0 && index < this.rowCount() ? index : -1;
    }
}
