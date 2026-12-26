package net.susu609.the8dungeon.client.gui.screens;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.character.CharacterClass;
import net.susu609.the8dungeon.character.CharacterCreation;
import net.susu609.the8dungeon.character.CharacterCreation.SelectionBlock;
import net.susu609.the8dungeon.character.CharacterTrait;
import net.susu609.the8dungeon.character.StarterItem;
import net.susu609.the8dungeon.client.gui.ScreenUtil;
import net.susu609.the8dungeon.client.gui.widget.character.*;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Character creation: tabs of choices on the
 * right, {@link CharacterSummary} on the left.
 */
public class CharacterScreen extends Screen {
    private static final String KEY =
            "screen.susu609.character.";
    /**
     * Inner padding of a container panel
     * (2px bevel + spacing, as in vanilla).
     */
    private static final int PAD = 6;
    private static final int SLOT_SIZE =
            ItemSlotWidget.SIZE;    /**
     * Top of the tab row; both panels start
     * one tab height below.
     */
    private static final int TOP = 32,
            TAB_HEIGHT = 20, PANEL_TOP =
            TOP + TAB_HEIGHT - 1;
    private static final int GROUP_GAP = 12;
    private final Screen parent;
    private final Consumer<CharacterCreation>
            onStart;
    private final CharacterCreation creation =
            new CharacterCreation();
    private final List<TabButton> tabs =
            new ArrayList<>();
    private final List<Choice> choices =
            new ArrayList<>();
    private final List<Slot> slots =
            new ArrayList<>();
    private CharacterSummary summary;
    private Button up, down, start, reset;
    private boolean resetArmed;
    private Tab tab = Tab.CLASS;
    private int panelX, panelWidth, choicesX,
            choicesWidth, bottom, innerBottom;
    private int columns, rowsTop, visibleRows,
            firstRow, maxScroll, positiveRows;
    private int previousPoints =
            Integer.MIN_VALUE;
    private long pointsChanged;
    public CharacterScreen(
            Screen parent,
            Consumer<CharacterCreation> onStart) {
        super(Component.translatable(
                "screen.susu609.character"));
        this.parent = parent;
        this.onStart = onStart;
    }

    private static Component tr(String key,
                                Object... args) {
        return Component.translatable(KEY + key,
                args);
    }

    /**
     * Also true for inactive widgets, unlike
     * isMouseOver().
     */
    private static boolean over(
            AbstractWidget w,
            int mx, int my) {
        return mx >= w.getX() &&
                my >= w.getY() &&
                mx < w.getX() + w.getWidth() &&
                my < w.getY() + w.getHeight();
    }

    // ---- layout ---------------------------

    @Override
    protected void init() {
        clearWidgets();
        setFocused(null);
        tabs.clear();
        slots.clear();
        up = down = null;
        int summaryX = 6;
        int summaryWidth = Math.max(112,
                Math.min(172, width / 3));
        panelX = summaryX + summaryWidth + 4;
        panelWidth = Math.max(16,
                width - panelX - 6);
        choicesX = panelX + PAD + 1;
        choicesWidth = Math.max(1,
                panelWidth - 2 * PAD - 2);
        bottom = height - 32;
        innerBottom = bottom - PAD;
        assert minecraft != null;
        if (summary == null)
            summary = new CharacterSummary(font,
                    creation);
        summary.layout(minecraft, summaryX,
                PANEL_TOP, summaryWidth,
                bottom);
        addTabs();
        addFooter();
        rebuildChoices();
    }

    /**
     * Tabs sit on the panel's top edge; the
     * active one merges into the panel.
     */
    private void addTabs() {
        int w = Math.max(1, (panelWidth - 4) /
                Tab.values().length);
        for (Tab value : Tab.values())
            tabs.add(addRenderableWidget(
                    new TabButton(font,
                            panelX + 2 +
                                    value.ordinal() *
                                            w,
                            TOP, w - 1,
                            TAB_HEIGHT,
                            tr("tab." +
                                    value.name()
                                            .toLowerCase(
                                                    Locale.ROOT)),
                            () -> openTab(
                                    value))));
    }

