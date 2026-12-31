package net.susu609.the8dungeon.client.gui;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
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
import net.susu609.the8dungeon.replay.ReplayView;

@Mod.EventBusSubscriber(modid = Susu609Mod.MODID, value = Dist.CLIENT)
public final class ResourceHudOverlay {

    private static final ResourceLocation BARS = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/gui/bars.png");

    private static final int MARGIN = 8;

    private static final int TEXTURE_WIDTH = 182;
    private static final int TEXTURE_HEIGHT = 5;
    private static final int TEXTURE_SIZE = 256;

    private static final int MIN_WIDTH = 80;
    private static final int MAX_WIDTH = 182;

    // Vẽ đúng 1:1 với texture (cao 5px) để không bị co dãn theo chiều dọc.
    private static final int BAR_HEIGHT = TEXTURE_HEIGHT;
    // Mỗi thanh cách nhau: cao thanh + viền 2px + hở 1px.
    private static final int BAR_SPACING = BAR_HEIGHT + 3;
    // Bề rộng mỗi đuôi (đầu trái / đầu phải) được cắt riêng, giữ nguyên hình.
    private static final int CAP = 3;
    // Thân giữa trong texture, dùng để lặp (kéo UV) thay vì co dãn.
    private static final int BODY = TEXTURE_WIDTH - CAP * 2;

    // (1) Nền chung đen mờ 50%, viền từng thanh màu DARK_GRAY của MC.
    private static final int PANEL_COLOR = 0x80000000;
    private static final int EDGE_COLOR = 0xFF000000 | ChatFormatting.DARK_GRAY.getColor();
    private static final int PAD = 3;

    // (3) Chữ số: cỡ mong muốn ≈ nửa font. Cỡ thật được làm tròn theo pixel màn hình (xem textScale).
    private static final float TEXT_SCALE = 0.5F;
    // Chiều cao nét chữ thật của font MC (không tính dòng trống dưới): 7px.
    private static final int GLYPH_HEIGHT = 7;

    // (4) Vệt trễ: tụt về giá trị thật với tốc độ LAG_SPEED (phần thanh / giây).
    private static final float LAG_SPEED = 0.6F;
    private static final int LAG_COLOR = 0xC0FFFFFF;
    private static final float[] lag = {-1F, -1F, -1F};   // -1 = chưa có, lấy ngay giá trị hiện tại
    private static long lastNanos = 0L;

    private static final float BASE_RESOURCE = 20F;

    private ResourceHudOverlay() {
    }

    // Điều kiện ẨN HUD (tên giữ nguyên như cũ).
    private static boolean shouldRender() {
        Minecraft mc = Minecraft.getInstance();

        return mc.player == null || mc.level == null || mc.options.hideGui || mc.player.isSpectator() || mc.player.isCreative() || DungeonClientState.layout() == null;
    }

