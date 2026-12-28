package net.susu609.the8dungeon.client.gui.screens;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.client.gui.RuneInventoryPanel;
import net.susu609.the8dungeon.client.gui.widget.GlowInk;
import net.susu609.the8dungeon.client.gui.widget.inventory.InventoryLayoutMenu;
import net.susu609.the8dungeon.client.gui.widget.inventory.InventoryTheme;
import net.susu609.the8dungeon.client.gui.widget.inventory.StatGrid;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.List;
import java.util.Optional;

/**
 * Survival inventory without the crafting
 * grid. The
 * green book opens a page beside it, where
 * vanilla
 * has the recipe book, with a tab for the
 * stats and
 * one for the Runes.
 */
public final class ModInventoryScreen extends
        EffectRenderingInventoryScreen<InventoryLayoutMenu> {
    private static final int SLOT =
            InventoryTheme.SLOT;
    /**
     * One 16x16 icon for each tab, in the
     * order of the enum.
     */
    private static final ResourceLocation
            TAB_ICONS =
            ResourceLocation.fromNamespaceAndPath(
                    Susu609Mod.MODID,
                    "textures/gui" +
                            "/inventory_tabs" +
                            ".png");
    private static final int PORTRAIT_X = 26;
    private static final int PORTRAIT_Y = 7;
    private static final int PORTRAIT_WIDTH =
            122;
    private static final int PORTRAIT_HEIGHT =
            72;
    private static final int OFFHAND_X = 152;
    private static final int OFFHAND_Y = 62;
    /**
     * The 20 wide book button is centered
     * above the 18 wide off hand slot.
     */
    private static final int BUTTON_X = 150;
    private static final int BUTTON_Y = 7;
    /**
     * Room vanilla needs to show its recipe
     * book beside the inventory.
     */
    private static final int WIDE_ENOUGH = 379;
    private static final int BOOK_GAP = 2;
    private static final int TAB_X = -30;
    private static final int TAB_Y = 3;
    private static final int PAGE_X = 8;
    private static final int PAGE_Y = 8;
    private static final int PAGE_WIDTH = 131;
    private static final int PAGE_HEIGHT = 150;
    private static final int RUNE_COLUMNS = 6;
    private static final int RUNE_ROWS = 7;
    private static final int PLAYER_SCALE = 30;
    private static final float PITCH = 30;
    private static final float YAW = 45;
    /**
     * Same light as the character preview:
     * from the front right, so the face is
     * bright.
     */
    private static final Vector3f KEY_LIGHT =
            new Vector3f(0.9f, -0.75f,
                    0.45f).normalize();
    private static final Vector3f TOP_LIGHT =
            new Vector3f(-0.2f, -1,
                    0.2f).normalize();
    /**
     * Kept while the game runs, so the
     * inventory opens the way it was closed.
     */
    private static boolean bookOpen;
    private static Tab tab = Tab.STATS;
    private final LocalPlayer player;
    /**
     * Hidden rows above the first visible
     * one of the open tab.
     */
    private int scroll;
    private boolean draggingThumb;
    private ItemStack hoveredRune =
            ItemStack.EMPTY;
    private List<Component> statTooltip =
            List.of();
    public ModInventoryScreen(
            LocalPlayer player) {
        super(new InventoryLayoutMenu(
                        player.inventoryMenu),
                player.getInventory(),
                Component.translatable(
                        "container.inventory"));
        this.player = player;
    }

    private static Component tabName(Tab tab) {
        return Component.translatable(
                "screen." + Susu609Mod.MODID +
                        ".inventory.tab."
                        + (tab == Tab.STATS ?
                        "stats" : "runes"));
    }

    @Override
    protected void init() {
        super.init();
        if (bookOpen && !coversInventory())
            leftPos = 177 +
                    (width - imageWidth - 200) /
                            2;
        menu.placeAll(OFFHAND_X, OFFHAND_Y,
                !coversInventory());
        if (!coversInventory())
            addRenderableWidget(new ImageButton(
                    leftPos + BUTTON_X,
                    topPos + BUTTON_Y,
                    20, 18, 0, 0, 19,
                    InventoryTheme.BOOK_BUTTON,
                    button -> toggleBook()));
    }

    @Override
    protected void containerTick() {
        // The game mode can change while the
        // screen is open: vanilla then picks
        // the creative screen.
        if (minecraft != null &&
                minecraft.gameMode != null &&
                minecraft.gameMode.hasInfiniteItems())
            minecraft.setScreen(
                    new InventoryScreen(
                            player));
    }

    /**
     * On a narrow window the book takes the
     * place of the inventory, as in vanilla.
     */
    private boolean coversInventory() {
        return bookOpen && width < WIDE_ENOUGH;
    }

    private void toggleBook() {
        bookOpen = !bookOpen;
        rebuildWidgets();
    }

    // ---------------- drawing ----------------

    @Override
    public void render(@NotNull GuiGraphics g,
                       int mouseX, int mouseY,
                       float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY,
                partialTick);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(
            @NotNull GuiGraphics g, int mouseX,
            int mouseY) {
        // The slots speak for themselves.
    }

    @Override
    protected void renderBg(
            @NotNull GuiGraphics g,
            float partialTick, int mouseX,
            int mouseY) {
        hoveredRune = ItemStack.EMPTY;
        statTooltip = List.of();
        if (!coversInventory())
            renderInventory(g);
        if (bookOpen)
            renderBook(g, mouseX, mouseY);
    }

    private void renderInventory(
            GuiGraphics g) {
        InventoryTheme.panel(g, leftPos, topPos,
                imageWidth, imageHeight);
        menu.slots.stream()
                .filter(Slot::isActive)
                .forEach(
                        slot -> InventoryTheme.slot(
                                g, leftPos +
                                        slot.x -
                                        1,
                                topPos +
                                        slot.y -
                                        1));
        InventoryTheme.portrait(g,
                leftPos + PORTRAIT_X,
                topPos + PORTRAIT_Y,
                PORTRAIT_WIDTH,
                PORTRAIT_HEIGHT);
        renderPlayer(g, leftPos + PORTRAIT_X,
                topPos + PORTRAIT_Y);
    }

    private void renderBook(GuiGraphics g,
                            int mouseX,
                            int mouseY) {
        for (Tab other : Tab.values())
            if (other != tab)
                renderTab(g, other);
        InventoryTheme.book(g, bookX(), topPos);
        int x = bookX() + PAGE_X;
        int y = topPos + PAGE_Y;
        InventoryTheme.board(g, x, y,
                PAGE_WIDTH, PAGE_HEIGHT);
        renderTab(g, tab);
        if (tab == Tab.STATS) statTooltip =
                StatGrid.render(g, player, x, y,
                        PAGE_WIDTH, scroll,
                        mouseX, mouseY);
        else hoveredRune =
                RuneInventoryPanel.render(g,
                        x + 5, y + 5,
                        runeColumns(), scroll,
                        RUNE_ROWS, mouseX,
                        mouseY);
        if (maxScroll() > 0)
            InventoryTheme.scrollBar(g,
                    scrollX(), scrollY(),
                    scrollHeight(),
                    scroll /
                            (float) maxScroll());
    }

    private void renderTab(GuiGraphics g,
                           Tab shown) {
        int x = bookX() + TAB_X;
        int y = tabY(shown);
        InventoryTheme.tab(g, x, y,
                shown == tab);
        GlowInk.icon(g, TAB_ICONS, x + 9, y + 5,
                shown.ordinal() * 16, 0, 16, 16,
                Tab.values().length * 16, 16);
    }

    @Override
    protected void renderTooltip(
            @NotNull GuiGraphics g, int mouseX,
            int mouseY) {
        super.renderTooltip(g, mouseX, mouseY);
        if (!menu.getCarried().isEmpty())
            return;
        Tab hoveredTab = tabAt(mouseX, mouseY);
        if (hoveredTab != null)
            g.renderTooltip(font,
                    tabName(hoveredTab), mouseX,
                    mouseY);
        if (!hoveredRune.isEmpty())
            g.renderTooltip(font, hoveredRune,
                    mouseX, mouseY);
        if (!statTooltip.isEmpty())
            g.renderTooltip(font, statTooltip,
                    Optional.empty(), mouseX,
                    mouseY);
    }

    /**
     * The real player with their equipment,
     * in the isometric view of the character
     * screen.
     */
    private void renderPlayer(GuiGraphics g,
                              int x, int y) {
        float body = player.yBodyRot, yaw =
                player.getYRot(), pitch =
                player.getXRot();
        float head = player.yHeadRot, oldHead =
                player.yHeadRotO;
        player.yBodyRot = 180 - YAW;
        player.setYRot(player.yBodyRot);
        player.setXRot(0);
        player.yHeadRot = player.yHeadRotO =
                player.yBodyRot;
        g.enableScissor(x + 1, y + 1,
                x + PORTRAIT_WIDTH - 1,
                y + PORTRAIT_HEIGHT - 1);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x + PORTRAIT_WIDTH / 2.0,
                y + PORTRAIT_HEIGHT / 2.0, 50);
        pose.scale(PLAYER_SCALE, PLAYER_SCALE,
                -PLAYER_SCALE);
        pose.mulPose(
                Axis.ZP.rotationDegrees(180));
        pose.mulPose(
                Axis.XP.rotationDegrees(PITCH));
        pose.translate(0,
                -player.getBbHeight() / 2, 0);
        drawPlayer(g, pose);
        pose.popPose();
        g.disableScissor();
        player.yBodyRot = body;
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.yHeadRot = head;
        player.yHeadRotO = oldHead;
    }

    private void drawPlayer(GuiGraphics g,
                            PoseStack pose) {
        if (minecraft == null) return;
        EntityRenderDispatcher renderer =
                minecraft.getEntityRenderDispatcher();
        g.flush();
        RenderSystem.setShaderLights(KEY_LIGHT,
                TOP_LIGHT);
        renderer.setRenderShadow(false);
        RenderSystem.runAsFancy(
                () -> renderer.render(player, 0,
                        0, 0, 0, 1, pose,
                        g.bufferSource(),
                        LightTexture.FULL_BRIGHT));
        g.flush();
        renderer.setRenderShadow(true);
        Lighting.setupFor3DItems();
    }

    private int bookX() {
        return coversInventory() ? (width -
                InventoryTheme.BOOK_WIDTH) / 2
                : leftPos - BOOK_GAP -
                InventoryTheme.BOOK_WIDTH;
    }

    // ---------------- the book
    // ----------------

    private int tabY(Tab shown) {
        return topPos + TAB_Y +
                shown.ordinal() *
                        InventoryTheme.TAB_HEIGHT;
    }

    private @Nullable Tab tabAt(double mouseX,
                                double mouseY) {
        if (!bookOpen ||
                mouseX < bookX() + TAB_X ||
                mouseX >= bookX()) return null;
        for (Tab shown : Tab.values())
            if (mouseY >= tabY(shown) &&
                    mouseY < tabY(shown) +
                            InventoryTheme.TAB_HEIGHT)
                return shown;
        return null;
    }

    private boolean inBook(double mouseX,
                           double mouseY) {
        return bookOpen && mouseX >= bookX() &&
                mouseX < bookX() +
                        InventoryTheme.BOOK_WIDTH
                && mouseY >= topPos && mouseY <
                topPos +
                        InventoryTheme.BOOK_HEIGHT;
    }

    /**
     * The open tab closes the book, the only
     * way back on a narrow window.
     */
    private void clickTab(Tab clicked) {
        scroll = 0;
        if (clicked == tab) toggleBook();
        else tab = clicked;
    }

    /**
     * One column makes room for the scroll
     * bar once the Runes fill the page.
     */
    private int runeColumns() {
        return RuneInventoryPanel.rows(
                RUNE_COLUMNS) > RUNE_ROWS ?
                RUNE_COLUMNS - 1 : RUNE_COLUMNS;
    }

    private int maxScroll() {
        if (!bookOpen) return 0;
        return Math.max(0, tab == Tab.STATS ?
                StatGrid.rows() -
                        StatGrid.VISIBLE_ROWS
                : RuneInventoryPanel.rows(
                runeColumns()) - RUNE_ROWS);
    }

    private int scrollX() {
        return bookX() + PAGE_X + PAGE_WIDTH -
                InventoryTheme.SCROLL_WIDTH;
    }

    /**
     * On the stats tab the bar starts below
     * the main stats, which do not scroll.
     */
    private int scrollY() {
        return topPos + PAGE_Y +
                (tab == Tab.STATS ?
                        StatGrid.ROWS_Y - 2 :
                        0);
    }

    private int scrollHeight() {
        return topPos + PAGE_Y + PAGE_HEIGHT -
                scrollY();
    }

    private void scrollToMouse(double mouseY) {
        double track = scrollHeight() - 2 -
                InventoryTheme.THUMB_HEIGHT;
        double position =
                (mouseY - scrollY() - 1 -
                        InventoryTheme.THUMB_HEIGHT /
                                2.0) / track;
        scroll = Mth.clamp((int) Math.round(
                        position * maxScroll()), 0,
                maxScroll());
    }

    @Override
    public boolean mouseClicked(double mouseX,
                                double mouseY,
                                int button) {
        Tab clicked = tabAt(mouseX, mouseY);
        if (clicked != null) {
            if (button == 0) clickTab(clicked);
            return true;
        }
        if (!inBook(mouseX, mouseY))
            return super.mouseClicked(mouseX,
                    mouseY, button);
        if (button == 0 && maxScroll() > 0 &&
                mouseX >= scrollX() &&
                mouseY >= scrollY()) {
            draggingThumb = true;
            scrollToMouse(mouseY);
        }
        return true;
    }

    // ---------------- mouse ----------------

    @Override
    public boolean mouseDragged(double mouseX,
                                double mouseY,
                                int button,
                                double dragX,
                                double dragY) {
        if (!draggingThumb)
            return super.mouseDragged(mouseX,
                    mouseY, button, dragX,
                    dragY);
        scrollToMouse(mouseY);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX,
                                 double mouseY,
                                 int button) {
        if (button == 0) draggingThumb = false;
        return super.mouseReleased(mouseX,
                mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX,
                                 double mouseY,
                                 double delta) {
        if (maxScroll() == 0 ||
                !inBook(mouseX, mouseY))
            return super.mouseScrolled(mouseX,
                    mouseY, delta);
        scroll = Mth.clamp(scroll -
                        (int) Math.signum(delta), 0,
                maxScroll());
        return true;
    }

    /**
     * The book is not outside: a carried
     * item is not dropped there.
     */
    @Override
    protected boolean hasClickedOutside(
            double mouseX, double mouseY,
            int left, int top, int button) {
        return !inBook(mouseX, mouseY) &&
                tabAt(mouseX, mouseY) == null
                &&
                super.hasClickedOutside(mouseX,
                        mouseY, left, top,
                        button);
    }

    private enum Tab {STATS, RUNES}
}
