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
        super(Component.translatable(KEY + "title"));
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

    @Override
    public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fillGradient(0, 0, width, height, 0x60500000, 0xA0803030);   // vanilla death screen colors
        g.pose().pushPose();
        g.pose().scale(2F, 2F, 2F);
        g.drawCenteredString(font, title, width / 4, top / 2, CharacterTheme.TEXT_LIGHT);
        g.pose().popPose();

        int y = top + 26;
        List<FormattedCharSequence> cause = font.split(run.cause(), Math.min(width - 20, 300));
        for (FormattedCharSequence line : cause.subList(0, Math.min(2, cause.size()))) {
            g.drawCenteredString(font, line, width / 2, y, CharacterTheme.TEXT_LIGHT);
            y += font.lineHeight + 1;
        }
        g.drawCenteredString(font, Component.translatable(KEY + "progress", run.floor(), run.cleared(), run.total()),
                width / 2, top + 54, CharacterTheme.GOLD);
        ItemStack hovered = renderRunes(g, mouseX, mouseY);
        if (ModTitleScreen.ownsRunWorld())
            g.drawCenteredString(font, Component.translatable(KEY + "warning"), width / 2, top + 190,
                    CharacterTheme.TEXT_LIGHT_MUTED);

        super.render(g, mouseX, mouseY, partialTick);
        if (!hovered.isEmpty()) g.renderTooltip(font, hovered, mouseX, mouseY);
    }

    /** Draws at most two rows, enough for every Rune; returns the hovered one. */
    private ItemStack renderRunes(GuiGraphics g, int mouseX, int mouseY) {
        List<String> runes = ClientRuneState.runes;
        g.drawCenteredString(font, Component.translatable(KEY + (runes.isEmpty() ? "no_runes" : "runes")),
                width / 2, top + 74, CharacterTheme.TEXT_LIGHT);
        ItemStack hovered = ItemStack.EMPTY;
        int shown = Math.min(runes.size(), 2 * RUNES_PER_ROW);
        for (int i = 0; i < shown; i++) {
            int row = i / RUNES_PER_ROW;
            int inRow = Math.min(RUNES_PER_ROW, shown - row * RUNES_PER_ROW);
            int x = (width - inRow * SLOT) / 2 + i % RUNES_PER_ROW * SLOT;
            int y = top + 88 + row * SLOT;
            ItemStack stack = RuneItem.of(ModItemsRegistry.RUNE.get(), runes.get(i));
            CharacterTheme.recessed(g, x, y, SLOT, SLOT, CharacterTheme.SLOT);
            g.renderItem(stack, x + 1, y + 1);
            if (mouseX >= x && mouseX < x + SLOT && mouseY >= y && mouseY < y + SLOT) hovered = stack;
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
