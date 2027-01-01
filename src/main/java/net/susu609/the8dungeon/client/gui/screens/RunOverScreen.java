package net.susu609.the8dungeon.client.gui.screens;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.susu609.the8dungeon.client.gui.widget.character.CharacterTheme;
import net.susu609.the8dungeon.init.ModItemsRegistry;
import net.susu609.the8dungeon.network.ClientboundRunOverPacket;
import net.susu609.the8dungeon.rune.ClientRuneState;
import net.susu609.the8dungeon.world.item.RuneItem;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Replaces the vanilla death screen once the whole party is dead: summary, no respawn.
 * After a victory it tells the build
 * instead: time, kills, Runes and Relics.
 */
public class RunOverScreen extends Screen {
    private static final String KEY = "screen.susu609.run_over.";
    private static final int CONTENT_HEIGHT = 204;
    private static final int BUTTON_WIDTH = 200;
    private static final int SLOT = 18;
    private static final int RUNES_PER_ROW = 9;
    /** Same delay as the vanilla death screen, against clicks made while fighting. */
    private static final int BUTTON_DELAY = 20;

    private final ClientboundRunOverPacket run;
    private Button playAgain, backToTitle;
    private int top, ticks;

    public RunOverScreen(ClientboundRunOverPacket run) {
        super(Component.translatable(KEY +
                (run.won() ? "victory" :
                        "title")));
        this.run = run;
    }

    @Override
    protected void init() {
        top = Math.max(4, (height - CONTENT_HEIGHT) / 2);
        int x = (width - BUTTON_WIDTH) / 2;
        playAgain = addRenderableWidget(Button.builder(Component.translatable(KEY + "play_again"),
                b -> ModTitleScreen.leaveFinishedRun(true)).bounds(x, top + 140, BUTTON_WIDTH, 20).build());
        backToTitle = addRenderableWidget(Button.builder(Component.translatable(KEY + "title_screen"),
                b -> ModTitleScreen.leaveFinishedRun(false)).bounds(x, top + 164, BUTTON_WIDTH, 20).build());
        updateButtons();   // init also runs on resize: keep the elapsed delay
    }

    private void updateButtons() {
        playAgain.active = backToTitle.active = ticks >= BUTTON_DELAY;
    }

    @Override
    public void tick() {
        ticks++;
        updateButtons();
    }

    private static List<ItemStack> runes() {
        return ClientRuneState.runes.stream()
                .map(id -> RuneItem.of(
                        ModItemsRegistry.RUNE.get(),
                        id)).toList();
    }

    /**
     * 75 minutes read 1:15:00.
     */
    private static String time(int ticks) {
        int seconds = ticks / 20, minutes =
                seconds / 60;
        return minutes < 60 ?
                "%d:%02d".formatted(minutes,
                        seconds % 60)
                : "%d:%02d:%02d".formatted(
                minutes / 60, minutes % 60,
                seconds % 60);
    }

    @Override
    public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (run.won())
            g.fillGradient(0, 0, width, height,
                    0xC0101010,
                    0xD0101010);   // vanilla
            // menu colors
        else g.fillGradient(0, 0, width, height,
                0x60500000,
                0xA0803030);   // vanilla
        // death screen colors
        g.pose().pushPose();
        g.pose().scale(2F, 2F, 2F);
        g.drawCenteredString(font, title,
                width / 4, top / 2,
                run.won() ?
                        CharacterTheme.GOLD :
                        CharacterTheme.TEXT_LIGHT);
        g.pose().popPose();

        if (run.won())
            g.drawCenteredString(font,
                    Component.translatable(
                            KEY + "feats",
                            time(run.ticks()),
                            run.kills()),
                    width / 2, top + 34,
                    CharacterTheme.TEXT_LIGHT);
        else renderCause(g);
        g.drawCenteredString(font, Component.translatable(KEY + "progress", run.floor(), run.cleared(), run.total()),
                width / 2,
                top + (run.won() ? 46 : 54),
                CharacterTheme.GOLD);
        ItemStack hovered = run.won() ?
                renderBuild(g, mouseX, mouseY)
                : renderItems(g, "runes",
                "no_runes", runes(), top + 74,
                2, RUNES_PER_ROW, mouseX,
                mouseY);
        if (ModTitleScreen.ownsRunWorld())
            g.drawCenteredString(font, Component.translatable(KEY + "warning"), width / 2, top + 190,
                    CharacterTheme.TEXT_LIGHT_MUTED);

        super.render(g, mouseX, mouseY, partialTick);
        if (!hovered.isEmpty()) g.renderTooltip(font, hovered, mouseX, mouseY);
    }

    private void renderCause(GuiGraphics g) {
        int y = top + 26;
        List<FormattedCharSequence> cause =
                font.split(run.cause(),
                        Math.min(width - 20,
                                300));
        for (FormattedCharSequence line :
                cause.subList(
                0, Math.min(2, cause.size()))) {
            g.drawCenteredString(font, line,
                    width / 2, y,
                    CharacterTheme.TEXT_LIGHT);
            y += font.lineHeight + 1;
        }
    }

    /**
     * Runes and Relics of a won run. One row
     * each, as wide as it needs to be.
     */
    private ItemStack renderBuild(GuiGraphics g,
                                  int mouseX,
                                  int mouseY) {
        List<ItemStack> runes = runes();
        int perRow = Math.max(RUNES_PER_ROW,
                Math.min(runes.size(),
                        (width - 20) / SLOT));
        ItemStack rune = renderItems(g, "runes",
                "no_runes", runes, top + 62, 1,
                perRow, mouseX, mouseY);
        ItemStack relic =
                renderItems(g, "relics",
                        "no_relics",
                        run.relics(), top + 100,
                        1, perRow, mouseX,
                        mouseY);
        return rune.isEmpty() ? relic : rune;
    }

    /**
     * A heading with rows of slots below it;
     * returns the hovered item.
     */
    private ItemStack renderItems(GuiGraphics g,
                                  String heading,
                                  String none,
                                  List<ItemStack> items,
                                  int y0,
                                  int rows,
                                  int perRow,
                                  int mouseX,
                                  int mouseY) {
        g.drawCenteredString(font,
                Component.translatable(KEY +
                        (items.isEmpty() ?
                                none :
                                heading)),
                width / 2, y0,
                CharacterTheme.TEXT_LIGHT);
        ItemStack hovered = ItemStack.EMPTY;
        int shown = Math.min(items.size(),
                rows * perRow);
        for (int i = 0; i < shown; i++) {
            int row = i / perRow;
            int inRow = Math.min(perRow,
                    shown - row * perRow);
            int x = (width - inRow * SLOT) / 2 +
                    i % perRow * SLOT;
            int y = y0 + 12 + row * SLOT;
            CharacterTheme.recessed(g, x, y,
                    SLOT, SLOT,
                    CharacterTheme.SLOT);
            g.renderItem(items.get(i), x + 1,
                    y + 1);
            g.renderItemDecorations(font,
                    items.get(i), x + 1, y + 1);
            if (mouseX >= x &&
                    mouseX < x + SLOT &&
                    mouseY >= y &&
                    mouseY < y + SLOT) hovered = items.get(i);
        }
        return hovered;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
