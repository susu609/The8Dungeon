package net.susu609.the8dungeon.replay;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.susu609.the8dungeon.client.gui.screens.ModTitleScreen;
import net.susu609.the8dungeon.client.gui.widget.character.CharacterTheme;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;

/**
 * The controls while a recording is watched:
 * play, jump, speed, camera and a time line.
 * It needs the mouse, so a click on the scene
 * closes it and the chat key opens it again.
 */
final class ReplayControlScreen extends Screen {
    private static final String KEY =
            "screen.susu609.replay.control.";
    private static final double[] SPEEDS =
            {0.25, 0.5, 1, 2};
    private static final int STEP_MS = 5000;
    private static final int END_MS = 100;
    private static final int PANEL_HEIGHT = 56;
    private static final int PAD = 8;
    private static final int GAP = 3;
    private static final int VIEW_WIDTH = 120;
    private static final int BUTTON = 20;
    private static final int TRACK_HEIGHT = 12;

    /**
     * Kept between openings; back to normal
     * speed for a new replay.
     */
    private static double speed = 1;
    private static Object speedOwner;

    private List<ReplayModBridge.Mark> marks
            = List.of();
    private Button play, camera, view;
    private int panelTop, clockX;
    private boolean dragging;
    private int dragTime;

    ReplayControlScreen() {
        super(Component.translatable(
                KEY + "title"));
        if (speedOwner !=
                ReplayModBridge.session()) {
            speedOwner =
                    ReplayModBridge.session();
            speed = 1;
        }
    }

    // --- Widgets ---

    @Override
    protected void init() {
        marks = ReplayModBridge.marks();
        panelTop = height - PANEL_HEIGHT - 4;
        addTransport();
        addSpeeds();
        addTopButtons();
    }

    private static void setSpeed(double value) {
        speed = value;
        if (!ReplayModBridge.isPaused())
            ReplayModBridge.setSpeed(value);
    }

    private void addSpeeds() {
        int w = 30;
        int x = width - 4 - PAD -
                SPEEDS.length * (w + 1) + 1;
        for (double value : SPEEDS) {
            addRenderableWidget(
                    new SpeedButton(x,
                            panelTop + 7, w,
                            value));
            x += w + 1;
        }
    }

    private void addTopButtons() {
        int exit = width - 4 - 46;
        addButton("exit", exit, 4, 46,
                b -> exit());
        int advanced = exit - GAP - 66;
        addButton("advanced", advanced, 4, 66,
                b -> ReplayView.useOwnControls())
                .setTooltip(Tooltip.create(
                        Component.translatable(
                                KEY +
                                        "advanced_hint")));
        int w = Math.min(136,
                advanced - GAP - 4);
        camera = addButton("camera_free",
                advanced - GAP - w, 4, w,
                b -> ReplayCamera.next());
        camera.setTooltip(Tooltip.create(
                Component.translatable(
                        KEY + "camera_hint")));
        view = addButton("view_player", 4, 4,
                Math.min(VIEW_WIDTH, advanced -
                        GAP * 2 - w - 4),
                b -> ReplayPlayerView.toggle());
        view.setTooltip(Tooltip.create(
                Component.translatable(
                        KEY + "view_hint")));
    }

    private void addTransport() {
        int y = panelTop + 7;
        int x = 4 + PAD;
        x = addButton("back", x, y, 28,
                b -> jump(
                        ReplayModBridge.time() -
                                STEP_MS)).getX() +
                28 + GAP;
        play = addButton("play", x, y, 44,
                b -> togglePlay());
        x += 44 + GAP;
        addButton("forward", x, y, 28,
                b -> jump(
                        ReplayModBridge.time() + STEP_MS));
        clockX = x + 28 + GAP * 2;
    }

    // --- Actions ---

    private void togglePlay() {
        if (!ReplayModBridge.isPaused()) {
            ReplayModBridge.setSpeed(0);
            return;
        }
        if (ReplayModBridge.time() >=
                ReplayModBridge.duration() -
                        END_MS) jump(0);
        ReplayModBridge.setSpeed(speed);
    }

