package net.susu609.the8dungeon.client.gui.widget.inventory;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.client.gui.widget.GlowInk;
import net.susu609.the8dungeon.init.ModAttributesRegistry;
import net.susu609.the8dungeon.keyword.Keyword;
import net.susu609.the8dungeon.network.ClientboundResourcesPacket;
import net.susu609.the8dungeon.world.combat.CombatDamage;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;

/**
 * The stats page: the seven main stats on
 * top, then
 * one row for each other stat, which scroll.
 * Each is
 * an icon and a number; names and rules are
 * in the
 * tooltip.
 */
public final class StatGrid {
    /**
     * Top of the scrolling rows; the main
     * stats above it stay in place.
     */
    public static final int ROWS_Y = 38;
    public static final int VISIBLE_ROWS = 6;
    private static final ResourceLocation
            ICONS =
            ResourceLocation.fromNamespaceAndPath(
                    Susu609Mod.MODID,
                    "textures/gui/stat_icons" +
                            ".png");
    private static final int ICON = 16;
    private static final int SHEET_WIDTH = 128;
    private static final int SHEET_HEIGHT = 64;
    private static final int SHEET_COLUMNS =
            SHEET_WIDTH / ICON;
    private static final int SLOT =
            InventoryTheme.SLOT;
    private static final int PADDING = 3;
    private static final int MAIN_HEIGHT = 31;
    /**
     * Height of renderAll.
     */
    public static final int ALL_HEIGHT = 111;
    /**
     * Widest main number, so that 100 beside
     * 100 stays readable.
     */
    private static final int MAIN_TEXT =
            SLOT - 4;
    private static final int TEXT_X = 19;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int LINE = 0x40000000;
    private static final double
            BASE_MOVE_SPEED = 0.1;
    private static final String[] UNITS =
            {"", "k", "M", "B"};
    private static final List<Stat> MAIN =
            List.of(
                    main("str", 0,
                            ModAttributesRegistry.STR),
                    main("dex", 1,
                            ModAttributesRegistry.DEX),
                    main("con", 2,
                            ModAttributesRegistry.CON),
                    main("int", 3,
                            ModAttributesRegistry.INT),
                    main("spd", 4,
                            ModAttributesRegistry.SPD),
                    main("cha", 5,
                            ModAttributesRegistry.CHA),
                    main("lck", 6,
                            ModAttributesRegistry.LCK));
    private static final List<Stat> ROWS =
            List.of(
                    pool("health", 8,
                            p -> Math.ceil(
                                    p.getHealth()),
                            Player::getMaxHealth),
                    pool("mana", 10,
                            p -> resources().mana(),
                            p -> resources().maxMana()),
                    pool("stamina", 12,
                            p -> resources().stamina(),
                            p -> resources().maxStamina()),
                    result("armor", 23,
                            Unit.PLAIN,
                            Player::getArmorValue),
                    result("damage", 16,
                            Unit.PLAIN,
                            StatGrid::meleeDamage),
                    result("attack_speed", 17,
                            Unit.PLAIN,
                            p -> p.getAttributeValue(
                                    Attributes.ATTACK_SPEED)),
                    result("move_speed", 15,
                            Unit.PERCENT,
                            p -> Math.rint(
                                    p.getAttributeValue(
                                            Attributes.MOVEMENT_SPEED) /
                                            BASE_MOVE_SPEED *
                                            100)),
                    result("mana_regen", 11,
                            Unit.PER_SECOND,
                            p -> p.getAttributeValue(
                                    ModAttributesRegistry.MANA_REGEN.get())),
                    result("stamina_regen", 13,
                            Unit.PER_SECOND,
                            p -> p.getAttributeValue(
                                    ModAttributesRegistry.STAMINA_REGEN.get())));

    private StatGrid() {
    }

    private static Stat main(String id,
                             int icon,
                             Supplier<Attribute> attribute) {
        return new Stat(id, icon, Unit.PLAIN,
                p -> p.getAttributeValue(
                        attribute.get()), null);
    }

    private static Stat pool(String id,
                             int icon,
                             ToDoubleFunction<Player> value,
                             ToDoubleFunction<Player> maximum) {
        return new Stat(id, icon, Unit.PLAIN,
                p -> Math.rint(
                        value.applyAsDouble(p)),
                p -> Math.rint(
                        maximum.applyAsDouble(
                                p)));
    }

    private static Stat result(String id,
                               int icon,
                               Unit unit,
                               ToDoubleFunction<Player> value) {
        return new Stat(id, icon, unit, value,
                null);
    }

    public static int rows() {
        return ROWS.size();
    }

