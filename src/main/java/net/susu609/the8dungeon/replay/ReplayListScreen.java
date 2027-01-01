package net.susu609.the8dungeon.replay;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.susu609.the8dungeon.client.gui.widget.character.CharacterTheme;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.file.Files;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;

/**
 * The recordings of Replay Mod, in the gray
 * of vanilla containers.
 */
public final class ReplayListScreen
        extends Screen {
    private static final String KEY =
            "screen.susu609.replay.list.";
    private static final int ROW = 26;
    private static final int MAX_WIDTH = 360;
    private static final int BUTTON = 20;
    private static final int GAP = 4;
    private static final int PAD = 8;
    private static final int HEADER = 28;
    private static final long DOUBLE_CLICK_MS =
            250L;

    private final Screen parent;
    private final DateFormat dates =
            DateFormat.getDateTimeInstance(
                    DateFormat.SHORT,
                    DateFormat.SHORT);

    private List<ReplayEntry> entries =
            List.of();
    private ReplayEntry selected;
    private Component error;
    private int scroll;
    private long lastClick;

    private int left, top, panelWidth,
            panelHeight;
    private Button watch, rename, delete;

    public ReplayListScreen(Screen parent) {
        super(Component.translatable(
                KEY + "title"));
        this.parent = parent;
    }

    private static Component recordLabel() {
        return Component.translatable(KEY +
                (ReplayRecording.ENABLED.get() ?
                        "record_on" :
                        "record_off"));
    }

    @Override
    protected void init() {
        panelWidth =
                Math.min(MAX_WIDTH, width - 16);
        left = (width - panelWidth) / 2;
        top = 8;
        panelHeight = height - top * 2;
        addRecordButton();
        addActionButtons();
        reload();
    }

    private void addRecordButton() {
        int w = 110;
        addRenderableWidget(
                Button.builder(recordLabel(),
                                this::toggleRecording)
                        .bounds(left +
                                        panelWidth -
                                        PAD - w,
                                top + 5, w,
                                BUTTON)
                        .tooltip(Tooltip.create(
                                Component.translatable(
                                        KEY +
                                                "record_hint")))
                        .build());
    }

    private void toggleRecording(
            Button button) {
        ReplayRecording.ENABLED.set(
                !ReplayRecording.ENABLED.get());
        ReplayRecording.ENABLED.save();
        button.setMessage(recordLabel());
    }

    private void addActionButtons() {
        int inner = panelWidth - PAD * 2;
        int y = top + panelHeight - PAD -
                BUTTON;
        int half = (inner - GAP) / 2;
        addAction("folder", left + PAD, y, half,
                this::openFolder);
        addRenderableWidget(Button.builder(
                        CommonComponents.GUI_BACK,
                        b -> onClose())
                .bounds(left + PAD + half + GAP,
                        y, inner - half - GAP,
                        BUTTON).build());
        y -= BUTTON + GAP;
        int third = (inner - GAP * 2) / 3;
        watch = addAction("watch", left + PAD,
                y, third, this::watchSelected);
        rename = addAction("rename",
                left + PAD + third + GAP, y,
                third, this::renameSelected);
        int x = left + PAD + (third + GAP) * 2;
        delete = addAction("delete", x, y,
                left + panelWidth - PAD - x,
                this::deleteSelected);
    }

    private Button addAction(String key, int x,
                             int y, int w,
                             Runnable action) {
        return addRenderableWidget(
                Button.builder(
                                Component.translatable(
                                        KEY + key),
                                b -> action.run())
                        .bounds(x, y, w, BUTTON)
                        .build());
    }

    private void reload() {
        try {
            entries = ReplayEntry.readAll(
                    ReplayModBridge.folder());
        } catch (IOException e) {
            fail(e);
        }
        ReplayEntry old = selected;
        select(entries.stream()
                .filter(e -> old != null &&
                        e.file()
                                .equals(old.file()))
                .findFirst()
                .orElse(entries.isEmpty() ?
                        null : entries.get(0)));
    }

    private void select(ReplayEntry entry) {
        selected = entry;
        watch.active = rename.active =
                delete.active = entry != null;
        int y = entries.indexOf(entry) * ROW;
        if (entry != null) scroll =
                Mth.clamp(scroll,
                        y + ROW - listHeight(),
                        y);
        scroll = Mth.clamp(scroll, 0,
                maxScroll());
    }

    private void fail(Exception e) {
        ReplayView.LOGGER.error("Replay list",
                e);
        error = Component.translatable(
                KEY + "failed");
    }

    // --- Actions ---

    private void watchSelected() {
        try {
            ReplayModBridge.start(
                    selected.file());
        } catch (IOException |
                 RuntimeException e) {
            fail(e);
        }
    }

    private void renameSelected() {
        minecraft.setScreen(
                new ReplayRenameScreen(this,
                        selected.name(),
                        this::renameTo));
    }

    private void renameTo(String name) {
        try {
            var target =
                    ReplayModBridge.fileFor(
                            selected.file()
                                    .getParent(),
                            name);
            Files.move(selected.file(), target);
            selected = new ReplayEntry(target,
                    name, selected.date(),
                    selected.duration());
        } catch (IOException |
                 RuntimeException e) {
            fail(e);
        }
    }

    private void deleteSelected() {
        ReplayEntry entry = selected;
        minecraft.setScreen(
                new ConfirmScreen(yes -> {
                    if (yes) deleteFile(entry);
                    minecraft.setScreen(this);
                }, Component.translatable(
                        "screen.susu609" +
                                ".replay" +
                                ".delete" +
                                ".title"),
                        Component.translatable(
                                "screen.susu609.replay.delete.warning",
                                entry.name())));
    }

    private void deleteFile(ReplayEntry entry) {
        try {
            Files.delete(entry.file());
        } catch (IOException e) {
            fail(e);
        }
    }

    private void openFolder() {
        try {
            Util.getPlatform().openFile(
                    ReplayModBridge.folder()
                            .toFile());
        } catch (IOException e) {
            fail(e);
        }
    }

    // --- Input ---

    @Override
    public boolean mouseClicked(double mouseX,
                                double mouseY,
                                int button) {
        if (super.mouseClicked(mouseX, mouseY,
                button)) return true;
        ReplayEntry entry =
                entryAt(mouseX, mouseY);
        if (button != 0 || entry == null)
            return false;
        long now = Util.getMillis();
        boolean twice = entry == selected &&
                now - lastClick <
                        DOUBLE_CLICK_MS;
        lastClick = now;
        select(entry);
        if (twice) watchSelected();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX,
                                 double mouseY,
                                 double delta) {
        scroll = Mth.clamp(scroll -
                        (int) Math.round(delta * ROW),
                0, maxScroll());
        return true;
    }

    @Override
    public boolean keyPressed(int key,
                              int scanCode,
                              int modifiers) {
        boolean down =
                key == GLFW.GLFW_KEY_DOWN;
        if (selected != null && (down ||
                key == GLFW.GLFW_KEY_UP)) {
            int index =
                    entries.indexOf(selected) +
                            (down ? 1 : -1);
            select(entries.get(
                    Mth.clamp(index, 0,
                            entries.size() -
                                    1)));
            return true;
        }
        return super.keyPressed(key, scanCode,
                modifiers);
    }

    private ReplayEntry entryAt(double mouseX,
                                double mouseY) {
        if (mouseX < listLeft() || mouseX >=
                listLeft() + listWidth())
            return null;
        if (mouseY < listTop() || mouseY >=
                listTop() + listHeight())
            return null;
        int index = (int) (mouseY - listTop() +
                scroll) / ROW;
        return index < entries.size() ?
                entries.get(index) : null;
    }

    // --- Layout: the inside of the recessed
    // list ---

    private int listLeft() {
        return left + PAD + 1;
    }

    private int listTop() {
        return top + HEADER + 1;
    }

    private int listWidth() {
        return panelWidth - PAD * 2 - 2;
    }

    private int listHeight() {
        return panelHeight - HEADER - PAD -
                (BUTTON + GAP) * 2 - 2;
    }

    private int maxScroll() {
        return Math.max(0,
                entries.size() * ROW -
                        listHeight());
    }

    // --- Drawing ---

    @Override
    public void render(@NotNull GuiGraphics g,
                       int mouseX, int mouseY,
                       float partialTick) {
        renderBackground(g);
        CharacterTheme.panel(g, left, top,
                panelWidth, panelHeight);
        Component heading =
                error == null ? title : error;
        g.drawString(font,
                CharacterTheme.fit(font,
                        heading.getString(),
                        panelWidth - PAD * 3 -
                                110),
                left + PAD, top + 11,
                error == null ?
                        CharacterTheme.TEXT :
                        CharacterTheme.RED_DARK,
                false);
        CharacterTheme.recessed(g,
                listLeft() - 1, listTop() - 1,
                listWidth() + 2,
                listHeight() + 2,
                CharacterTheme.SLOT);
        if (entries.isEmpty()) renderEmpty(g);
        else renderRows(g,
                entryAt(mouseX, mouseY));
        super.render(g, mouseX, mouseY,
                partialTick);
    }

    private void renderEmpty(GuiGraphics g) {
        int y = listTop() + listHeight() / 2 -
                10;
        g.drawCenteredString(font,
                Component.translatable(
                        KEY + "empty"),
                width / 2, y, 0xFFFFFFFF);
        g.drawCenteredString(font,
                Component.translatable(
                        KEY + "empty_hint"),
                width / 2, y + 12, 0xFFFFFFFF);
    }

    private void renderRows(GuiGraphics g,
                            ReplayEntry hovered) {
        int right = listLeft() + listWidth();
        g.enableScissor(listLeft(), listTop(),
                right,
                listTop() + listHeight());
        for (int i = 0; i < entries.size();
             i++) {
            int y = listTop() + i * ROW -
                    scroll;
            if (y + ROW > listTop() && y <
                    listTop() + listHeight())
                renderRow(g, entries.get(i),
                        listLeft(), y,
                        listWidth() -
                                (maxScroll() >
                                        0 ? 4 :
                                        0),
                        hovered);
        }
        if (maxScroll() > 0)
            renderScrollbar(g, right - 3);
        g.disableScissor();
    }

    private void renderRow(GuiGraphics g,
                           ReplayEntry entry,
                           int x, int y, int w,
                           ReplayEntry hovered) {
        boolean on = entry == selected;
        CharacterTheme.raised(g, x, y, w, ROW,
                on ?
                        CharacterTheme.SLOT_SHADOW :
                        CharacterTheme.PANEL);
        if (on)
            CharacterTheme.outline(g, x, y, w,
                    ROW, CharacterTheme.BORDER);
        else if (entry == hovered)
            g.fill(x + 1, y + 1, x + w - 1,
                    y + ROW - 1,
                    CharacterTheme.SLOT_HOVER_OVERLAY);
        int color =
                on ? CharacterTheme.TEXT_LIGHT :
                        CharacterTheme.TEXT;
        String clock = ReplayEntry.clock(
                entry.duration());
        g.drawString(font, clock,
                x + w - 6 - font.width(clock),
                y + 4, color, false);
        g.drawString(font,
                CharacterTheme.fit(font,
                        entry.name(), w - 18 -
                                font.width(
                                        clock)),
                x + 6, y + 4, color, false);
        g.drawString(font, dates.format(
                        new Date(entry.date())), x + 6,
                y + 14,
                on ?
                        CharacterTheme.TEXT_LIGHT_MUTED :
                        CharacterTheme.TEXT_MUTED,
                false);
    }

    private void renderScrollbar(GuiGraphics g,
                                 int x) {
        int h = Math.max(12,
                listHeight() * listHeight() /
                        (entries.size() * ROW));
        int y = listTop() +
                (listHeight() - h) * scroll /
                        maxScroll();
        g.fill(x, y, x + 3, y + h,
                CharacterTheme.PANEL);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
