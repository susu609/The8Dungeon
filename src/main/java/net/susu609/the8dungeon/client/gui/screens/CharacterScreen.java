package net.susu609.the8dungeon.client.gui.screens;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.susu609.the8dungeon.character.CharacterClass;
import net.susu609.the8dungeon.character.CharacterCreation;
import net.susu609.the8dungeon.character.CharacterTrait;
import net.susu609.the8dungeon.character.StarterItem;
import net.susu609.the8dungeon.client.gui.ScreenUtil;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class CharacterScreen extends Screen {
    private enum Tab {
        CLASS("class"), EQUIPMENT("equipment"), TRAITS("traits"), REVIEW("review");

        final String id;

        Tab(String id) {
            this.id = id;
        }
    }

    private record Row(Component label, ItemStack icon, boolean enabled,
                       Runnable action, Component description) {
    }

    private static final int CONTENT_Y = 64;
    private static final int ROW_HEIGHT = 24;
    private static final String KEY = "screen.susu609.character.";

    private final Screen parent;
    private final Consumer<CharacterCreation> onStart;
    private final CharacterCreation creation = new CharacterCreation();
    private final List<Row> visibleRows = new ArrayList<>();

    private Tab currentTab = Tab.CLASS;
    private int page;
    private int pageCount = 1;
    private int contentX;
    private int contentWidth;
    private boolean showStats;
    private boolean needsRefresh;
    private Button startButton;

    public CharacterScreen(Screen parent, Consumer<CharacterCreation> onStart) {
        super(Component.translatable("screen.susu609.character"));
        this.parent = parent;
        this.onStart = onStart;
    }

    @Override
    protected void init() {
        rebuildCharacterWidgets();
    }

    @Override
    public void tick() {
        super.tick();
        if (needsRefresh) rebuildCharacterWidgets();
    }

    private void refresh() {
        needsRefresh = true;
    }

    private void buildClassRows(List<Row> rows) {
        for (CharacterClass cls : CharacterClass.values()) {
            boolean selected = creation.getSelectedClass() == cls;
            Component label = Component.literal(selected ? "[+] " : "")
                    .append(Component.translatable("class.susu609." + cls.id))
                    .append(" (+" + cls.creationBonus + " CP)");
            rows.add(new Row(label, ItemStack.EMPTY, !selected,
                    () -> creation.setSelectedClass(cls),
                    Component.translatable("class.susu609." + cls.id + ".desc")));
        }
    }

    private void buildEquipmentRows(List<Row> rows) {
        for (StarterItem item : StarterItem.values()) {
            boolean selected = creation.hasItem(item);
            ItemStack stack = item.createStack();
            Component label = Component.literal(selected ? "[+] " : "")
                    .append(stack.getHoverName())
                    .append(" x" + item.count + " (-" + item.cost + " CP)");
            rows.add(new Row(label, stack, selected || creation.canSelectItem(item),
                    () -> creation.toggleItem(item), label));
        }
    }

    private void buildTraitRows(List<Row> rows) {
        for (CharacterTrait trait : CharacterTrait.values()) {
            boolean selected = creation.hasTrait(trait);
            String cost = trait.isPositive() ? "-" + trait.cost : "+" + Math.abs(trait.cost);
            Component label = Component.literal(selected ? "[+] " : "")
                    .append(Component.translatable("trait.susu609." + trait.id))
                    .append(" (" + cost + " CP)");
            rows.add(new Row(label, ItemStack.EMPTY,
                    selected || creation.canSelectTrait(trait),
                    () -> creation.toggleTrait(trait),
                    Component.translatable("trait.susu609." + trait.id + ".desc")));
        }
    }

    private int previewStat(CharacterTrait positive, CharacterTrait negative) {
        return 5 + (creation.hasTrait(positive) ? 1 : 0)
                - (creation.hasTrait(negative) ? 1 : 0);
    }

    private List<String> getStatPreview() {
        int str = previewStat(CharacterTrait.STRONG, CharacterTrait.WEAK);
        int con = previewStat(CharacterTrait.HEALTHY, CharacterTrait.FRAIL);
        int spd = previewStat(CharacterTrait.QUICK, CharacterTrait.SLOW);
        int lck = previewStat(CharacterTrait.LUCKY, CharacterTrait.UNLUCKY);
        return List.of("STR: " + str, "DEX: 5", "CON: " + con, "INT: 5",
                "SPD: " + spd, "CHA: 5", "LCK: " + lck, "HP: " + con * 4);
    }

    private void addInfo(List<Row> rows, Component text) {
        rows.add(new Row(text, ItemStack.EMPTY, false, null, text));
    }

    private void buildReviewRows(List<Row> rows) {
        addInfo(rows, Component.translatable("class.susu609." + creation.getSelectedClass().id));
        addInfo(rows, Component.translatable(KEY + "equipment_cost", creation.getEquipmentCost()));
        addInfo(rows, Component.translatable(KEY + "trait_cost", creation.getPositiveTraitCost()));
        addInfo(rows, Component.translatable(KEY + "trait_refund", creation.getNegativeTraitRefund()));
        for (StarterItem item : StarterItem.values()) {
            if (!creation.hasItem(item)) continue;
            ItemStack stack = item.createStack();
            Component label = stack.getHoverName().copy().append(" x" + item.count);
            rows.add(new Row(label, stack, false, null, label));
        }
        for (CharacterTrait trait : CharacterTrait.values()) {
            if (!creation.hasTrait(trait)) continue;
            addInfo(rows, Component.translatable("trait.susu609." + trait.id));
        }
        if (!showStats) {
            for (String stat : getStatPreview()) addInfo(rows, Component.literal(stat));
        }
    }

    // Screen already defines rebuildWidgets(); use a distinct name.
    private void rebuildCharacterWidgets() {
        needsRefresh = false;
        clearWidgets();
        setFocused(null);
        visibleRows.clear();

        showStats = width >= 340 && height >= 220;
        contentX = showStats ? 120 : 10;
        contentWidth = width - contentX - 10;
        buildTabs();

        List<Row> rows = new ArrayList<>();
        switch (currentTab) {
            case CLASS -> buildClassRows(rows);
            case EQUIPMENT -> buildEquipmentRows(rows);
            case TRAITS -> buildTraitRows(rows);
            case REVIEW -> buildReviewRows(rows);
        }

        int rowsPerPage = Math.max(1, (height - 54 - CONTENT_Y) / ROW_HEIGHT);
        pageCount = Math.max(1, (rows.size() + rowsPerPage - 1) / rowsPerPage);
        page = Math.max(0, Math.min(page, pageCount - 1));
        int first = page * rowsPerPage;
        int last = Math.min(first + rowsPerPage, rows.size());
        visibleRows.addAll(rows.subList(first, last));
        buildRowButtons();
        buildPagination();
        buildFooter();
    }

    private void buildTabs() {
        Tab[] tabs = Tab.values();
        int tabWidth = (width - 20) / tabs.length;
        for (int i = 0; i < tabs.length; i++) {
            Tab tab = tabs[i];
            Button button = addRenderableWidget(Button.builder(
                    Component.translatable(KEY + "tab." + tab.id), b -> {
                        currentTab = tab;
                        page = 0;
                        refresh();
                    }).bounds(10 + i * tabWidth, 36, tabWidth - 2, 20).build());
            button.active = currentTab != tab;
        }
    }

    private void buildRowButtons() {
        for (int i = 0; i < visibleRows.size(); i++) {
            Row row = visibleRows.get(i);
            if (row.action() == null) continue;
            int y = CONTENT_Y + i * ROW_HEIGHT;
            int iconSpace = row.icon().isEmpty() ? 0 : 22;
            Button button = addRenderableWidget(Button.builder(row.label(), b -> {
                row.action().run();
                refresh();
            }).bounds(contentX + iconSpace, y, contentWidth - iconSpace, 20).build());
            button.active = row.enabled();
        }
    }

    private void buildPagination() {
        Button previous = addRenderableWidget(Button.builder(Component.literal("<"), b -> {
            page--;
            refresh();
        }).bounds(contentX, height - 50, 24, 20).build());
        previous.active = page > 0;
        Button next = addRenderableWidget(Button.builder(Component.literal(">"), b -> {
            page++;
            refresh();
        }).bounds(contentX + contentWidth - 24, height - 50, 24, 20).build());
        next.active = page < pageCount - 1;
    }

    private void buildFooter() {
        int buttonWidth = (width - 28) / 3;
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> onClose())
                .bounds(10, height - 26, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(Component.translatable(KEY + "reset"), b -> {
            creation.reset();
            currentTab = Tab.CLASS;
            page = 0;
            refresh();
        }).bounds(14 + buttonWidth, height - 26, buttonWidth, 20).build());
        startButton = addRenderableWidget(Button.builder(
                Component.translatable("screen.susu609.start"), b -> {
                    if (!needsRefresh && currentTab == Tab.REVIEW && creation.isValid()) {
                        onStart.accept(creation);
                    }
                }).bounds(18 + buttonWidth * 2, height - 26, buttonWidth, 20).build());
        startButton.active = currentTab == Tab.REVIEW && creation.isValid();
    }

    private void renderStats(GuiGraphics g) {
        if (!showStats) return;
        g.fill(10, CONTENT_Y - 4, 112, height - 54, 0xAA000000);
        g.drawString(font, Component.translatable(KEY + "stats"), 16, CONTENT_Y, 0xFFAA00);
        List<String> stats = getStatPreview();
        for (int i = 0; i < stats.size(); i++) {
            g.drawString(font, stats.get(i), 16, CONTENT_Y + 14 + i * 11, 0xFFFFFF);
        }
    }

    private void renderRows(GuiGraphics g) {
        g.enableScissor(contentX, CONTENT_Y, contentX + contentWidth, height - 54);
        try {
            for (int i = 0; i < visibleRows.size(); i++) {
                Row row = visibleRows.get(i);
                int y = CONTENT_Y + i * ROW_HEIGHT;
                if (!row.icon().isEmpty()) {
                    g.renderItem(row.icon(), contentX + 2, y + 2);
                    g.renderItemDecorations(font, row.icon(), contentX + 2, y + 2);
                }
                if (row.action() == null) {
                    int offset = row.icon().isEmpty() ? 0 : 22;
                    g.drawString(font, row.label(), contentX + offset, y + 6, 0xDDDDDD);
                }
            }
        } finally {
            g.disableScissor();
        }
    }

    private void renderRowTooltip(GuiGraphics g, int mouseX, int mouseY) {
        if (mouseX < contentX || mouseX >= contentX + contentWidth || mouseY < CONTENT_Y) return;
        int offset = mouseY - CONTENT_Y;
        int index = offset / ROW_HEIGHT;
        if (index >= visibleRows.size() || offset % ROW_HEIGHT >= 20) return;
        Row row = visibleRows.get(index);
        if (!row.icon().isEmpty() && mouseX < contentX + 22) {
            g.renderTooltip(font, row.icon(), mouseX, mouseY);
        } else {
            g.renderTooltip(font, row.description(), mouseX, mouseY);
        }
    }

    @Override
    public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, 8, 0xFFFFFF);
        int remaining = creation.getRemainingPoints();
        g.drawCenteredString(font, Component.translatable(KEY + "points", remaining, creation.getTotalPoints()),
                width / 2, 22, remaining >= 0 ? 0xFFAA00 : 0xFF5555);
        g.fill(contentX - 4, CONTENT_Y - 4, width - 6, height - 54, 0x88000000);
        renderStats(g);
        renderRows(g);
        g.drawCenteredString(font, (page + 1) + " / " + pageCount,
                contentX + contentWidth / 2, height - 44, 0xFFFFFF);
        super.render(g, mouseX, mouseY, partialTick);
        renderRowTooltip(g, mouseX, mouseY);
    }

    @Override
    public void onClose() {
        ScreenUtil.open(parent);
    }
}