    // Ẩn máu và đói Vanilla.
    @SubscribeEvent
    public static void onRenderOverlay(RenderGuiOverlayEvent.Pre event) {
        if (shouldRender()) return;

        var overlay = event.getOverlay();

        if (overlay == VanillaGuiOverlay.PLAYER_HEALTH.type() || overlay == VanillaGuiOverlay.FOOD_LEVEL.type()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (shouldRender()) return;
        // The values would belong to the replay camera, whose health is always full.
        if (ReplayView.isActive()) return;

        Minecraft mc = Minecraft.getInstance();
        GuiGraphics g = event.getGuiGraphics();
        var resources = ClientboundResourcesPacket.snapshot();
        assert mc.player != null;

        float[] cur = {mc.player.getHealth(), resources.mana(), resources.stamina()};
        float[] max = {mc.player.getMaxHealth(), resources.maxMana(), resources.maxStamina()};
        BossEvent.BossBarColor[] colors = {BossEvent.BossBarColor.RED, BossEvent.BossBarColor.BLUE, BossEvent.BossBarColor.GREEN};

        // Thời gian giữa 2 frame (giây), để vệt trễ tụt đều ở mọi FPS.
        long now = System.nanoTime();
        float dt = lastNanos == 0L ? 0F : Math.min(0.1F, (now - lastNanos) / 1e9F);
        lastNanos = now;

        // (1) Nền chung: rộng theo thanh dài nhất + chỗ cho chữ số.
        int maxW = 0;
        for (float m : max) maxW = Math.max(maxW, calculateWidth(m));
        g.fill(MARGIN - PAD, MARGIN - PAD,
                MARGIN + maxW + PAD, MARGIN + BAR_SPACING * 3 - 3 + PAD, PANEL_COLOR);

        for (int i = 0; i < 3; i++) {
            int y = MARGIN + BAR_SPACING * i;
            int width = calculateWidth(max[i]);
            renderBar(g, i, MARGIN, y, width, cur[i], max[i], colors[i], dt);
            renderNumber(g, mc.font, MARGIN, y, width, cur[i], max[i]);
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientboundResourcesPacket.clear();
        lag[0] = lag[1] = lag[2] = -1F;
        lastNanos = 0L;
    }

    // Tính chiều dài dựa trên tài nguyên tối đa.
    private static int calculateWidth(float maximum) {
        double ratio = Math.max(1.0, maximum / BASE_RESOURCE);
        double growth = Math.log(ratio) / Math.log(2);

        return Mth.clamp((int) Math.round(MIN_WIDTH + growth * 32), MIN_WIDTH, MAX_WIDTH);
    }

    // Renderer chung cho HP, Mana và Stamina.
    private static void renderBar(GuiGraphics g, int index, int x, int y, int width, float current, float maximum,
                                  BossEvent.BossBarColor color, float dt) {
        if (maximum <= 0 || width <= 0) return;

        float progress = Mth.clamp(current / maximum, 0F, 1F);

        // (4) Hồi lên: vệt nhảy theo ngay. Mất đi: vệt tụt từ từ.
        if (lag[index] < progress) lag[index] = progress;
        else lag[index] = Math.max(progress, lag[index] - LAG_SPEED * dt);

        int fillWidth = Math.round(width * progress);
        int lagWidth = Math.round(width * lag[index]);
        int v = color.ordinal() * 10;

        g.setColor(1F, 1F, 1F, 1F);

        // (1) Viền 1px quanh thanh.
        g.renderOutline(x - 1, y - 1, width + 2, BAR_HEIGHT + 2, EDGE_COLOR);

        // Background.
        drawSliced(g, x, y, width, v);

        // (4) Vệt trễ: phần [fill..lag] tô trắng mờ, nằm dưới phần đầy.
        if (lagWidth > fillWidth) {
            g.fill(x + fillWidth, y + 1, x + lagWidth, y + BAR_HEIGHT - 1, LAG_COLOR);
        }

        // Fill: vẽ cả thanh đầy rồi cắt (scissor) theo phần trăm, nên đuôi phải chỉ hiện khi đầy.
        if (fillWidth > 0) {
            g.enableScissor(x, y, x + fillWidth, y + BAR_HEIGHT);
            drawSliced(g, x, y, width, v + 5);
            g.disableScissor();
        }
    }

    // (3) "12/20" nằm giữa thanh, có viền tối.
    private static void renderNumber(GuiGraphics g, Font font, int x, int y, int width, float current, float maximum) {
        String text = Mth.ceil(current) + "/" + Mth.ceil(maximum);
        int dark = ChatFormatting.BLACK.getColor();
        double gs = Minecraft.getInstance().getWindow().getGuiScale();
        float scale = textScale(gs);

        // Canh giữa thanh, rồi làm tròn về đúng pixel màn hình: toạ độ lẻ nửa pixel làm chữ bị mất hàng.
        float tx = snap(x + (width - font.width(text) * scale) / 2F, gs);
        float ty = snap(y + (BAR_HEIGHT - GLYPH_HEIGHT * scale) / 2F, gs);

        g.pose().pushPose();
        g.pose().translate(tx, ty, 0);
        g.pose().scale(scale, scale, 1F);
        for (int[] o : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
            g.drawString(font, text, o[0], o[1], dark, false);
        }
        g.drawString(font, text, 0, 0, 0xFFFFFF, false);
        g.pose().popPose();
    }

    // Mỗi pixel font phải bằng ĐÚNG một số nguyên pixel màn hình, nếu không có hàng/cột bị nuốt (chữ bị cắt xén).
    // GUI scale 2 → 1 px; scale 3 → 2 px (≈0.67); scale 4 → 2 px (0.5).
    private static float textScale(double guiScale) {
        long px = Math.max(1, Math.round(guiScale * TEXT_SCALE));
        return (float) (px / guiScale);
    }

    private static float snap(float v, double guiScale) {
        return (float) (Math.round(v * guiScale) / guiScale);
    }

    // Vẽ thanh theo 3 mảnh: đuôi trái | thân lặp | đuôi phải. Mọi mảnh đều 1:1, không co dãn.
    private static void drawSliced(GuiGraphics g, int x, int y, int width, int v) {
        if (width < CAP * 2) width = CAP * 2;

        // Đuôi trái: cột u 0..CAP của texture.
        g.blit(BARS, x, y, 0, v, CAP, TEXTURE_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE);

        // Thân: lặp đoạn u CAP..CAP+BODY cho tới khi đủ bề rộng (đoạn cuối cắt ngắn).
        int bodyEnd = x + width - CAP;
        for (int dx = x + CAP; dx < bodyEnd; dx += BODY) {
            int w = Math.min(BODY, bodyEnd - dx);
            g.blit(BARS, dx, y, CAP, v, w, TEXTURE_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE);
        }

        // Đuôi phải: cột u (182-CAP)..182 của texture.
        g.blit(BARS, bodyEnd, y, TEXTURE_WIDTH - CAP, v, CAP, TEXTURE_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE);
    }
}
