package net.susu609.the8dungeon.client.gui.screens;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.narration.NarrationElementOutput;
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
    /**
     * Inner padding of a container panel
     * (2px bevel + spacing, as in vanilla).
     */
    private static final int PAD = 6;    /**
     * Top of the tab row; both panels start
     * one tab height below.
     */
    private static final int TOP = 32,
            TAB_HEIGHT = 20, PANEL_TOP =
            TOP + TAB_HEIGHT - 1;
    private static final int PREVIEW_MIN = 46,
            PREVIEW_MAX = 96;
    private final List<Hover> summaryHover =
            new ArrayList<>();

    private final List<Choice> choices = new ArrayList<>();
    private final List<Slot> slots = new ArrayList<>();
    private final List<TabButton> tabs =
            new ArrayList<>();
    private int summaryX, summaryWidth, choicesX,
            choicesWidth, bottom;

    private final Screen parent;
    private final Consumer<CharacterCreation> onStart;
    private final CharacterCreation creation = new CharacterCreation();
    private Tab tab = Tab.CLASS;
    private int panelX, panelWidth, innerBottom;
    private int summaryScroll, summaryMaxScroll,
            summaryViewTop, summaryViewBottom;

    @Override
    protected void init() {
        clearWidgets();
        setFocused(null);
        preview = new CharacterPreview(minecraft);
        tabs.clear();
        slots.clear();
        up = down = null;
        summaryX = 6;
        summaryWidth = Math.max(112,
                Math.min(172, width / 3));
        panelX = summaryX + summaryWidth + 4;
        panelWidth = Math.max(16,
                width - panelX - 6);
        choicesX = panelX + PAD + 1;
        choicesWidth = Math.max(1,
                panelWidth - 2 * PAD - 2);
        bottom = height - 40;
        innerBottom = bottom - PAD;
        // Tabs sit on the panel's top edge;
        // the active one merges into the panel.
        int tabWidth = Math.max(1,
                (panelWidth - 4) / Tab.values().length);
        for (Tab value : Tab.values()) {
            TabButton button =
                    addRenderableWidget(
                            new TabButton(font,
                                    panelX + 2 +
                                            value.ordinal() *
                                                    tabWidth,
                                    TOP,
                                    tabWidth -
                                            1,
                                    TAB_HEIGHT,
                                    tr("tab." +
                                            value.name()
                                                    .toLowerCase(
                                                            Locale.ROOT)),
                                    () -> {
                                        if (tab ==
                                                value)
                                            return;
                                        tab =
                                                value;
                                        firstRow =
                                                0;
                                        resetArmed =
                                                false;
                                        rebuildChoices();
            }));
            tabs.add(button);
        }
        int buttonWidth = Math.max(1,
                (width - 20) / 3);
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK,
                        b -> onClose())
                .bounds(6, height - 26,
                        buttonWidth, 20).build());
        reset = addRenderableWidget(Button.builder(tr("reset"), b -> {
            if (resetArmed) {
                creation.reset();
                resetArmed = false;
                updateButtons();
            } else {
                resetArmed = true;
                updateButtons();
            }
        }).bounds(10 + buttonWidth, height - 26,
                buttonWidth, 20).build());
        start = addRenderableWidget(
                Button.builder(Component.translatable("screen.susu609.start"), b -> {
                    if (creation.isValid()) onStart.accept(
                            creation);
                }).bounds(14 + 2 * buttonWidth,
                        height - 26,
                        buttonWidth, 20).build());
        rebuildChoices();
    }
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
            case CLASS -> choicesWidth >= 330 ?
                    2 : 1;
            case EQUIPMENT -> Math.max(1,
                    Math.min(8,
                            choicesWidth / 48));
            case TRAITS -> choicesWidth >= 260 ? 2 : 1;
        };
        rowHeight = switch (tab) {
            case CLASS -> 22;
            case EQUIPMENT ->
                    ItemSlotWidget.HEIGHT + 3;
            case TRAITS -> TraitWidget.HEIGHT +
                    3;
        };
        rowsTop = PANEL_TOP + PAD + 2 +
                (tab == Tab.TRAITS ? 12 : 0);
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
        int rows = (choices.size() + columns -
                1) / columns;
        visibleRows = Math.max(1,
                (innerBottom - rowsTop) /
                        rowHeight);
        if (rows > visibleRows)
            visibleRows = Math.max(1,
                    (innerBottom - rowsTop - 18) / rowHeight);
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
                        Button.builder(Component.literal(""),
                                        b -> choose(
                                                index))
                                .bounds(x + 1,
                                        y + 1
                                        ,
                                        w - 2
                                        , 20).build());
                case EQUIPMENT ->
                        addRenderableWidget(
                                new ItemSlotWidget(
                                        font, x,
                                        y, w,
                                        ItemSlotWidget.HEIGHT,
                                        () -> choose(index)));
                case TRAITS ->
                        addRenderableWidget(
                                new TraitWidget(
                                        font, x,
                                        y, w,
                                        TraitWidget.HEIGHT,
                                        () -> choose(index)));
            };
            slots.add(new Slot(button, i));
        }
        if (maxScroll > 0) {
            up = addRenderableWidget(Button.builder(Component.literal(
                            "^"), b -> scroll(-1))
                    .bounds(choicesX,
                            innerBottom - 16,
                            20, 16).build());
            down = addRenderableWidget(Button.builder(Component.literal(
                            "v"), b -> scroll(1))
                    .bounds(choicesX +
                                    choicesWidth - 20,
                            innerBottom - 16,
                            20, 16).build());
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

    private int stat(CharacterTrait positive, CharacterTrait negative) {
        return 5 + (creation.hasTrait(positive) ? 1 : 0) - (creation.hasTrait(negative) ?
                1 : 0);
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

    /** Draws one summary line inside the
     * scrolled view; hover only where fully
     * visible. */
    private void summaryText(GuiGraphics g, Component text, int x, int y,
                             int w, int color) {
        if (y + 9 <= summaryViewTop ||
                y >= summaryViewBottom) return;
        g.drawString(font,
                fit(text.getString(), w), x, y,
                color, false);
        if (y >= summaryViewTop &&
                y + 9 <= summaryViewBottom)
            summaryHover.add(
                    new Hover(x, y, w, 10,
                            text,
                            ItemStack.EMPTY));
    }

    private void updateButtons() {
        for (int i = 0; i < tabs.size(); i++)
            tabs.get(i).current =
                    i == tab.ordinal();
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
                // Selection is drawn as a
                // frame + check in
                // renderChoiceDecorations.
                String suffix =
                        "  " + points(c);
                String title = fit(name(c),
                        button.getWidth() - 28 -
                                font.width(
                                        suffix));
                button.setMessage(
                        Component.literal(title + suffix));
            }
        }
        if (up != null) up.active = firstRow > 0;
        if (down != null) down.active = firstRow < maxScroll;
        start.active = creation.isValid();
        reset.setMessage(tr(resetArmed ? "reset_confirm" :
                "reset"));
    }

    private void renderSummary(GuiGraphics g,
                               int mouseX,
                               int mouseY) {
        summaryHover.clear();
        int panelHeight = bottom - PANEL_TOP;
        CharacterTheme.panel(g, summaryX,
                PANEL_TOP, summaryWidth,
                panelHeight);
        int x = summaryX + PAD + 1, w =
                summaryWidth - 2 * PAD - 2,
                top = PANEL_TOP + PAD;
        g.drawString(font,
                fit(tr("summary").getString(),
                        w), x, top,
                CharacterTheme.TEXT, false);
        top += 11;
        // The preview stays on every tab; it
        // is dropped first when height is
        // short.
        int previewHeight =
                Math.min(PREVIEW_MAX,
                        (bottom - top) / 3);
        if (preview != null &&
                previewHeight >= PREVIEW_MIN) {
            CharacterTheme.recessed(g, x, top,
                    w, previewHeight,
                    CharacterTheme.PREVIEW);
            preview.render(g, x + 1, top + 1,
                    w - 2, previewHeight - 2,
                    mouseX, mouseY);
            top += previewHeight + 4;
        }
        summaryViewTop = top;
        summaryViewBottom = bottom - PAD;
        boolean overflow = summaryMaxScroll > 0;
        int textWidth = overflow ? w - 6 : w;
        g.enableScissor(x, summaryViewTop,
                x + w, summaryViewBottom);
        int y = summaryViewTop - summaryScroll;
        summaryText(g, className(
                        creation.getSelectedClass()), x,
                y, textWidth,
                CharacterTheme.TEXT);
        y += 11;
        y = renderStatPreview(g, x, y,
                textWidth);
        CharacterTheme.separator(g, x, y - 2,
                textWidth);
        y += 2;
        summaryText(g, tr("items_summary",
                        creation.getSelectedItems()
                                .size()), x, y,
                textWidth,
                CharacterTheme.TEXT);
        y += 11;
        int perRow = Math.max(1,
                textWidth / 18), index = 0;
        for (StarterItem item : StarterItem.values()) {
            if (!creation.hasItem(item)) continue;
            int ix = x + (index % perRow) * 18, iy = y +
                    (index / perRow) * 18;
            if (iy + 18 > summaryViewTop &&
                    iy < summaryViewBottom) {
                ItemStack stack =
                        item.createStack();
                CharacterTheme.recessed(g, ix,
                        iy, 18, 18,
                        CharacterTheme.SLOT);
                g.renderItem(stack, ix + 1,
                        iy + 1);
                g.renderItemDecorations(font,
                        stack, ix + 1, iy + 1);
                if (iy >= summaryViewTop &&
                        iy + 18 <=
                                summaryViewBottom)
                    summaryHover.add(
                            new Hover(ix, iy,
                                    18, 18,
                                    stack.getHoverName(), stack));
            }
            index++;
        }
        if (index == 0) {
            summaryText(g, tr("none"), x, y,
                    textWidth,
                    CharacterTheme.TEXT_MUTED);
            y += 12;
        } else {
            y += ((index + perRow - 1) / perRow) * 18 + 3;
        }
        summaryText(g, tr("traits_summary", creation.getPositiveTraitCount(),
                        creation.getNegativeTraitCount()),
                x, y,
                textWidth, CharacterTheme.TEXT);
        y += 11;
        if (creation.getSelectedTraits()
                .isEmpty()) {
            summaryText(g, tr("none"), x, y,
                    textWidth,
                    CharacterTheme.TEXT_MUTED);
            y += 10;
        }
        for (CharacterTrait trait : CharacterTrait.values()) {
            if (!creation.hasTrait(trait)) continue;
            summaryText(g,
                    Component.literal(trait.isPositive() ? "+ " : "- ").append(
                            traitName(trait)),
                    x, y, textWidth,
                    trait.isPositive() ?
                            CharacterTheme.GREEN_DARK :
                            CharacterTheme.RED_DARK);
            y += 10;
        }
        g.disableScissor();
        // Content height is known only after
        // drawing; the clamp applies from
        // the next frame.
        int content = y + summaryScroll -
                summaryViewTop;
        int view = Math.max(1,
                summaryViewBottom -
                        summaryViewTop);
        summaryMaxScroll =
                Math.max(0, content - view);
        summaryScroll = Math.max(0,
                Math.min(summaryScroll,
                        summaryMaxScroll));
        if (summaryMaxScroll > 0) {
            int trackX = x + w - 4;
            CharacterTheme.recessed(g, trackX,
                    summaryViewTop, 4, view,
                    CharacterTheme.SLOT);
            int thumb = Math.max(8,
                    view * view / content);
            int thumbY = summaryViewTop +
                    (view - thumb) *
                            summaryScroll /
                            summaryMaxScroll;
            CharacterTheme.raised(g, trackX,
                    thumbY, 4, thumb,
                    CharacterTheme.PANEL);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY,
                                 double delta) {
        if (summaryMaxScroll > 0 &&
                delta != 0 && mouseX >= summaryX
                && mouseX <
                summaryX + summaryWidth &&
                mouseY >= summaryViewTop
                && mouseY < summaryViewBottom) {
            summaryScroll = Math.max(0,
                    Math.min(summaryMaxScroll,
                            summaryScroll -
                                    (int) Math.signum(
                                            delta) *
                                            10));
            return true;
        }
        if (maxScroll > 0 && delta != 0 &&
                mouseX >= panelX &&
                mouseX < panelX + panelWidth
                && mouseY >= rowsTop && mouseY < innerBottom) {
            scroll(delta > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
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
            int color = delta > 0 ?
                    CharacterTheme.GREEN_DARK :
                    delta < 0 ?
                            CharacterTheme.RED_DARK : CharacterTheme.TEXT;
            int sx = x + (i % 2) * cell, sy = y + (i / 2) * line;
            String value = names[i] + " " + values[i];
            String change = delta == 0 ? "" : (delta > 0 ? "+" : "") + delta;
            int changeWidth = change.isEmpty() ? 0 :
                    font.width(change) + 2;
            boolean shown = sy + line >
                    summaryViewTop &&
                    sy < summaryViewBottom;
            if (shown) {
                g.drawString(font, fit(value,
                                cell - changeWidth - 1),
                        sx, sy,
                        delta == 0 ?
                                CharacterTheme.TEXT :
                                color, false);
                if (!change.isEmpty())
                    g.drawString(font, change,
                            sx + cell -
                                    changeWidth,
                            sy, color, false);
            }
            if (bars && shown) {
                // Seven segments represent a preview scale, not the actual attribute cap.
                int units = i == 7 ? values[i] / 4 : values[i];
                int segment = Math.max(2, (cell - 9) / 7);
                for (int j = 0; j < 7; j++) {
                    // Filled = dark gray,
                    // above base = green,
                    // missing base = red,
                    // empty = slot.
                    int shade = j < units ?
                            (j >= 5 ?
                                    CharacterTheme.GREEN_DARK :
                                    CharacterTheme.SHADOW) :
                            j < 5 ?
                                    CharacterTheme.RED_DARK : CharacterTheme.SLOT;
                    int bx = sx +
                            j * (segment + 1);
                    g.fill(bx, sy + 10,
                            bx + segment,
                            sy + 12, shade);
                }
            }
            Component detail = tr("stat." + names[i].toLowerCase(Locale.ROOT), base, values[i],
                    change.isEmpty() ? "0" :
                            change);
            if (sy >= summaryViewTop &&
                    sy + 9 <= summaryViewBottom)
                summaryHover.add(
                        new Hover(sx, sy,
                                cell - 1, line,
                                detail,
                                ItemStack.EMPTY));
        }
        return y + 4 * line + 3;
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

    @Override
    public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.drawCenteredString(font, title,
                width / 2, 5,
                CharacterTheme.TEXT_LIGHT);
        int cp = creation.getRemainingPoints();
        long now = System.nanoTime();
        if (previousPoints != cp) {
            if (previousPoints != Integer.MIN_VALUE) pointsChanged = now;
            previousPoints = cp;
        }
        float pulse =
                pointsChanged == 0 ? 0 : Math.max(0f, 1f - (now - pointsChanged) /
                        320_000_000f);
        // Subtle brighten on change; red
        // only while the budget is overspent.
        g.drawCenteredString(font, tr("points", cp, creation.getTotalPoints()),
                width / 2, 18,
                CharacterTheme.mix(cp < 0 ?
                                CharacterTheme.RED :
                                CharacterTheme.GOLD,
                        CharacterTheme.HOVER,
                        pulse * 0.6f));
        CharacterTheme.panel(g, panelX,
                PANEL_TOP, panelWidth,
                bottom - PANEL_TOP);
        renderSummary(g, mouseX, mouseY);
        if (tab == Tab.TRAITS) {
            String pos = tr("positive_count", creation.getPositiveTraitCount(),
                    CharacterCreation.MAX_POSITIVE_TRAITS).getString();
            String neg = tr("negative_count", creation.getNegativeTraitCount(),
                    CharacterCreation.MAX_NEGATIVE_TRAITS).getString();
            int half = choicesWidth / 2;
            int headerY = PANEL_TOP + PAD + 2;
            g.drawString(font,
                    fit(pos, half - 3),
                    choicesX + 1, headerY,
                    CharacterTheme.GREEN_DARK,
                    false);
            g.drawString(font,
                    fit(neg, half - 3),
                    choicesX + half + 1,
                    headerY,
                    CharacterTheme.RED_DARK,
                    false);
        }
        if (maxScroll > 0) {
            int totalRows = (choices.size() +
                    columns - 1) / columns;
            String range =
                    (firstRow + 1) + "-" +
                            (firstRow +
                                    visibleRows) +
                            " / " + totalRows;
            g.drawString(font, range, choicesX +
                            (choicesWidth -
                                    font.width(range)) /
                                    2,
                    innerBottom - 12,
                    CharacterTheme.TEXT_MUTED
                    , false);
        }
        if (tab == Tab.CLASS &&
                maxScroll == 0) {
            int y = rowsTop +
                    visibleRows * rowHeight + 3;
            CharacterTheme.separator(g,
                    choicesX, y, choicesWidth);
            y += 6;
            Component description = Component.translatable(
                    "class.susu609." + creation.getSelectedClass().id + ".desc");
            for (FormattedCharSequence line : font.split(
                    description,
                    Math.max(1, choicesWidth -
                            4))) {
                if (y + 9 > innerBottom) break;
                g.drawString(font, line,
                        choicesX + 2, y,
                        CharacterTheme.TEXT_MUTED, false);
                y += 10;
            }
        }
        Component status = resetArmed ? tr("reset_warning") :
                creation.isValid() ? tr("ready") : validationMessage();
        g.drawCenteredString(font, fit(status.getString(), width - 16),
                width / 2, height - 36,
                resetArmed ?
                        CharacterTheme.GOLD :
                        creation.isValid() ?
                                CharacterTheme.GREEN : CharacterTheme.RED);
        super.render(g, mouseX, mouseY, partialTick);
        renderChoiceDecorations(g);
        renderHover(g, mouseX, mouseY);
    }

    private void renderChoiceDecorations(GuiGraphics g) {
        for (Slot slot : slots) {
            Choice c = choiceAt(slot.index());
            if (c == null) continue;
            AbstractWidget b = slot.button();
            if (c.cls() != null &&
                    selected(c)) {
                // Frame around the native
                // button plus a check,
                // instead of a colored fill.
                CharacterTheme.outline(g,
                        b.getX() - 1,
                        b.getY() - 1,
                        b.getWidth() + 2,
                        b.getHeight() + 2,
                        CharacterTheme.GREEN_DARK);
                CharacterTheme.check(g,
                        b.getX() + 5,
                        b.getY() + 7);
            }
        }
    }

    private enum Tab {CLASS, EQUIPMENT, TRAITS}

    private record Choice(CharacterClass cls, StarterItem item, CharacterTrait trait) {
    }

    private record Hover(int x, int y, int w, int h, Component text,
                         ItemStack item) {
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

    /**
     * Container-style tab: the current tab
     * shares the panel face and covers its
     * top edge,
     * other tabs are darker and sit behind
     * it. Still a focusable, narrated button.
     */
    private static final class TabButton
            extends AbstractButton {
        private final Font font;
        private final Runnable action;
        private boolean current;

        private TabButton(Font font, int x,
                          int y, int w, int h,
                          Component label,
                          Runnable action) {
            super(x, y, w, h, label);
            this.font = font;
            this.action = action;
        }

        @Override
        public void onPress() {
            action.run();
        }

        @Override
        protected void updateWidgetNarration(
                @NotNull NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }

        @Override
        protected void renderWidget(
                @NotNull GuiGraphics g,
                int mouseX, int mouseY,
                float partialTick) {
            int x = getX(), y = getY(), w =
                    getWidth(), h = getHeight();
            int r = x + w;
            if (current) {
                // Extends 3px down over the
                // panel border and highlight
                // so both merge.
                int b = y + h + 3;
                g.fill(x + 1, y, r - 1, y + 1,
                        CharacterTheme.BORDER);
                g.fill(x, y + 1, x + 1, b - 3,
                        CharacterTheme.BORDER);
                g.fill(r - 1, y + 1, r, b - 3,
                        CharacterTheme.BORDER);
                g.fill(x + 1, y + 1, r - 1, b,
                        CharacterTheme.PANEL);
                g.fill(x + 1, y + 1, r - 2,
                        y + 2,
                        CharacterTheme.HIGHLIGHT);
                g.fill(x + 1, y + 1, x + 2, b,
                        CharacterTheme.HIGHLIGHT);
                g.fill(r - 2, y + 2, r - 1,
                        b - 1,
                        CharacterTheme.SHADOW);
            } else {
                int b = y + h;
                g.fill(x + 1, y + 2, r - 1,
                        y + 3,
                        CharacterTheme.BORDER);
                g.fill(x, y + 3, x + 1, b,
                        CharacterTheme.BORDER);
                g.fill(r - 1, y + 3, r, b,
                        CharacterTheme.BORDER);
                int face =
                        isHoveredOrFocused() ?
                                0xFFB4B4B4 :
                                CharacterTheme.TAB_INACTIVE;
                g.fill(x + 1, y + 3, r - 1, b,
                        face);
                g.fill(x + 1, y + 3, r - 2,
                        y + 4, 0xFFD8D8D8);
                g.fill(x + 1, y + 3, x + 2, b,
                        0xFFD8D8D8);
                g.fill(r - 2, y + 4, r - 1, b,
                        CharacterTheme.SHADOW);
            }
            String text =
                    getMessage().getString();
            if (font.width(text) > w - 4)
                text = font.plainSubstrByWidth(
                        text,
                        Math.max(0, w - 4));
            int ty = y + (current ? 6 : 7);
            g.drawString(font, text, x +
                            (w - font.width(text)) / 2,
                    ty,
                    current ?
                            CharacterTheme.TEXT :
                            CharacterTheme.TEXT_MUTED,
                    false);
            if (isFocused())
                CharacterTheme.outline(g, x - 1,
                        y - 1, w + 2, h + 2,
                        CharacterTheme.HIGHLIGHT);
        }
    }


    @Override
    public void onClose() {
        ScreenUtil.open(parent);
    }
}