    private void addFooter() {
        int w = Math.max(1, (width - 20) / 3);
        int y = height - 26;
        addRenderableWidget(Button.builder(
                        CommonComponents.GUI_BACK,
                        b -> onClose())
                .bounds(6, y, w, 20).build());
        reset = addRenderableWidget(
                Button.builder(
                                tr("reset"),
                                b -> pressReset())
                        .bounds(10 + w, y, w,
                                20).build());
        start = addRenderableWidget(
                Button.builder(
                                Component.translatable(
                                        "screen.susu609.start"),
                                b -> {
                                    if (creation.isValid())
                                        onStart.accept(
                                                creation);
                                })
                        .bounds(14 + 2 * w, y,
                                w, 20)
                        .build());
    }

    /**
     * Only tab changes and resizing replace the
     * choice widgets, never selection changes.
     */
    private void rebuildChoices() {
        for (Slot slot : slots)
            removeChoiceWidget(slot.button());
        slots.clear();
        removeChoiceWidget(up);
        removeChoiceWidget(down);
        up = down = null;
        columns = Math.max(1, Math.min(9,
                choicesWidth / SLOT_SIZE));
        fillChoices();
        layoutRows();
        for (int i = 0;
             i < visibleRows * columns;
             i++)
            slots.add(new Slot(addSlotWidget(i),
                    i));
        if (maxScroll > 0) {
            up = addScrollButton("^", -1,
                    choicesX);
            down = addScrollButton("v", 1,
                    choicesX + choicesWidth -
                            20);
        }
        updateButtons();
    }

    private void removeChoiceWidget(
            @Nullable AbstractWidget widget) {
        if (widget == null) return;
        if (getFocused() == widget)
            setFocused(null);
        removeWidget(widget);
    }

    private void fillChoices() {
        choices.clear();
        positiveRows = 0;
        switch (tab) {
            case CLASS -> {
                for (CharacterClass cls :
                        CharacterClass.values())
                    choices.add(new Choice(cls,
                            null, null));
            }
            case EQUIPMENT -> {
                for (StarterItem item :
                        StarterItem.values())
                    choices.add(new Choice(null,
                            item, null));
            }
            case TRAITS -> fillTraits();
        }
    }

    /**
     * Positive traits first, then each opposite
     * in the same column even if the enum order
     * changes. null = empty cell.
     */
    private void fillTraits() {
        List<CharacterTrait> positives =
                new ArrayList<>();
        List<CharacterTrait> negatives =
                new ArrayList<>();
        for (CharacterTrait trait :
                CharacterTrait.values())
            (trait.isPositive() ? positives :
                    negatives).add(trait);
        for (CharacterTrait trait : positives)
            choices.add(new Choice(null, null,
                    trait));
        positiveRows =
                (positives.size() + columns -
                        1) / columns;
        while (choices.size() <
                positiveRows * columns)
            choices.add(null);
        for (CharacterTrait positive :
                positives) {
            CharacterTrait opposite =
                    negatives.stream()
                            .filter(positive::conflictsWith)
                            .findFirst()
                            .orElse(null);
            choices.add(
                    opposite == null ? null :
                            new Choice(null,
                                    null,
                                    opposite));
            negatives.remove(opposite);
        }
        for (CharacterTrait trait : negatives)
            choices.add(new Choice(null, null,
                    trait));
    }

