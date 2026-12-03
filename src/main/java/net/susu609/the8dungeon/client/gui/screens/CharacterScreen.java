package net.susu609.the8dungeon.client.gui.screens;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.susu609.the8dungeon.character.CharacterClass;
import net.susu609.the8dungeon.character.CharacterCreation;
import net.susu609.the8dungeon.character.CharacterCreation.SelectionBlock;
import net.susu609.the8dungeon.character.CharacterTrait;
import net.susu609.the8dungeon.character.StarterItem;
import net.susu609.the8dungeon.client.gui.ScreenUtil;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class CharacterScreen extends Screen {
    private static final String KEY = "screen.susu609.character.";
    private static final int TOP = 34, ROW_TOP = 62, ROW_HEIGHT = 22;
    private static final int GOLD = 0xE8C77B, GREEN = 0xA4D38D, RED = 0xFF8880;
    private static final int WHITE = 0xEEEEEE, MUTED = 0xB8B8B8;
    private final List<Choice> choices = new ArrayList<>();
    private final List<Slot> slots = new ArrayList<>();
    private final List<Hover> summaryHover = new ArrayList<>();
    private final List<Button> tabs = new ArrayList<>();

    private final Screen parent;
    private final Consumer<CharacterCreation> onStart;
    private final CharacterCreation creation = new CharacterCreation();
    private Tab tab = Tab.CLASS;
    private int summaryX, summaryWidth, choicesX, choicesWidth, bottom;
    private int columns, visibleRows, firstRow, maxScroll;
    private Button up, down, start, reset;
    private boolean resetArmed;

    private static Component tr(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }

    private static Component className(CharacterClass cls) {
        return Component.translatable("class.susu609." + cls.id);
    }

    private static Component traitName(CharacterTrait trait) {
        return Component.translatable("trait.susu609." + trait.id);
    }

    private static Component traitDescription(CharacterTrait trait) {
        return Component.translatable("trait.susu609." + trait.id + ".desc");
    }

    public CharacterScreen(Screen parent, Consumer<CharacterCreation> onStart) {
        super(Component.translatable("screen.susu609.character"));
        this.parent = parent;
        this.onStart = onStart;
    }

    @Override
    protected void init() {
        clearWidgets();
        setFocused(null);
        tabs.clear();
        slots.clear();
        up = down = null;
        summaryX = 8;
        summaryWidth = Math.max(104, Math.min(158, width / 3));
        choicesX = summaryX + summaryWidth + 8;
        choicesWidth = Math.max(1, width - choicesX - 8);
        bottom = height - 40;
        columns = choicesWidth >= 330 ? 2 : 1;
        // Space for the scroll controls is reserved only when a list overflows.
        int tabWidth = choicesWidth / Tab.values().length;
        for (Tab value : Tab.values()) {
            Button button = addRenderableWidget(
                    Button.builder(tr("tab." + value.name().toLowerCase(Locale.ROOT)), b -> {
                        tab = value;
                        firstRow = 0;
                        resetArmed = false;
                        rebuildChoices();
                    }).bounds(choicesX + value.ordinal() * tabWidth, TOP, Math.max(1, tabWidth - 2),
                            20).build());
            tabs.add(button);
        }
        int buttonWidth = Math.max(1, (width - 24) / 3);
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> onClose())
                .bounds(8, height - 26, buttonWidth, 20).build());
        reset = addRenderableWidget(Button.builder(tr("reset"), b -> {
            if (resetArmed) {
                creation.reset();
                resetArmed = false;
                updateButtons();
            } else {
                resetArmed = true;
                updateButtons();
            }
        }).bounds(12 + buttonWidth, height - 26, buttonWidth, 20).build());
        start = addRenderableWidget(
                Button.builder(Component.translatable("screen.susu609.start"), b -> {
                    if (creation.isValid()) onStart.accept(creation);
                }).bounds(16 + 2 * buttonWidth, height - 26, buttonWidth, 20).build());
        rebuildChoices();
    }

    private void rebuildChoices() {
        // Only tab changes / resize replace choice widgets, never selection changes.
        for (Slot slot : slots) {
            if (getFocused() == slot.button()) setFocused(null);
            removeWidget(slot.button());
        }
        slots.clear();
        if (up != null) {
            if (getFocused() == up) setFocused(null);
            removeWidget(up);
        }
        if (down != null) {
            if (getFocused() == down) setFocused(null);
            removeWidget(down);
        }
        up = down = null;
        choices.clear();
        switch (tab) {
            case CLASS -> {
                for (CharacterClass cls : CharacterClass.values())
                    choices.add(new Choice(cls, null, null));
            }
            case EQUIPMENT -> {
                for (StarterItem item : StarterItem.values())
                    choices.add(new Choice(null, item, null));
            }
            case TRAITS -> {
                for (CharacterTrait trait : CharacterTrait.values())
                    choices.add(new Choice(null, null, trait));
            }
        }
        int rows = (choices.size() + columns - 1) / columns;
        visibleRows = Math.max(1, (bottom - ROW_TOP) / ROW_HEIGHT);
        if (rows > visibleRows) visibleRows = Math.max(1, (bottom - ROW_TOP - 18) / ROW_HEIGHT);
        visibleRows = Math.min(visibleRows, Math.max(1, rows));
        maxScroll = Math.max(0, rows - visibleRows);
        firstRow = Math.max(0, Math.min(firstRow, maxScroll));
        int cellWidth = choicesWidth / columns;
        for (int i = 0; i < visibleRows * columns; i++) {
            final int index = i;
            Button button =
                    addRenderableWidget(Button.builder(Component.literal(""), b -> choose(index))
                            .bounds(choicesX + (i % columns) * cellWidth,
                                    ROW_TOP + (i / columns) * ROW_HEIGHT,
                                    Math.max(1, cellWidth - 3), 20).build());
            slots.add(new Slot(button, i));
        }
        if (maxScroll > 0) {
            up = addRenderableWidget(Button.builder(Component.literal("^"), b -> scroll(-1))
                    .bounds(choicesX, bottom - 16, 20, 16).build());
            down = addRenderableWidget(Button.builder(Component.literal("v"), b -> scroll(1))
                    .bounds(choicesX + choicesWidth - 23, bottom - 16, 20, 16).build());
        }
        updateButtons();
    }

    private Choice choiceAt(int index) {
        int actual = firstRow * columns + index;
        return actual < choices.size() ? choices.get(actual) : null;
    }

    private boolean selected(Choice c) {
        if (c.cls() != null) return creation.getSelectedClass() == c.cls();
        if (c.item() != null) return creation.hasItem(c.item());
        return creation.hasTrait(c.trait());
    }

    private SelectionBlock block(Choice c) {
        if (c.cls() != null)
            return selected(c) ? SelectionBlock.ALREADY_SELECTED : SelectionBlock.NONE;
        if (c.item() != null) return creation.getItemSelectionBlock(c.item());
        return creation.getTraitSelectionBlock(c.trait());
    }

    private String name(Choice c) {
        if (c.cls() != null) return className(c.cls()).getString();
        if (c.item() != null)
            return c.item().createStack().getHoverName().getString() + " x" + c.item().count;
        return traitName(c.trait()).getString();
    }

    private String points(Choice c) {
        int amount = c.cls() != null ? c.cls().creationBonus :
                c.item() != null ? -c.item().cost : -c.trait().cost;
        return (amount >= 0 ? "+" : "") + amount + " CP";
    }

    private String fit(String text, int maxWidth) {
        if (maxWidth <= 0) return "";
        if (font.width(text) <= maxWidth) return text;
        if (maxWidth < font.width("...")) return "";
        return font.plainSubstrByWidth(text, maxWidth - font.width("...")) + "...";
    }

    private void updateButtons() {
        for (int i = 0; i < tabs.size(); i++) tabs.get(i).active = i != tab.ordinal();
        for (Slot slot : slots) {
            Button button = slot.button();
            Choice c = choiceAt(slot.index());
            button.visible = c != null;
            button.active =
                    c != null && (selected(c) ? c.cls() == null : block(c) == SelectionBlock.NONE);
            if (c == null) continue;
            boolean selected = selected(c);
            String prefix = selected ? "[x] " : "[ ] ";
            String suffix = " " + points(c);
            int reserve = c.item() == null ? 10 : 42;
            String title = fit(name(c), button.getWidth() - reserve - font.width(prefix + suffix));
            button.setMessage(Component.literal(prefix + title + suffix));
        }
        if (up != null) up.active = firstRow > 0;
        if (down != null) down.active = firstRow < maxScroll;
        start.active = creation.isValid();
        reset.setMessage(tr(resetArmed ? "reset_confirm" : "reset"));
    }

    private void choose(int index) {
        Choice c = choiceAt(index);
        if (c == null) return;
        if (!selected(c) && block(c) != SelectionBlock.NONE) return;
        resetArmed = false;
        if (c.cls() != null) creation.setSelectedClass(c.cls());
        else if (c.item() != null) creation.toggleItem(c.item());
        else creation.toggleTrait(c.trait());
        updateButtons();
    }

    private void scroll(int delta) {
        firstRow = Math.max(0, Math.min(maxScroll, firstRow + delta));
        resetArmed = false;
        updateButtons();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (maxScroll > 0 && delta != 0 && mouseX >= choicesX && mouseX < choicesX + choicesWidth
                && mouseY >= ROW_TOP && mouseY < bottom) {
            scroll(delta > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    private Component reason(Choice c) {
        if (selected(c)) return tr(c.cls() != null ? "selected" : "remove_hint");
        return switch (block(c)) {
            case NONE -> tr("select_hint");
            case NOT_ENOUGH_POINTS -> tr("blocked.points", Math.max(0,
                    (c.item() != null ? c.item().cost : c.trait().cost) -
                            creation.getRemainingPoints()));
            case CONFLICT ->
                    tr("blocked.conflict", traitName(creation.findConflictingTrait(c.trait())));
            case POSITIVE_LIMIT -> tr("blocked.positive", CharacterCreation.MAX_POSITIVE_TRAITS);
            case NEGATIVE_LIMIT -> tr("blocked.negative", CharacterCreation.MAX_NEGATIVE_TRAITS);
            case REFUND_LIMIT -> tr("blocked.refund", CharacterCreation.MAX_TRAIT_REFUND);
            case ALREADY_SELECTED -> tr("selected");
            case INVALID -> tr("blocked.invalid");
        };
    }

    private int stat(CharacterTrait positive, CharacterTrait negative) {
        return 5 + (creation.hasTrait(positive) ? 1 : 0) - (creation.hasTrait(negative) ? 1 : 0);
    }

    private void summaryText(GuiGraphics g, Component text, int x, int y, int w, int color) {
        if (y + 9 > bottom) return;
        g.drawString(font, fit(text.getString(), w), x, y, color);
        summaryHover.add(new Hover(x, y, w, 10, text, ItemStack.EMPTY));
    }

    private void renderSummary(GuiGraphics g) {
        summaryHover.clear();
        g.fill(summaryX, TOP, summaryX + summaryWidth, bottom, 0xCC191919);
        int x = summaryX + 4, w = summaryWidth - 8, y = TOP + 4;
        summaryText(g, tr("summary"), x, y, w, GOLD);
        summaryText(g, className(creation.getSelectedClass()), x, y += 11, w, WHITE);
        int str = stat(CharacterTrait.STRONG, CharacterTrait.WEAK);
        int con = stat(CharacterTrait.HEALTHY, CharacterTrait.FRAIL);
        int spd = stat(CharacterTrait.QUICK, CharacterTrait.SLOW);
        int lck = stat(CharacterTrait.LUCKY, CharacterTrait.UNLUCKY);
        String[] names = {"STR", "DEX", "CON", "INT", "SPD", "CHA", "LCK", "HP"};
        int[] values = {str, 5, con, 5, spd, 5, lck, con * 4};
        y += 11;
        for (int i = 0; i < names.length; i++) {
            int base = i == 7 ? 20 : 5;
            int color = values[i] > base ? GREEN : values[i] < base ? RED : WHITE;
            summaryText(g, Component.literal(names[i] + " " + values[i]), x + (i % 2) * (w / 2),
                    y + (i / 2) * 10, w / 2 - 1, color);
        }
        y += 40;
        summaryText(g, tr("items_summary", creation.getSelectedItems().size()), x, y, w, GOLD);
        y += 11;
        int perRow = Math.max(1, w / 18), index = 0;
        for (StarterItem item : StarterItem.values()) {
            if (!creation.hasItem(item)) continue;
            int ix = x + (index % perRow) * 18, iy = y + (index / perRow) * 18;
            if (iy + 16 <= bottom) {
                ItemStack stack = item.createStack();
                g.fill(ix, iy, ix + 17, iy + 17, 0xFF353535);
                g.renderItem(stack, ix, iy);
                g.renderItemDecorations(font, stack, ix, iy);
                summaryHover.add(new Hover(ix, iy, 18, 18, stack.getHoverName(), stack));
            }
            index++;
        }
        if (index == 0) summaryText(g, tr("none"), x, y + 3, w, MUTED);
        y += Math.max(1, (index + perRow - 1) / perRow) * 18 + 1;
        summaryText(g, tr("traits_summary", creation.getPositiveTraitCount(),
                creation.getNegativeTraitCount()), x, y, w, GOLD);
        y += 11;
        if (creation.getSelectedTraits().isEmpty()) summaryText(g, tr("none"), x, y, w, MUTED);
        for (CharacterTrait trait : CharacterTrait.values()) {
            if (!creation.hasTrait(trait)) continue;
            summaryText(g,
                    Component.literal(trait.isPositive() ? "+ " : "- ").append(traitName(trait)),
                    x, y, w, trait.isPositive() ? GREEN : RED);
            y += 10;
        }
    }

    private boolean over(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    private void tooltip(GuiGraphics g, List<Component> text, int mx, int my) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (Component line : text)
            lines.addAll(font.split(line, Math.max(60, Math.min(220, width - 24))));
        g.renderTooltip(font, lines, mx, my);
    }

    private void renderChoiceDecorations(GuiGraphics g) {
        for (Slot slot : slots) {
            Choice c = choiceAt(slot.index());
            if (c == null) continue;
            Button b = slot.button();
            if (selected(c)) {
                g.fill(b.getX(), b.getY(), b.getX() + 2, b.getY() + b.getHeight(),
                        GREEN | 0xFF000000);
            }
            if (c.item() != null && b.getWidth() >= 64) {
                ItemStack stack = c.item().createStack();
                g.renderItem(stack, b.getX() + 3, b.getY() + 2);
            }
        }
    }

    private void renderHover(GuiGraphics g, int mx, int my) {
        for (Slot slot : slots) {
            Button b = slot.button();
            Choice c = choiceAt(slot.index());
            if (c == null || !over(mx, my, b.getX(), b.getY(), b.getWidth(), b.getHeight()))
                continue;
            List<Component> lines = new ArrayList<>();
            if (c.item() != null) {
                lines.addAll(Screen.getTooltipFromItem(minecraft, c.item().createStack()));
                lines.add(Component.literal(points(c)));
            } else {
                lines.add(Component.literal(name(c) + " (" + points(c) + ")"));
            }
            if (c.cls() != null)
                lines.add(Component.translatable("class.susu609." + c.cls().id + ".desc"));
            if (c.trait() != null) lines.add(traitDescription(c.trait()));
            lines.add(reason(c));
            tooltip(g, lines, mx, my);
            return;
        }
        for (Hover h : summaryHover) {
            if (!over(mx, my, h.x(), h.y(), h.w(), h.h())) continue;
            if (!h.item().isEmpty()) g.renderTooltip(font, h.item(), mx, my);
            else tooltip(g, List.of(h.text()), mx, my);
            return;
        }
        if (!start.active &&
                over(mx, my, start.getX(), start.getY(), start.getWidth(), start.getHeight())) {
            tooltip(g, List.of(validationMessage()), mx, my);
        }
    }

    private Component validationMessage() {
        int cp = creation.getRemainingPoints();
        return cp < 0 ? tr("blocked.points", -cp) : tr("blocked.invalid");
    }

    @Override
    public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, 5, WHITE);
        int cp = creation.getRemainingPoints();
        g.drawCenteredString(font, tr("points", cp, creation.getTotalPoints()), width / 2, 18,
                cp < 0 ? RED : GOLD);
        g.fill(choicesX - 2, TOP + 24, width - 6, bottom, 0x99191919);
        renderSummary(g);
        if (maxScroll > 0) {
            int totalRows = (choices.size() + columns - 1) / columns;
            g.drawCenteredString(font,
                    (firstRow + 1) + "-" + (firstRow + visibleRows) + " / " + totalRows,
                    choicesX + choicesWidth / 2, bottom - 13, MUTED);
        }
        if (tab == Tab.CLASS && maxScroll == 0) {
            int y = ROW_TOP + visibleRows * ROW_HEIGHT + 6;
            Component description = Component.translatable(
                    "class.susu609." + creation.getSelectedClass().id + ".desc");
            for (FormattedCharSequence line : font.split(description,
                    Math.max(1, choicesWidth - 8))) {
                if (y + 9 > bottom) break;
                g.drawString(font, line, choicesX + 4, y, MUTED);
                y += 10;
            }
        }
        Component status = resetArmed ? tr("reset_warning") :
                creation.isValid() ? tr("ready") : validationMessage();
        g.drawCenteredString(font, fit(status.getString(), width - 16), width / 2, height - 36,
                resetArmed ? GOLD : creation.isValid() ? GREEN : RED);
        super.render(g, mouseX, mouseY, partialTick);
        renderChoiceDecorations(g);
        renderHover(g, mouseX, mouseY);
    }

    private enum Tab {CLASS, EQUIPMENT, TRAITS}

    private record Choice(CharacterClass cls, StarterItem item, CharacterTrait trait) {
    }

    private record Slot(Button button, int index) {
    }

    private record Hover(int x, int y, int w, int h, Component text, ItemStack item) {
    }
    @Override
    public void onClose() {
        ScreenUtil.open(parent);
    }
}
