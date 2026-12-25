package net.susu609.the8dungeon.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.extensions.common.IClientMobEffectExtensions;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.effect.StackingMobEffect;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Active effects of the local player, drawn as a column under the minimap instead of behind it.
 * <p>
 * Highest stack first; equal stacks put the most recently increased one first.
 * Effects that do not fit are summed up as "+N". Opening the chat shows all of them in extra columns to the left.
 * The inventory keeps its own vanilla list.
 */
public final class EffectHudOverlay {

    private static final int ICON = 24;                 // vanilla frame size
    private static final int CELL = ICON + 1;
    private static final int MAX_ROWS = 7;
    private static final int BOTTOM_SPACE = 24;         // room for "+N" and a margin

    /** Last seen amplifier of each active effect and when it last went up. Render thread only. */
    private static final Map<MobEffect, Growth> GROWTH = new HashMap<>();
    private static long growthCounter;

    private record Growth(int amplifier, long order) {
    }

    private EffectHudOverlay() {
    }

    private static void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = gui.getMinecraft();
        if (mc.player == null || mc.options.hideGui) return;
        List<MobEffectInstance> effects = sortedEffects(mc.player.getActiveEffects());
        if (effects.isEmpty()) return;
        // Same rule as vanilla: the inventory already lists every effect.
        if (mc.screen instanceof EffectRenderingInventoryScreen<?> screen && screen.canSeeEffects()) return;

        gui.setupOverlayRenderState(true, false);
        int x = width - MiniMapOverlay.EDGE - ICON;
        int y = MiniMapOverlay.bottom(mc);
        int rows = Mth.clamp((height - y - BOTTOM_SPACE) / CELL, 1, MAX_ROWS);
        int shown = mc.screen instanceof ChatScreen ? effects.size() : Math.min(rows, effects.size());
        for (int i = 0; i < shown; i++) {
            renderIcon(gui, g, effects.get(i), x - i / rows * CELL, y + i % rows * CELL);
        }
        if (effects.size() > shown) {
            g.drawCenteredString(mc.font, "+" + (effects.size() - shown), x + ICON / 2, y + shown * CELL + 2, 0xFFFFFF);
        }
    }

    private static List<MobEffectInstance> sortedEffects(Collection<MobEffectInstance> active) {
        List<MobEffectInstance> result = new ArrayList<>();
        for (MobEffectInstance effect : active) {
            Growth last = GROWTH.get(effect.getEffect());
            int amplifier = effect.getAmplifier();
            if (last == null || amplifier != last.amplifier()) {
                boolean increased = last == null || amplifier > last.amplifier();
                GROWTH.put(effect.getEffect(), new Growth(amplifier, increased ? ++growthCounter : last.order()));
            }
            if (effect.showIcon() && IClientMobEffectExtensions.of(effect).isVisibleInGui(effect)) result.add(effect);
        }
        if (GROWTH.size() > active.size()) {
            GROWTH.keySet().removeIf(effect -> active.stream().noneMatch(e -> e.getEffect() == effect));
        }
        result.sort(Comparator.comparingInt(MobEffectInstance::getAmplifier)
                .thenComparingLong(effect -> GROWTH.get(effect.getEffect()).order())
                .reversed());
        return result;
    }

    // Same look as Gui.renderEffects: frame, blinking in the last 10 seconds, 18 px sprite.
    private static void renderIcon(ForgeGui gui, GuiGraphics g, MobEffectInstance effect, int x, int y) {
        RenderSystem.enableBlend();
        g.blit(AbstractContainerScreen.INVENTORY_LOCATION, x, y, effect.isAmbient() ? 165 : 141, 166, ICON, ICON);
        float alpha = 1F;
        // A stacking effect's duration only times the loss of one stack, so it would blink all the time.
        boolean stacking = effect.getEffect() instanceof StackingMobEffect;
        if (!stacking && !effect.isAmbient() && effect.endsWithin(200)) {
            int left = effect.getDuration();
            int elapsed = 10 - left / 20;
            alpha = Mth.clamp(left / 10F / 5F * 0.5F, 0F, 0.5F)
                    + Mth.cos(left * Mth.PI / 5F) * Mth.clamp(elapsed / 10F * 0.25F, 0F, 0.25F);
        }
        if (IClientMobEffectExtensions.of(effect).renderGuiIcon(effect, gui, g, x, y, 0, alpha)) return;
        g.setColor(1F, 1F, 1F, alpha);
        g.blit(x + 3, y + 3, 0, 18, 18, gui.getMinecraft().getMobEffectTextures().get(effect.getEffect()));
        g.setColor(1F, 1F, 1F, 1F);
    }

    @Mod.EventBusSubscriber(modid = Susu609Mod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModEvents {
        @SubscribeEvent
        public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
            event.registerAbove(VanillaGuiOverlay.POTION_ICONS.id(), "effects", EffectHudOverlay::render);
        }
    }

    @Mod.EventBusSubscriber(modid = Susu609Mod.MODID, value = Dist.CLIENT)
    public static final class ForgeEvents {
        @SubscribeEvent
        public static void onRenderOverlay(RenderGuiOverlayEvent.Pre event) {
            if (event.getOverlay() == VanillaGuiOverlay.POTION_ICONS.type()) event.setCanceled(true);
        }
    }
}
