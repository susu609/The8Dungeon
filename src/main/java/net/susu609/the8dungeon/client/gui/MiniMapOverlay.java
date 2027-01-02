package net.susu609.the8dungeon.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.client.gui.components.toasts.RecipeToast;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ToastAddEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.dungeon.DungeonClientState;
import net.susu609.the8dungeon.dungeon.DungeonLayout;
import net.susu609.the8dungeon.replay.ReplayView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Minimap dungeon vẽ trên HUD (chỉ chạy ở client).
 * <p>
 * Luồng mỗi khung hình:
 * 1. Cập nhật mức phóng zoom 0..1 (0 = bản
 * đồ nhỏ, 1 = đang giữ Tab).
 * 2. Nửa đầu: bản đồ nhỏ mờ dần đi. Nửa sau:
 * bản đồ lớn hiện dần lên.
 * 3. Dời + phóng "tờ giấy" (pose) một lần →
 * mọi lệnh vẽ sau đó dùng toạ độ gốc (0,0).
 * 4. Vẽ phòng (chế độ khám phá) → mũi tên
 * người chơi, rồi trả tờ giấy và màu về như cũ.
 * Không có nền nên nhìn xuyên được; bản đồ
 * lớn chỉ rộng bằng vùng phòng đã thấy.
 * <p>
 * Dữ liệu: layout dựng lại từ seed, danh sách phòng đã khám phá do SERVER gửi xuống
 * (DungeonClientState.visited). Client không tự quyết phòng nào đã đi qua.
 */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID, value = Dist.CLIENT)
public final class MiniMapOverlay {

    // ===== Ảnh atlas 256x256 =====
    private static final ResourceLocation ICONS = ResourceLocation.fromNamespaceAndPath(Susu609Mod.MODID, "textures/map/minimap_icons.png");
    private static final int TEX = 256;    // cỡ cả ảnh, blit cần để đổi pixel → UV 0..1

    // Bản đồ UV (pixel trong ảnh). Ảnh gốc mỗi ô 16 px.
    private static final int V_PLAYER = 0;           // hàng 0: mũi tên người chơi (u = 0)
    private static final int V_ICON = 16;            // hàng 1: icon vai trò phòng
    private static final int V_ROOM = 32;            // hàng 2-3: ô phòng
    private static final int U_ROOM1_LIT = 0, U_ROOM1_DARK = 16;   // 1x1   (16x16)
    private static final int U_ROOM2_LIT = 32, U_ROOM2_DARK = 48;   // 1x2 dọc (16x32)

    // ===== Kích thước trên màn hình =====
    private static final int CELL_PX = 8;                 // 1 ô dungeon = 8 px (ảnh 16 px thu nhỏ 1/2)
    private static final int MARGIN = 8;
    static final int EDGE = MARGIN - 2;                   // distance from the screen edge to the map border
    private static final int ORIGIN_OFFSET = 96;          // fixedOrigin = -96 → cộng 96 để góc dungeon thành 0
    private static final int VIEW = 5;                     // 5x5 ô
    private static final int SMALL_SCALE = 2;              // phóng 2 lần cho dễ nhìn
    private static final int BOX = VIEW * CELL_PX * SMALL_SCALE;   // 80 px
    private static final int BIG_SCALE = 4;
            // halved until the found rooms
            // fit the screen
    private static final int EFFECT_SPACE = 52;
            // kept free under the big map
            // for one effect icon and "+N"
    private static final float SMALL_ALPHA =
            0.75F;
    private static final int FRAME = 0xDD000000;
    private static final float FADE_MS = 200F;
            // small map out + big map in

    private static float zoom;
            // 0 = small, 1 = big; render
            // thread only
    private static long lastFrame;