    private void jump(int time) {
        boolean playing =
                !ReplayModBridge.isPaused();
        ReplayModBridge.jump(time);
        if (playing &&
                ReplayModBridge.isPaused())
            ReplayModBridge.setSpeed(speed);
        if (minecraft.screen != this)
            minecraft.setScreen(
                    this);   // a jump back
        // closes the screen
    }

    private Button addButton(String key, int x,
                             int y, int w,
                             Button.OnPress action) {
        return addRenderableWidget(
                Button.builder(
                                Component.translatable(
                                        KEY + key),
                                action)
                        .bounds(x, y, w,
                                BUTTON).build());
    }

    /** Replay Mod ends the replay when a
     * title screen opens. */
    private void exit() {
        minecraft.setScreen(new ModTitleScreen());
    }

    // --- Input ---

    @Override
    public boolean mouseClicked(double mouseX,
                                double mouseY,
                                int button) {
        if (super.mouseClicked(mouseX, mouseY,
                button)) return true;
        if (isOnTrack(mouseX, mouseY)) {
            dragging = true;
            dragTime = timeAt(mouseX);
        } else if (mouseY < panelTop &&
                mouseY > BUTTON + 8) {
            minecraft.setScreen(
                    null);   // to fly, or to
            // see the whole scene
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX,
                                double mouseY,
                                int button,
                                double dx,
                                double dy) {
        if (dragging) dragTime = timeAt(mouseX);
        return dragging ||
                super.mouseDragged(mouseX,
                        mouseY, button, dx, dy);
    }

    /** Jumps once, on release: every jump
     * back loads the world again. */
    @Override
    public boolean mouseReleased(double mouseX,
                                 double mouseY,
                                 int button) {
        if (!dragging)
            return super.mouseReleased(mouseX,
                    mouseY, button);
        dragging = false;
        jump(dragTime);
        return true;
    }

    @Override
    public boolean keyPressed(int key,
                              int scanCode,
                              int modifiers) {
        switch (key) {
            case GLFW.GLFW_KEY_TAB ->
                    ReplayPlayerView.toggle();
            case GLFW.GLFW_KEY_SPACE ->
                    togglePlay();
            case GLFW.GLFW_KEY_LEFT ->
                    jump(ReplayModBridge.time() -
                            STEP_MS);
            case GLFW.GLFW_KEY_RIGHT ->
                    jump(ReplayModBridge.time() + STEP_MS);
            default -> {
                return super.keyPressed(key,
                        scanCode, modifiers);
            }
        }
        return true;
    }

    // --- Time line ---

    private int trackLeft() {
        return 4 + PAD + 1;
    }

    private int trackWidth() {
        return width - trackLeft() * 2;
    }

    private int trackTop() {
        return panelTop + PANEL_HEIGHT - PAD -
                TRACK_HEIGHT - 1;
    }

    private boolean isOnTrack(double x,
                              double y) {
        return x >= trackLeft() &&
                x < trackLeft() + trackWidth()
                && y >= trackTop() - 2 && y <
                trackTop() + TRACK_HEIGHT + 2;
    }

    private int timeAt(double x) {
        double part = Mth.clamp(
                (x - trackLeft()) /
                        (trackWidth() - 1), 0,
                1);
        return (int) (part * ReplayModBridge.duration());
    }

    private int trackX(int time) {
        int duration = Math.max(1,
                ReplayModBridge.duration());
        return trackLeft() +
                (int) ((long) (trackWidth() -
                        1) * Mth.clamp(time, 0,
                        duration) / duration);
    }

    // --- Drawing ---

    @Override
    public void render(@NotNull GuiGraphics g,
                       int mouseX, int mouseY,
                       float partialTick) {
        if (!ReplayView.isActive())
            return;   // the replay was just
        // closed
        int time = dragging ? dragTime :
                ReplayModBridge.time();
        play.setMessage(Component.translatable(
                KEY +
                        (ReplayModBridge.isPaused() ?
                                "play" :
                                "pause")));
        camera.setMessage(
                Component.translatable(KEY
                        + "camera_"
                        + ReplayCamera.mode()
                        .name()
                        .toLowerCase(
                                Locale.ROOT)));
        view.setMessage(Component.translatable(
                KEY +
                        (ReplayPlayerView.isShown() ?
                                "view_scene" :
                                "view_player")));
        if (ReplayPlayerView.isShown())
            ReplayPlayerView.render(g,
                    BUTTON + 8, panelTop - 4,
                    mouseX, mouseY,
                    partialTick);
        CharacterTheme.panel(g, 4, panelTop,
                width - 8, PANEL_HEIGHT);
        g.drawString(font,
                ReplayEntry.clock(time) +
                        " / " +
                        ReplayEntry.clock(
                                ReplayModBridge.duration()),
                clockX, panelTop + 13,
                CharacterTheme.TEXT, false);
        renderTrack(g, time);
        super.render(g, mouseX, mouseY,
                partialTick);
        if (isOnTrack(mouseX, mouseY))
            renderTrackTooltip(g,
                    mouseX, mouseY);
    }

    private void renderTrack(GuiGraphics g,
                             int time) {
        int x = trackLeft(), y = trackTop(), w =
                trackWidth();
        CharacterTheme.recessed(g, x - 1, y - 1,
                w + 2, TRACK_HEIGHT + 2,
                CharacterTheme.SLOT);
        int now = trackX(time);
        g.fill(x, y, now, y + TRACK_HEIGHT,
                CharacterTheme.SLOT_SHADOW);
        for (ReplayModBridge.Mark mark :
                marks) {
            int markX = trackX(mark.time());
            g.fill(markX, y, markX + 1,
                    y + TRACK_HEIGHT,
                    CharacterTheme.GOLD);
        }
        g.fill(now - 2, y - 3, now + 3,
                y + TRACK_HEIGHT + 3,
                CharacterTheme.BORDER);
        g.fill(now - 1, y - 2, now + 2,
                y + TRACK_HEIGHT + 2,
                CharacterTheme.HIGHLIGHT);
    }

    /**
     * The time under the mouse, and the mark
     * there if it has a name.
     */
    private void renderTrackTooltip(
            GuiGraphics g, int mouseX,
            int mouseY) {
        String text =
                ReplayEntry.clock(timeAt(mouseX));
        for (ReplayModBridge.Mark mark : marks)
            if (!mark.name().isEmpty() &&
                    Math.abs(
                            trackX(mark.time()) -
                                    mouseX) <=
                            2)
                text = ReplayEntry.clock(
                        mark.time()) + "  " +
                        mark.name();
        g.renderTooltip(font,
                Component.literal(text),
                mouseX, mouseY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /**
     * Dark and pressed in when it is the
     * chosen speed.
     */
    private static final class SpeedButton
            extends AbstractButton {
        private final double value;

        private SpeedButton(int x, int y, int w,
                            double value) {
            super(x, y, w, BUTTON,
                    Component.literal(
                            (value % 1 == 0 ?
                                    "" + (int) value : "" + value) + "x"));
            this.value = value;
        }

        @Override
        public void onPress() {
            setSpeed(value);
        }

        @Override
        protected void renderWidget(
                @NotNull GuiGraphics g,
                int mouseX, int mouseY,
                float partialTick) {
            boolean on = speed == value;
            if (on) CharacterTheme.recessed(g,
                    getX(), getY(), width,
                    height,
                    CharacterTheme.SLOT_SHADOW);
            else
                CharacterTheme.raised(g, getX(),
                        getY(), width, height,
                        CharacterTheme.PANEL);
            if (isHoveredOrFocused())
                CharacterTheme.outline(g,
                        getX(), getY(), width,
                        height, 0xFFFFFFFF);
            var font =
                    Minecraft.getInstance().font;
            g.drawString(font, getMessage(),
                    getX() + (width -
                            font.width(
                                    getMessage())) /
                            2, getY() + 6,
                    on ?
                            CharacterTheme.TEXT_LIGHT : CharacterTheme.TEXT, false);
        }

        @Override
        protected void updateWidgetNarration(
                @NotNull NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