    private void layoutRows() {
        int gap = tab == Tab.TRAITS ? GROUP_GAP : 0;
        rowsTop = PANEL_TOP + PAD + 2 + gap;
        int rows = totalRows();
        int space = innerBottom - rowsTop - gap;
        visibleRows = Math.max(1,
                space / SLOT_SIZE);
        // Scroll buttons take 18px.
        if (rows > visibleRows)
            visibleRows = Math.max(1,
                    (space - 18) / SLOT_SIZE);
        visibleRows = Math.min(visibleRows,
                Math.max(1, rows));
        maxScroll = Math.max(0, rows - visibleRows);
        firstRow = Math.max(0,
                Math.min(firstRow, maxScroll));
    }

    private int totalRows() {
        return (choices.size() + columns - 1) /
                columns;
    }

    private int slotY(int row) {
        int gap = tab == Tab.TRAITS &&
                firstRow + row >= positiveRows ?
                GROUP_GAP : 0;
        return rowsTop + row * SLOT_SIZE + gap;
    }

    private AbstractWidget addSlotWidget(
            int index) {
        int x = choicesX +
                (index % columns) * SLOT_SIZE;
        int y = slotY(index / columns);
        return addRenderableWidget(
                tab == Tab.EQUIPMENT
                        ?
                        new ItemSlotWidget(font,
                                x, y,
                                () -> choose(
                                        index))
                        :
                        new IconSlotWidget(x, y,
                                () -> choose(
                                        index)));
    }

    private Button addScrollButton(String label,
                                   int delta,
                                   int x) {
        return addRenderableWidget(
                Button.builder(
                                Component.literal(
                                        label),
                                b -> scroll(delta))
                        .bounds(x, innerBottom -
                                16, 20, 16)
                        .build());
    }

    // ---- choices --------------------------

    private @Nullable Choice choiceAt(int index) {
        int actual = firstRow * columns + index;
        if (actual >= choices.size()) return null;
        Choice choice = choices.get(actual);
        if (choice == null) return null;
        if (choice.trait() != null &&
                creation.findConflictingTrait(
                        choice.trait()) != null)
            return null;
        return choice;
    }

    private boolean selected(Choice c) {
        if (c.cls() != null)
            return creation.getSelectedClass() ==
                    c.cls();
        if (c.item() != null)
            return creation.hasItem(c.item());
        return creation.hasTrait(c.trait());
    }

    private SelectionBlock block(Choice c) {
        if (c.cls() != null)
            return selected(c) ?
                    SelectionBlock.ALREADY_SELECTED :
                    SelectionBlock.NONE;
        if (c.item() != null)
            return creation.getItemSelectionBlock(
                    c.item());
        return creation.getTraitSelectionBlock(
                c.trait());
    }

    private Component reason(Choice c) {
        if (selected(c))
            return tr(c.cls() != null ?
                    "selected" :
                    "remove_hint");
        return switch (block(c)) {
            case NONE -> tr("select_hint");
            case NOT_ENOUGH_POINTS ->
                    tr("blocked.points",
                            Math.max(0,
                                    -c.points() -
                                            creation.getRemainingPoints()));
            case CONFLICT, INVALID ->
                    tr("blocked.invalid");
            case ALREADY_SELECTED ->
                    tr("selected");
        };
    }

    // ---- actions --------------------------

    private void openTab(Tab value) {
        if (tab == value) return;
        tab = value;
        firstRow = 0;
        resetArmed = false;
        rebuildChoices();
    }

    /**
     * First press asks, second press resets.
     */
    private void pressReset() {
        if (resetArmed) creation.reset();
        resetArmed = !resetArmed;
        updateButtons();
    }

    private void choose(int index) {
        Choice c = choiceAt(index);
        if (c == null) return;
        if (!selected(c) &&
                block(c) != SelectionBlock.NONE)
            return;
        resetArmed = false;
        if (c.cls() != null)
            creation.setSelectedClass(c.cls());
        else if (c.item() != null)
            creation.toggleItem(c.item());
        else creation.toggleTrait(c.trait());
        updateButtons();
    }