    /** First free y under the map, for HUD
     * parts stacked below it. It slides
     * along while the map changes size. */
    static int bottom(Minecraft mc) {
        DungeonLayout layout =
                DungeonClientState.layout();
        if (layout == null) return MARGIN;
        int height = BOX;
        if (zoom > 0F) {
            Bounds bounds = boundsOf(
                    visibleRooms(layout));
            int big = bounds.height() *
                    bigScale(bounds,
                            mc.getWindow()
                                    .getGuiScaledWidth(),
                            mc.getWindow()
                                    .getGuiScaledHeight());
            height = Math.round(
                    Mth.lerp(zoom, BOX, big));
        }
        return MARGIN + height + 6;
    }

    private MiniMapOverlay() {
    }

    private static float mapX(Player p) {
        return (float) ((p.getX() + ORIGIN_OFFSET) * CELL_PX / 16F);
    }

    private static float mapZ(Player p) {
        return (float) ((p.getZ() + ORIGIN_OFFSET) * CELL_PX / 16F);
    }

    // Forge gọi mỗi khung hình, sau khi HUD vanilla đã vẽ xong.
    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;   // chưa vào world / F1
        if (ReplayView.isActive()) return;                // would cover the replay controls
        DungeonLayout layout =
                DungeonClientState.layout();
        if (layout == null) return;
        List<DungeonLayout.Room> rooms =
                visibleRooms(layout);
        if (rooms.isEmpty())
            return;                      //
        // visited rooms not received yet
        updateZoom(
                mc.options.keyPlayerList.isDown());
        if (zoom < 0.5F)
            drawSmall(event.getGuiGraphics(),
                    mc.player, layout, rooms,
                    1F - zoom * 2F);
        else drawBig(event.getGuiGraphics(),
                mc.player, layout, rooms,
                zoom * 2F - 1F);
    }

    /**
     * Vanilla toasts slide in over the map. Crafting, tutorial and vanilla advancement toasts say nothing useful
     * in a dungeon ("find a tree" would even stay up until the player gets wood), so they never get queued.
     * SystemToast is kept because it reports real problems.
     */
    @SubscribeEvent
    public static void onToastAdd(ToastAddEvent event) {
        if (DungeonClientState.layout() == null) return;
        Toast toast = event.getToast();
        if (toast instanceof RecipeToast || toast instanceof TutorialToast || toast instanceof AdvancementToast) {
            event.setCanceled(true);
        }
    }

    // Theo đồng hồ thật, không theo số khung
    // hình → máy nhanh hay chậm đều mờ trong
    // FADE_MS.
    private static void updateZoom(
            boolean big) {
        long now = Util.getMillis();
        float step =
                (now - lastFrame) / FADE_MS;
        lastFrame = now;
        zoom = Mth.clamp(
                zoom + (big ? step : -step), 0F,
                1F);
    }

    private static void drawSmall(GuiGraphics g,
                                  Player player,
                                  DungeonLayout layout,
                                  List<DungeonLayout.Room> rooms,
                                  float fade) {
        int x = g.guiWidth() - BOX -
                MARGIN;              // luôn
        // ở góc phải trên
        int y = MARGIN;
        g.setColor(1F, 1F, 1F, fade);
        drawFrame(g, x, y);
        RenderSystem.enableBlend();                       // sau drawFrame: fill() tắt blend, phòng sẽ không mờ
        g.enableScissor(x, y, x + BOX, y +
                BOX);          // cắt mọi thứ
        // ngoài khung
        g.pose().pushPose();
        g.pose().translate(x + BOX / 2F,
                y + BOX / 2F,
                0);           // ① gốc ở GIỮA
        // khung
        g.pose().scale(SMALL_SCALE, SMALL_SCALE,
                1F);                // ②
        // phóng ×2
        g.pose().translate(-mapX(player),
                -mapZ(player),
                0);         // ③ kéo người
        // chơi về gốc
        g.setColor(1F, 1F, 1F,
                SMALL_ALPHA * fade);
        drawRooms(g, layout, rooms);
        drawPlayer(g,
                player);                            // vẽ sau cùng → nằm trên phòng
        g.pose().popPose();
        g.disableScissor();                               // phải tắt, nếu không cả HUD bị cắt
        g.setColor(1F, 1F, 1F,
                1F);                       //
        // quên dòng này → hotbar cũng mờ
    }

    private static void drawBig(GuiGraphics g,
                                Player player,
                                DungeonLayout layout,
                                List<DungeonLayout.Room> rooms,
                                float fade) {
        Bounds bounds = boundsOf(rooms);
        int scale =
                bigScale(bounds, g.guiWidth(),
                        g.guiHeight());
        RenderSystem.enableBlend();
        g.pose().pushPose();
        g.pose().translate(
                g.guiWidth() - MARGIN -
                        bounds.width() * scale,
                MARGIN, 0);
        g.pose().scale(scale, scale, 1F);
        g.pose().translate(
                -bounds.x0() * CELL_PX,
                -bounds.z0() * CELL_PX,
                0);   // góc vùng đã thấy về gốc
        g.setColor(1F, 1F, 1F, fade);
        drawRooms(g, layout, rooms);
        drawPlayer(g, player);
        g.pose().popPose();
        g.setColor(1F, 1F, 1F, 1F);
    }

    // Chỉ viền 2 px, bên trong để trống cho
    // nhìn xuyên.
    private static void drawFrame(GuiGraphics g,
                                  int x,
                                  int y) {
        g.fill(x - 2, y - 2, x + BOX + 2, y,
                FRAME);                 // trên
        g.fill(x - 2, y + BOX, x + BOX + 2,
                y + BOX + 2, FRAME);     // dưới
        g.fill(x - 2, y, x, y + BOX,
                FRAME);                         // trái
        g.fill(x + BOX, y, x + BOX + 2, y + BOX,
                FRAME);             // phải
    }

    private static Bounds boundsOf(
            List<DungeonLayout.Room> rooms) {
        int x0 = Integer.MAX_VALUE, z0 =
                Integer.MAX_VALUE, x1 = 0, z1 =
                0;
        for (DungeonLayout.Room room : rooms) {
            x0 = Math.min(x0, room.cx());
            z0 = Math.min(z0, room.cz());
            x1 = Math.max(x1,
                    room.cx() + room.cellsX());
            z1 = Math.max(z1,
                    room.cz() + room.cellsZ());
        }
        return rooms.isEmpty() ?
                new Bounds(0, 0, 0, 0) :
                new Bounds(x0, z0, x1, z1);
    }

    // Powers of two only, so the 16 px art
    // keeps whole pixels.
    private static int bigScale(Bounds bounds,
                                int guiWidth,
                                int guiHeight) {
        int scale = BIG_SCALE;
        while (scale > 1 &&
                (bounds.width() * scale >
                        guiWidth / 2
                        || bounds.height() *
                        scale >
                        guiHeight - MARGIN -
                                EFFECT_SPACE))
            scale /= 2;
        return scale;
    }

    /**
     * Chế độ khám phá:
     * đã khám phá (server gửi)        → ô SÁNG
     * nối cửa với phòng đã khám phá   → ô TỐI + icon
     * còn lại                          → không vẽ
     */
    private static List<DungeonLayout.Room> visibleRooms(
            DungeonLayout layout) {
        Set<Integer> seen = DungeonClientState.visited();

        // Gom các phòng "kề": đi theo lối ra của mọi phòng đã khám phá.
        Set<Integer> near = new HashSet<>();
        for (DungeonLayout.Room r : layout.rooms()) {
            if (seen.contains(r.id())) {
                for (DungeonLayout.Exit e : layout.exitsOf(r)) near.add(e.toRoom());
            }
        }

        List<DungeonLayout.Room> visible =
                new ArrayList<>();
        for (DungeonLayout.Room r :
                layout.rooms()) {
            if (seen.contains(r.id()) ||
                    near.contains(r.id()))
                visible.add(r);
        }
        return visible;
    }

    private static void drawRooms(GuiGraphics g,
                                  DungeonLayout layout,
                                  List<DungeonLayout.Room> rooms) {
        for (DungeonLayout.Room room : rooms) {
            boolean seenRoom =
                    DungeonClientState.visited()
                            .contains(room.id());
            int sx = room.cx() * CELL_PX;                               // ô lưới → pixel
            int sy = room.cz() * CELL_PX;
            int w = room.cellsX(), h = room.cellsZ();
            int u1 = seenRoom ? U_ROOM1_LIT : U_ROOM1_DARK;
            int u2 = seenRoom ? U_ROOM2_LIT : U_ROOM2_DARK;

            // blit 11 tham số: (ảnh, x, y, cỡ VẼ w, h, u, v, cỡ CẮT w, h, cỡ ảnh w, h)
            if (w == 1 && h == 1) {
                g.blit(ICONS, sx, sy, 8, 8, u1, V_ROOM, 16, 16, TEX, TEX);
            } else if (w == 1 && h == 2) {
                g.blit(ICONS, sx, sy, 8, 16, u2, V_ROOM, 16, 32, TEX, TEX);
            } else if (w == 2 && h == 1) {
                // Không có ảnh ngang → xoay ảnh dọc 90°.
                // Xoay quanh (0,0): (x, y) → (-y, x), ảnh lòi sang trái 16 px → dời gốc sang phải 16.
                g.pose().pushPose();
                g.pose().translate(sx + 16, sy, 0);
                g.pose().mulPose(Axis.ZP.rotationDegrees(90));
                g.blit(ICONS, 0, 0, 8, 16, u2, V_ROOM, 16, 32, TEX, TEX);
                g.pose().popPose();
            }

            int iconU = iconU(layout.roleOf(room));
            if (iconU >= 0) {
                // giữa phòng, kể cả phòng
                // dài 2 ô
                g.blit(ICONS, sx +
                                (w - 1) * CELL_PX / 2,
                        sy + (h - 1) * CELL_PX /
                                2, 8, 8, iconU,
                        V_ICON, 16, 16, TEX,
                        TEX);
            }
        }
    }

    /**
     * Mũi tên người chơi, xoay theo hướng nhìn.
     * yaw Minecraft: 0 = nam, 90 = tây, 180 = bắc, 270 = đông.
     * Ảnh mũi tên chỉ lên (bắc) → xoay (yaw + 180) độ.
     */
    private static void drawPlayer(GuiGraphics g, Player player) {
        // getX() số thực → mũi tên trượt mượt; block → ô (÷16) → pixel (×CELL_PX)
        g.pose().pushPose();
        g.pose().translate(mapX(player),
                mapZ(player),
                0);                     //
        // tâm xoay = người chơi
        g.pose().mulPose(Axis.ZP.rotationDegrees(player.getYRot() + 180F));
        g.blit(ICONS, -4, -4, 8, 8, 0, V_PLAYER, 16, 16, TEX, TEX);            // lệch -4: tâm ảnh trùng tâm xoay
        g.pose().popPose();
    }

    // Vai trò phòng → cột icon ở hàng V_ICON; -1 = không có icon.
    private static int iconU(DungeonLayout.Role role) {
        return switch (role) {
            case SHOP -> 0;
            case TREASURE -> 16;
            case BOSS -> 32;
            case LIBRARY -> 48;
            case MYSTERY -> 64;
            case ELITE -> 80;
            default -> -1;    // START, NORMAL
        };
    }

    /**
     * Smallest rectangle around the drawn
     * rooms, in grid cells; the far edges
     * are exclusive.
     */
    private record Bounds(int x0, int z0,
                          int x1, int z1) {
        int width() {
            return (x1 - x0) * CELL_PX;
        }

        int height() {
            return (z1 - z0) * CELL_PX;
        }
    }
}
