package net.susu609.the8dungeon.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.dungeon.DungeonClientState;
import net.susu609.the8dungeon.network.ClientboundResourcesPacket;

@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        value = Dist.CLIENT
)
public final class ResourceHudOverlay {

    private static final ResourceLocation BARS =
            ResourceLocation.fromNamespaceAndPath(
                    "minecraft", "textures/gui/bars.png"
            );

    private static final int MARGIN = 8;

    private static final int TEXTURE_WIDTH = 182;
    private static final int TEXTURE_HEIGHT = 5;
    private static final int TEXTURE_SIZE = 256;

    private static final int MIN_WIDTH = 80;
    private static final int MAX_WIDTH = 182;
    private static final int BAR_HEIGHT = 8;

    private ResourceHudOverlay() {
    }

    // Điều kiện hiển thị HUD.
    private static boolean shouldRender() {
        Minecraft mc = Minecraft.getInstance();

        return mc.player != null
                && mc.level != null
                && !mc.options.hideGui
                && !mc.player.isSpectator()
                && !mc.player.isCreative()
                && DungeonClientState.layout() != null;
    }

    // Ẩn máu và đói Vanilla.
    @SubscribeEvent
    public static void onRenderOverlay(
            RenderGuiOverlayEvent.Pre event
    ) {
        if (!shouldRender()) return;

        var overlay = event.getOverlay();

        if (overlay == VanillaGuiOverlay.PLAYER_HEALTH.type()
                || overlay == VanillaGuiOverlay.FOOD_LEVEL.type()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (!shouldRender()) return;

        Minecraft mc = Minecraft.getInstance();
        GuiGraphics g = event.getGuiGraphics();

        var resources = ClientboundResourcesPacket.snapshot();

        renderResource(
                g, MARGIN,
                mc.player.getHealth(),
                mc.player.getMaxHealth(),
                20F,
                BossEvent.BossBarColor.RED
        );

        renderResource(
                g, MARGIN + 12,
                resources.mana(),
                resources.maxMana(),
                25F,
                BossEvent.BossBarColor.BLUE
        );

        renderResource(
                g, MARGIN + 24,
                resources.stamina(),
                resources.maxStamina(),
                50F,
                BossEvent.BossBarColor.GREEN
        );
    }
    @SubscribeEvent
    public static void onLogout(
            ClientPlayerNetworkEvent.LoggingOut event
    ) {
        ClientboundResourcesPacket.clear();
    }
    private static void renderResource(
            GuiGraphics g,
            int y,
            float current,
            float maximum,
            float base,
            BossEvent.BossBarColor color
    ) {
        int width = calculateWidth(maximum, base);

        width = Math.min(width, g.guiWidth() / 3);

        renderBar(
                g,
                MARGIN, y,
                width, BAR_HEIGHT,
                current, maximum,
                color
        );
    }
    // Tính chiều dài dựa trên tài nguyên tối đa.
    private static int calculateWidth(
            float maximum,
            float base
    ) {
        double ratio = Math.max(1.0, maximum / base);
        double growth = Math.log(ratio) / Math.log(2);

        return Mth.clamp(
                (int) Math.round(MIN_WIDTH + growth * 32),
                MIN_WIDTH,
                MAX_WIDTH
        );
    }

    // Renderer chung cho HP, Mana và Stamina.
    private static void renderBar(
            GuiGraphics g,
            int x,
            int y,
            int width,
            int height,
            float current,
            float maximum,
            BossEvent.BossBarColor color
    ) {
        if (maximum <= 0 || width <= 0) return;

        float progress = Mth.clamp(
                current / maximum, 0F, 1F
        );

        int fillWidth = Math.round(width * progress);
        int v = color.ordinal() * 10;

        g.setColor(1F, 1F, 1F, 1F);

        // Background.
        g.blit(
                BARS,
                x, y,
                width, height,
                0, v,
                TEXTURE_WIDTH, TEXTURE_HEIGHT,
                TEXTURE_SIZE, TEXTURE_SIZE
        );

        // Fill.
        if (fillWidth > 0) {
            g.enableScissor(
                    x, y,
                    x + fillWidth,
                    y + height
            );

            g.blit(
                    BARS,
                    x, y,
                    width, height,
                    0, v + 5,
                    TEXTURE_WIDTH, TEXTURE_HEIGHT,
                    TEXTURE_SIZE, TEXTURE_SIZE
            );

            g.disableScissor();
        }
    }
}