    private void scroll(int delta) {
        int nextRow =
                Math.max(0, Math.min(maxScroll,
                        firstRow + delta));
        if (nextRow != firstRow)
            for (Slot slot : slots)
                if (getFocused() ==
                        slot.button())
                    setFocused(null);
        firstRow = nextRow;
        resetArmed = false;
        updateButtons();
    }

    @Override
    public boolean mouseScrolled(double mouseX,
                                 double mouseY,
                                 double delta) {
        if (summary.mouseScrolled(mouseX,
                mouseY,
                delta)) return true;
        if (maxScroll > 0 && delta != 0 &&
                mouseX >= panelX &&
                mouseX < panelX + panelWidth &&
                mouseY >= rowsTop &&
                mouseY < innerBottom) {
            scroll(delta > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX,
                mouseY,
                delta);
    }

    @Override
    public void onClose() {
        ScreenUtil.open(parent);
    }

    // ---- widget state ---------------------

    private void updateButtons() {
        for (int i = 0; i < tabs.size(); i++)
            tabs.get(i).setCurrent(
                    i == tab.ordinal());
        for (Slot slot : slots)
            updateSlot(slot);
        if (up != null)
            up.active = firstRow > 0;
        if (down != null)
            down.active = firstRow < maxScroll;
        start.active = creation.isValid();
        reset.setMessage(tr(resetArmed ?
                "reset_confirm" : "reset"));
    }

    private void updateSlot(Slot slot) {
        AbstractWidget button = slot.button();
        Choice c = choiceAt(slot.index());
        button.setY(
                slotY(slot.index() / columns));
        button.visible = c != null;
        if (c == null) {
            button.active = false;
            if (getFocused() == button)
                setFocused(null);
            return;
        }
        boolean selected = selected(c);
        // A class is switched, never removed.
        button.active =
                selected ? c.cls() == null :
                        block(c) ==
                                SelectionBlock.NONE;
        if (button instanceof ItemSlotWidget item) {
            ItemStack stack =
                    c.item().createStack();
            item.setStack(stack);
            item.setChoice(stack.getHoverName(),
                    c.pointsText(), selected,
                    button.active, reason(c));
        } else if (button instanceof
                IconSlotWidget icon) {
            icon.setChoice(c.name(),
                    c.texture(),
                    selected);
        }
    }

    // ---- drawing --------------------------

    @Override
    public void render(@NotNull GuiGraphics g,
                       int mouseX, int mouseY,
                       float partialTick) {
        renderBackground(g);
        g.drawCenteredString(font, title,
                width / 2,
                5, CharacterTheme.TEXT_LIGHT);
        renderPoints(g);
        CharacterTheme.panel(g, panelX,
                PANEL_TOP,
                panelWidth, bottom - PANEL_TOP);
        summary.render(g, mouseX, mouseY);
        if (tab == Tab.TRAITS)
            renderTraitCounts(g);
        if (maxScroll > 0) renderRowRange(g);
        super.render(g, mouseX, mouseY,
                partialTick);
        renderHover(g, mouseX, mouseY);
    }

    /**
     * Brightens shortly on change; red only
     * while the budget is overspent.
     */
    private void renderPoints(GuiGraphics g) {
        int cp = creation.getRemainingPoints();
        long now = System.nanoTime();
        if (previousPoints != cp) {
            if (previousPoints !=
                    Integer.MIN_VALUE)
                pointsChanged = now;
            previousPoints = cp;
        }
        float pulse = pointsChanged == 0 ? 0 :
                Math.max(0f, 1f -
                        (now - pointsChanged) /
                                320_000_000f);
        g.drawCenteredString(font,
                tr("points", cp,
                        creation.getTotalPoints()),
                width / 2, 18,
                CharacterTheme.mix(cp < 0 ?
                                CharacterTheme.RED :
                                CharacterTheme.GOLD,
                        CharacterTheme.HOVER,
                        pulse * 0.6f));
    }

    private void renderTraitCounts(
            GuiGraphics g) {
        if (firstRow < positiveRows)
            renderCount(g, tr("positive_count",
                            creation.getPositiveTraitCount()),
                    rowsTop,
                    CharacterTheme.GREEN_DARK);
        int negativeRow = Math.max(0,
                positiveRows - firstRow);
        if (negativeRow < visibleRows)
            renderCount(g, tr("negative_count",
                            creation.getNegativeTraitCount()),
                    slotY(negativeRow),
                    CharacterTheme.RED_DARK);
    }

    private void renderCount(GuiGraphics g,
                             Component text,
                             int rowY,
                             int color) {
        g.drawString(font,
                CharacterTheme.fit(font,
                        text.getString(),
                        choicesWidth),
                choicesX, rowY - GROUP_GAP,
                color,
                false);
    }

    private void renderRowRange(GuiGraphics g) {
        String range = (firstRow + 1) + "-" +
                (firstRow + visibleRows) +
                " / " +
                totalRows();
        g.drawString(font, range, choicesX +
                        (choicesWidth -
                                font.width(range)) / 2,
                innerBottom - 12,
                CharacterTheme.TEXT_MUTED,
                false);
    }

    // ---- tooltips -------------------------

    private void renderHover(GuiGraphics g,
                             int mx,
                             int my) {
        for (Slot slot : slots) {
            Choice c = choiceAt(slot.index());
            if (c == null ||
                    !over(slot.button(), mx,
                            my))
                continue;
            tooltip(g, describe(c), mx, my);
            return;
        }
        if (summary.renderHover(g, mx, my))
            return;
        if (resetArmed && over(reset, mx, my))
            tooltip(g, List.of(tr(
                            "reset_warning")),
                    mx, my);
        else if (!start.active &&
                over(start, mx, my))
            tooltip(g,
                    List.of(validationMessage()),
                    mx, my);
    }

    private List<Component> describe(Choice c) {
        List<Component> lines =
                new ArrayList<>();
        if (c.item() != null) {
            assert minecraft != null;
            lines.addAll(getTooltipFromItem(
                    minecraft,
                    c.item().createStack()));
            lines.add(Component.literal(
                    c.pointsText()));
        } else {
            lines.add(Component.literal(
                    c.name().getString() +
                            " (" +
                            c.pointsText() +
                            ")"));
            lines.add(c.cls() != null ?
                    c.cls().description() :
                    c.trait().description());
        }
        lines.add(reason(c));
        return lines;
    }

    private Component validationMessage() {
        int cp = creation.getRemainingPoints();
        return cp < 0 ?
                tr("blocked.points", -cp) :
                tr("blocked.invalid");
    }

    private void tooltip(GuiGraphics g,
                         List<Component> text,
                         int mx, int my) {
        CharacterTheme.tooltip(g, font, text,
                mx,
                my);
    }

    private enum Tab {CLASS, EQUIPMENT, TRAITS}

    private record Slot(AbstractWidget button,
                        int index) {
    }

    /**
     * One cell: exactly one field is set.
     */
    private record Choice(CharacterClass cls,
                          StarterItem item,
                          CharacterTrait trait) {
        /**
         * Class or trait name; items name
         * themselves through their stack.
         */
        Component name() {
            return cls != null ?
                    cls.displayName() :
                    trait.displayName();
        }

        ResourceLocation texture() {
            return ResourceLocation
                    .fromNamespaceAndPath(
                            Susu609Mod.MODID,
                            "textures/gui" +
                                    "/character/" +
                                    (cls !=
                                            null ?
                                            "class/" +
                                                    cls.id :
                                            "trait/" +
                                                    trait.id) +
                                    ".png");
        }

        /**
         * Points gained (negative = spent).
         */
        int points() {
            return cls != null ?
                    cls.creationBonus :
                    item != null ? -item.cost :
                            -trait.cost;
        }

        String pointsText() {
            return (points() >= 0 ? "+" : "") +
                    points() + " CP";
        }
    }


}
