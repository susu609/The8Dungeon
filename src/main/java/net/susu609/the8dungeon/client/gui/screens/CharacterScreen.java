package net.susu609.the8dungeon.client.gui.screens;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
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
import net.susu609.the8dungeon.client.gui.widget.character.CharacterPreview;
import net.susu609.the8dungeon.client.gui.widget.character.CharacterTheme;
import net.susu609.the8dungeon.client.gui.widget.character.ItemSlotWidget;
import net.susu609.the8dungeon.client.gui.widget.character.TraitWidget;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class CharacterScreen extends Screen {
    private static final String KEY = "screen.susu609.character.";
    private static final int TOP = 34, ROW_TOP = 62;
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
    private Button up, down, start, reset;
    private boolean resetArmed;
    private CharacterPreview preview;
    private int previousPoints = Integer.MIN_VALUE;
    private int columns, rowHeight, rowsTop, visibleRows, firstRow, maxScroll;
    private long pointsChanged;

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
        preview = new CharacterPreview(minecraft);
        tabs.clear();
        slots.clear();
        up = down = null;
        summaryX = 8;
        summaryWidth = Math.max(104, Math.min(158, width / 3));
        choicesX = summaryX + summaryWidth + 8;
        choicesWidth = Math.max(1, width - choicesX - 8);
        bottom = height - 40;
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
        columns = switch (tab) {
            case CLASS -> choicesWidth >= 330 ? 2 : 1;
            case EQUIPMENT -> Math.max(1, Math.min(6, choicesWidth / 46));
            case TRAITS -> choicesWidth >= 260 ? 2 : 1;
        };
        rowHeight = switch (tab) {
            case CLASS -> 22;
            case EQUIPMENT -> 48;
            case TRAITS -> 38;
        };
        rowsTop = ROW_TOP + (tab == Tab.TRAITS ? 12 : 0);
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
                // Wide layouts pair positive and negative columns; compact layouts keep groups
                // in order.
                List<CharacterTrait> positive = new ArrayList<>(), negative = new ArrayList<>();
                for (CharacterTrait trait : CharacterTrait.values()) {
                    (trait.isPositive() ? positive : negative).add(trait);
                }
                if (columns == 2 && positive.size() == negative.size()) {
                    for (int i = 0; i < positive.size(); i++) {
                        choices.add(new Choice(null, null, positive.get(i)));
                        choices.add(new Choice(null, null, negative.get(i)));
                    }
                } else {
                    // If future groups differ in size, fall back to one column instead of
                    // mislabelling.
                    columns = 1;
                    for (CharacterTrait trait : positive)
                        choices.add(new Choice(null, null, trait));
                    for (CharacterTrait trait : negative)
                        choices.add(new Choice(null, null, trait));
                }
            }
        }
        int rows = (choices.size() + columns - 1) / columns;
        visibleRows = Math.max(1, (bottom - rowsTop) / rowHeight);
        if (rows > visibleRows) visibleRows = Math.max(1, (bottom - rowsTop - 18) / rowHeight);
        visibleRows = Math.min(visibleRows, Math.max(1, rows));
        maxScroll = Math.max(0, rows - visibleRows);
        firstRow = Math.max(0, Math.min(firstRow, maxScroll));
        int cellWidth = choicesWidth / columns;
        for (int i = 0; i < visibleRows * columns; i++) {
            final int index = i;
            int x = choicesX + (i % columns) * cellWidth;
            int y = rowsTop + (i / columns) * rowHeight;
            int w = Math.max(1, cellWidth - 3);
            AbstractWidget button = switch (tab) {
                case CLASS -> addRenderableWidget(
                        Button.builder(Component.literal(""), b -> choose(index))
                                .bounds(x, y, w, 20).build());
                case EQUIPMENT -> addRenderableWidget(
                        new ItemSlotWidget(font, x, y, w, 46, () -> choose(index)));
                case TRAITS -> addRenderableWidget(
                        new TraitWidget(font, x, y, w, 36, () -> choose(index)));
            };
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
    private void updateButtons() {
        for (int i = 0; i < tabs.size(); i++) tabs.get(i).active = i != tab.ordinal();
        for (Slot slot : slots) {
            AbstractWidget button = slot.button();
            Choice c = choiceAt(slot.index());
            button.visible = c != null;
            button.active =
                    c != null && (selected(c) ? c.cls() == null : block(c) == SelectionBlock.NONE);
            if (c == null) continue;
            boolean selected = selected(c);
            if (button instanceof ItemSlotWidget itemWidget) {
                ItemStack stack = c.item().createStack();
                itemWidget.setStack(stack);
                itemWidget.setChoice(stack.getHoverName(), points(c), selected, button.active,
                        reason(c));
            } else if (button instanceof TraitWidget traitWidget) {
                traitWidget.setChoice(traitName(c.trait()), points(c), selected, button.active,
                        reason(c));
                traitWidget.setTrait(traitDescription(c.trait()), reason(c),
                        c.trait().isPositive());
            } else {
                String prefix = selected ? "[x] " : "[ ] ";
                String suffix = " " + points(c);
                String title = fit(name(c), button.getWidth() - 10 - font.width(prefix + suffix));
                button.setMessage(Component.literal(prefix + title + suffix));
            }
        }
        if (up != null) up.active = firstRow > 0;
        if (down != null) down.active = firstRow < maxScroll;
        start.active = creation.isValid();
        reset.setMessage(tr(resetArmed ? "reset_confirm" : "reset"));
    }

    private void renderSummary(GuiGraphics g) {
        summaryHover.clear();
        CharacterTheme.panel(g, summaryX, TOP, summaryWidth, bottom - TOP);
        int x = summaryX + 4, w = summaryWidth - 8, y = TOP + 4;
        summaryText(g, tr("summary"), x, y, w, GOLD);
        summaryText(g, className(creation.getSelectedClass()), x, y += 11, w, WHITE);
        y += 11;
        y = renderStatPreview(g, x, y, w);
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
    private void scroll(int delta) {
        int nextRow = Math.max(0, Math.min(maxScroll, firstRow + delta));
        if (nextRow != firstRow) {
            for (Slot slot : slots) if (getFocused() == slot.button()) setFocused(null);
        }
        firstRow = nextRow;
        resetArmed = false;
        updateButtons();
    }
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (maxScroll > 0 && delta != 0 && mouseX >= choicesX && mouseX < choicesX + choicesWidth
                && mouseY >= rowsTop && mouseY < bottom) {
            scroll(delta > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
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

    private Component validationMessage() {
        int cp = creation.getRemainingPoints();
        return cp < 0 ? tr("blocked.points", -cp) : tr("blocked.invalid");
    }
    private int renderStatPreview(GuiGraphics g, int x, int y, int w) {
        int str = stat(CharacterTrait.STRONG, CharacterTrait.WEAK);
        int con = stat(CharacterTrait.HEALTHY, CharacterTrait.FRAIL);
        int spd = stat(CharacterTrait.QUICK, CharacterTrait.SLOW);
        int lck = stat(CharacterTrait.LUCKY, CharacterTrait.UNLUCKY);
        String[] names = {"STR", "DEX", "CON", "INT", "SPD", "CHA", "LCK", "HP"};
        int[] values = {str, 5, con, 5, spd, 5, lck, con * 4};
        int cell = w / 2;
        boolean bars = w >= 134 && height >= 260;
        int line = bars ? 14 : 10;
        for (int i = 0; i < names.length; i++) {
            int base = i == 7 ? 20 : 5;
            int delta = values[i] - base;
            int color = delta > 0 ? GREEN : delta < 0 ? RED : WHITE;
            int sx = x + (i % 2) * cell, sy = y + (i / 2) * line;
            if (sy + 9 > bottom) continue;
            String value = names[i] + " " + values[i];
            String change = delta == 0 ? "" : (delta > 0 ? "+" : "") + delta;
            int changeWidth = change.isEmpty() ? 0 : font.width(change) + 2;
            g.drawString(font, fit(value, cell - changeWidth - 1), sx, sy, WHITE);
            if (!change.isEmpty()) g.drawString(font, change, sx + cell - changeWidth, sy, color);
            if (bars) {
                // Seven segments represent a preview scale, not the actual attribute cap.
                int units = i == 7 ? values[i] / 4 : values[i];
                int segment = Math.max(2, (cell - 9) / 7);
                for (int j = 0; j < 7; j++) {
                    int shade =
                            j < units ? (j >= 5 ? GREEN : 0xFF9C9588) : j < 5 ? RED : 0xFF454038;
                    int bx = sx + j * (segment + 1);
                    g.fill(bx, sy + 10, bx + segment, sy + 12, shade | 0xFF000000);
                }
            }
            Component detail = tr("stat." + names[i].toLowerCase(Locale.ROOT), base, values[i],
                    change.isEmpty() ? "0" : change);
            summaryHover.add(new Hover(sx, sy, cell - 1, line, detail, ItemStack.EMPTY));
        }
        return y + 4 * line;
    }

    @Override
    public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, 5, WHITE);
        int cp = creation.getRemainingPoints();
        long now = System.nanoTime();
        if (previousPoints != cp) {
            if (previousPoints != Integer.MIN_VALUE) pointsChanged = now;
            previousPoints = cp;
        }
        float pulse =
                pointsChanged == 0 ? 0 : Math.max(0f, 1f - (now - pointsChanged) / 320_000_000f);
        g.drawCenteredString(font, tr("points", cp, creation.getTotalPoints()), width / 2, 18,
                CharacterTheme.mix(cp < 0 ? RED : GOLD, 0xFFFFFF, pulse * 0.55f));
        CharacterTheme.panel(g, choicesX - 2, TOP + 24, width - choicesX - 4, bottom - TOP - 24);
        renderSummary(g);
        if (tab == Tab.TRAITS) {
            String pos = tr("positive_count", creation.getPositiveTraitCount(),
                    CharacterCreation.MAX_POSITIVE_TRAITS).getString();
            String neg = tr("negative_count", creation.getNegativeTraitCount(),
                    CharacterCreation.MAX_NEGATIVE_TRAITS).getString();
            int half = choicesWidth / 2;
            g.drawString(font, fit(pos, half - 3), choicesX + 2, ROW_TOP, GREEN);
            g.drawString(font, fit(neg, half - 3), choicesX + half + 2, ROW_TOP, RED);
        }
        if (maxScroll > 0) {
            int totalRows = (choices.size() + columns - 1) / columns;
            g.drawCenteredString(font,
                    (firstRow + 1) + "-" + (firstRow + visibleRows) + " / " + totalRows,
                    choicesX + choicesWidth / 2, bottom - 13, MUTED);
        }
        if (tab == Tab.CLASS && maxScroll == 0) {
            int y = rowsTop + visibleRows * rowHeight + 6;
            Component description = Component.translatable(
                    "class.susu609." + creation.getSelectedClass().id + ".desc");
            for (FormattedCharSequence line : font.split(description,
                    Math.max(1, choicesWidth - 8))) {
                if (y + 9 > bottom) break;
                g.drawString(font, line, choicesX + 4, y, MUTED);
                y += 10;
            }
            int previewTop = y + 5;
            int previewHeight = bottom - previewTop - 5;
            if (preview != null && previewHeight >= 46 && choicesWidth >= 60) {
                CharacterTheme.panel(g, choicesX + 4, previewTop, choicesWidth - 8, previewHeight);
                preview.render(g, choicesX + 5, previewTop + 2, choicesWidth - 10,
                        previewHeight - 4, mouseX, mouseY);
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
    private void renderChoiceDecorations(GuiGraphics g) {
        for (Slot slot : slots) {
            Choice c = choiceAt(slot.index());
            if (c == null) continue;
            AbstractWidget b = slot.button();
            if (c.cls() != null && selected(c)) {
                g.fill(b.getX(), b.getY(), b.getX() + 2, b.getY() + b.getHeight(),
                        GREEN | 0xFF000000);
            }
        }
    }
    private void renderHover(GuiGraphics g, int mx, int my) {
        for (Slot slot : slots) {
            AbstractWidget b = slot.button();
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

    private record Slot(AbstractWidget button, int index) {
    }

    private record Hover(int x, int y, int w, int h, Component text, ItemStack item) {
    }
    @Override
    public void onClose() {
        ScreenUtil.open(parent);
    }
}