    /**
     * Draws the main stats and the rows from
     * firstRow on. Returns the
     * tooltip of the stat under the mouse,
     * empty if there is none.
     */
    public static List<Component> render(
            GuiGraphics g, Player player,
            int x, int y, int w,
            int firstRow, int mouseX,
            int mouseY) {
        Stat hovered = null;
        int left = x + PADDING;
        for (int i = 0; i < MAIN.size(); i++) {
            int cellX = left + i * SLOT;
            renderMain(g, player, MAIN.get(i),
                    cellX, y + PADDING);
            if (hover(g, cellX, y + PADDING,
                    SLOT, MAIN_HEIGHT, mouseX,
                    mouseY))
                hovered = MAIN.get(i);
        }
        g.fill(x + 1, y + ROWS_Y - 2, x + w - 1,
                y + ROWS_Y - 1, LINE);
        int rowWidth = w - PADDING -
                InventoryTheme.SCROLL_WIDTH - 1;
        for (int i = 0; i <
                Math.min(VISIBLE_ROWS,
                        ROWS.size() - firstRow);
             i++) {
            Stat stat = ROWS.get(firstRow + i);
            int top = y + ROWS_Y + i * SLOT;
            renderRow(g, stat,
                    rowText(player, stat,
                            rowWidth - TEXT_X),
                    left, top, rowWidth);
            if (hover(g, left, top, rowWidth,
                    SLOT, mouseX, mouseY))
                hovered = stat;
        }
        return hovered == null ? List.of() :
                tooltip(hovered, player);
    }

    /**
     * Every stat at once, without
     * scrolling: the other stats in two
     * columns. Returns the tooltip like
     * render.
     */
    public static List<Component> renderAll(
            GuiGraphics g, Player player,
            int x, int y, int w, int mouseX,
            int mouseY) {
        Stat hovered = null;
        int cell = w / MAIN.size();
        for (int i = 0; i < MAIN.size(); i++) {
            int cellX = x + i * cell;
            renderMain(g, player, MAIN.get(i),
                    cellX, y);
            if (hover(g, cellX, y, SLOT,
                    MAIN_HEIGHT, mouseX,
                    mouseY))
                hovered = MAIN.get(i);
        }
        int column = w / 2;
        for (int i = 0; i < ROWS.size(); i++) {
            Stat stat = ROWS.get(i);
            int left = x + i % 2 * column;
            int top = y + MAIN_HEIGHT +
                    i / 2 * ICON;
            renderRow(g, stat,
                    rowText(player, stat,
                            column - TEXT_X),
                    left, top, column);
            if (hover(g, left, top, column,
                    ICON, mouseX, mouseY))
                hovered = stat;
        }
        return hovered == null ? List.of() :
                tooltip(hovered, player);
    }

    // ---------------- drawing ----------------

    private static boolean hover(GuiGraphics g,
                                 int x, int y,
                                 int w, int h,
                                 int mouseX,
                                 int mouseY) {
        if (mouseX < x || mouseX >= x + w ||
                mouseY < y || mouseY >= y + h)
            return false;
        InventoryTheme.highlight(g, x, y, w, h);
        return true;
    }

    /**
     * The number is centered below the icon.
     */
    private static void renderMain(
            GuiGraphics g, Player player,
            Stat stat, int x, int y) {
        String text = compact(stat.value()
                .applyAsDouble(player));
        icon(g, stat, x + 1, y + 1);
        int width = Math.min(MAIN_TEXT,
                textWidth(text));
        fitted(g, text, x + (SLOT - width) / 2,
                y + 20, MAIN_TEXT);
    }

    private static void renderRow(GuiGraphics g,
                                  Stat stat,
                                  String text,
                                  int x, int y,
                                  int w) {
        icon(g, stat, x + 1, y + 1);
        fitted(g, text, x + TEXT_X, y + 5,
                w - TEXT_X - 1);
    }

    /**
     * Draws the text smaller when it is
     * wider than w.
     */
    private static void fitted(GuiGraphics g,
                               String text,
                               int x, int y,
                               int w) {
        Font font =
                Minecraft.getInstance().font;
        float scale = Math.min(1,
                w / (float) textWidth(text));
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y +
                font.lineHeight * (1 - scale) /
                        2, 0);
        pose.scale(scale, scale, 1);
        g.drawString(font, text, 0, 0, WHITE);
        pose.popPose();
    }

    /**
     * Width of the visible glyphs, without
     * the gap that ends every character.
     */
    private static int textWidth(String text) {
        return Math.max(1,
                Minecraft.getInstance().font.width(
                        text) - 1);
    }

    private static void icon(GuiGraphics g,
                             Stat stat, int x,
                             int y) {
        GlowInk.icon(g, ICONS, x, y,
                stat.icon() % SHEET_COLUMNS *
                        ICON,
                stat.icon() / SHEET_COLUMNS *
                        ICON,
                ICON, ICON, SHEET_WIDTH,
                SHEET_HEIGHT);
    }

    private static List<Component> tooltip(
            Stat stat, Player player) {
        String key =
                "stat." + Susu609Mod.MODID +
                        ".";
        double value = stat.value()
                .applyAsDouble(player);
        List<Component> lines =
                new ArrayList<>();
        lines.add(Component.translatable(
                key + stat.id()));
        if (stat.maximum() != null)
            lines.add(Component.translatable(
                    key + "current",
                    exact(value),
                    exact(stat.maximum()
                            .applyAsDouble(
                                    player))));
        else if (!compact(value).equals(
                exact(value)))
            lines.add(Component.literal(
                    unit(stat, exact(value))));
        Keyword keyword =
                Keyword.byId(stat.id());
        lines.add(keyword != null ?
                keyword.description()
                : Component.translatable(
                        key + stat.id() +
                                ".desc")
                .withStyle(
                        ChatFormatting.GRAY));
        return lines;
    }

    /**
     * Every digit while there is room, 1
     * .23M/2M when there is not.
     */
    private static String rowText(
            Player player, Stat stat,
            int w) {
        double value = stat.value()
                .applyAsDouble(player);
        if (stat.maximum() == null)
            return unit(stat, compact(value));
        double maximum = stat.maximum()
                .applyAsDouble(player);
        String full = exact(value) + "/" +
                exact(maximum);
        return textWidth(full) < w ? full :
                compact(value) + "/" +
                        compact(maximum);
    }

    private static String unit(Stat stat,
                               String number) {
        return switch (stat.unit()) {
            case PLAIN -> number;
            case PER_SECOND ->
                    Component.translatable(
                            "stat." +
                                    Susu609Mod.MODID +
                                    ".per_second",
                            number).getString();
            case PERCENT -> number + "%";
        };
    }

    // ---------------- numbers ----------------

    /**
     * All digits in groups of three, and one
     * decimal unless it is zero.
     */
    private static String exact(double value) {
        double rounded =
                Math.round(value * 10) / 10.0;
        return String.format(Locale.ROOT,
                rounded == Math.rint(rounded) ?
                        "%,.0f" : "%,.1f",
                rounded);
    }

    /**
     * Three digits and a unit from 1000 on:
     * 12.5k, 3.45M. Digits are cut,
     * not rounded, so it never shows more
     * than the player has.
     */
    static String compact(double value) {
        if (value < 1000) return exact(value);
        int unit = 0;
        while (value >= 1000 &&
                unit < UNITS.length - 1) {
            value /= 1000;
            unit++;
        }
        int decimals = value < 10 ? 2 :
                value < 100 ? 1 : 0;
        double step = Math.pow(10, decimals);
        String text = String.format(Locale.ROOT,
                "%." + decimals + "f",
                Math.floor(
                        value * step + 1e-6) /
                        step);
        return (decimals == 0 ? text :
                text.replaceAll("\\.?0+$",
                        "")) + UNITS[unit];
    }

    /**
     * Attack damage is not sent to the
     * client, so it is added up here
     * from the held item and the effects,
     * then scaled by STR.
     */
    private static double meleeDamage(
            Player player) {
        AttributeInstance damage =
                new AttributeInstance(
                        Attributes.ATTACK_DAMAGE,
                        changed -> {
                        });
        damage.setBaseValue(
                player.getAttributeBaseValue(
                        Attributes.ATTACK_DAMAGE));
        player.getMainHandItem()
                .getAttributeModifiers(
                        EquipmentSlot.MAINHAND)
                .get(Attributes.ATTACK_DAMAGE)
                .forEach(
                        damage::addTransientModifier);
        for (MobEffectInstance active :
                player.getActiveEffects()) {
            AttributeModifier modifier =
                    active.getEffect()
                            .getAttributeModifiers()
                            .get(Attributes.ATTACK_DAMAGE);
            if (modifier != null)
                damage.addTransientModifier(
                        new AttributeModifier(
                                modifier.getId(),
                                modifier.getName(),
                                active.getEffect()
                                        .getAttributeModifierValue(
                                                active.getAmplifier(),
                                                modifier),
                                modifier.getOperation()));
        }
        return CombatDamage.calculateMelee(
                player, damage.getValue());
    }

    private static ClientboundResourcesPacket resources() {
        return ClientboundResourcesPacket.snapshot();
    }

    /**
     * How a number is written: 7, 1.7/s or
     * 120%.
     */
    private enum Unit {
        PLAIN, PER_SECOND, PERCENT
    }

    /**
     * A stat whose maximum is not null is
     * shown as current/maximum.
     */
    private record Stat(String id, int icon,
                        Unit unit,
                        ToDoubleFunction<Player> value,
                        @Nullable ToDoubleFunction<Player> maximum) {
    }
}
