package net.susu609.the8dungeon.client.renderer;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.client.RelicAiming;
import net.susu609.the8dungeon.relic.AimZone;
import net.susu609.the8dungeon.relic.RelicTargets;

/**
 * Draws the zone of the Relic being aimed,
 * in pixels: a dotted ray that ends in a
 * small ring where it will land,
 * or a ring on the floor around the player.
 * It inverts what is behind it like the
 * vanilla crosshair, which it
 * replaces meanwhile.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        value = Dist.CLIENT)
public final class AimZoneRenderer {
    /**
     * Pixel of a vanilla block texture; the
     * far away floor ring needs bigger ones
     * to stay visible.
     */
    private static final double PIXEL =
            1 / 16.0, FLOOR_PIXEL = 1 / 8.0;
    /**
     * In pixels.
     */
    private static final int END_RADIUS = 5;
    private static final double DOT_SIZE =
            1 / 24.0, DOT_GAP = 0.5;
    /**
     * Green and blue of the end ring when
     * the Relic does not work on the enemy
     * there.
     */
    private static final float RED = 0.2F;
    /**
     * Off the surface it lies on, so a ring
     * does not flicker with it.
     */
    private static final double LIFT = 0.03;

    private AimZoneRenderer() {
    }

    /**
     * Last at AFTER_LEVEL: the lighting pass
     * of VisualEffects must not shade the zone.
     */
    @SubscribeEvent(
            priority = EventPriority.LOWEST)
    public static void onRenderLevelStage(
            RenderLevelStageEvent event) {
        if (event.getStage() !=
                RenderLevelStageEvent.Stage.AFTER_LEVEL)
            return;
        Minecraft mc = Minecraft.getInstance();
        AimZone zone = RelicAiming.zone();
        if (zone == null || mc.player == null ||
                mc.options.hideGui) return;
        PoseStack pose =
                worldPose(event.getCamera());
        BufferBuilder quads =
                Tesselator.getInstance()
                        .getBuilder();
        quads.begin(VertexFormat.Mode.QUADS,
                DefaultVertexFormat.POSITION_COLOR);
        float partial = event.getPartialTick();
        if (zone.shape() == AimZone.Shape.LINE)
            drawRay(pose, quads, mc.player,
                    zone, partial);
        else drawFloorRing(pose, quads,
                mc.player, zone, partial);
        drawInverted();
    }

    @SubscribeEvent
    public static void onRenderOverlay(
            RenderGuiOverlayEvent.Pre event) {
        if (RelicAiming.zone() != null &&
                event.getOverlay() ==
                        VanillaGuiOverlay.CROSSHAIR.type())
            event.setCanceled(true);
    }

    /**
     * Draws the collected quads with the
     * blending of Gui.renderCrosshair.
     */
    private static void drawInverted() {
        RenderSystem.setShader(
                GameRenderer::getPositionColorShader);
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        // The first use of a shader after
        // another one resets the blending:
        // get that done before setting ours.
        ShaderInstance shader =
                GameRenderer.getPositionColorShader();
        shader.apply();
        shader.clear();
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(
                GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR,
                GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
                GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ZERO);
        Tesselator.getInstance().end();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
    }

    /**
     * World coordinates as seen by the
     * camera. At AFTER_LEVEL the pose of the
     * event is the projection instead.
     */
    private static PoseStack worldPose(
            Camera camera) {
        PoseStack pose = new PoseStack();
        pose.mulPose(Axis.XP.rotationDegrees(
                camera.getXRot()));
        pose.mulPose(Axis.YP.rotationDegrees(
                camera.getYRot() + 180));
        pose.translate(-camera.getPosition().x,
                -camera.getPosition().y,
                -camera.getPosition().z);
        return pose;
    }

    private static void drawRay(PoseStack pose,
                                VertexConsumer quads,
                                LocalPlayer player,
                                AimZone zone,
                                float partial) {
        Vec3 eye =
                player.getEyePosition(partial),
                look = player.getViewVector(
                        partial);
        RelicTargets.Aim aim =
                RelicTargets.aim(player, eye,
                        look, zone.range());
        Vec3 from =
                RelicTargets.hand(player, eye,
                        look,
                        RelicAiming.hand());
        Vec3 end =
                visibleEnd(aim, eye, partial);
        drawDots(pose, quads, from, end, look);
        // Flat on the block it hits, else
        // facing the player.
        Vec3 normal = aim.face() == null ?
                look.reverse() :
                Vec3.atLowerCornerOf(
                        aim.face().getNormal());
        boolean works = aim.enemy() == null ||
                zone.canAffect().test(player,
                        aim.enemy());
        Vec3 center =
                end.add(normal.scale(LIFT));
        drawRing(pose, quads,
                aim.face() == null ? center :
                        onGrid(center, normal,
                                PIXEL), normal,
                END_RADIUS, PIXEL,
                works ? 1 : RED);
    }

    /**
     * Square dots facing the player, up to
     * the ring at the end.
     */
    private static void drawDots(PoseStack pose,
                                 VertexConsumer quads,
                                 Vec3 from,
                                 Vec3 end,
                                 Vec3 look) {
        Vec3 way = end.subtract(from);
        Vec3 right = across(look).scale(
                DOT_SIZE / 2), up =
                across(look).cross(look)
                        .scale(DOT_SIZE / 2);
        for (double at = DOT_GAP; at <
                way.length() -
                        END_RADIUS * PIXEL;
             at += DOT_GAP) {
            Vec3 dot = from.add(
                    way.normalize().scale(at));
            quad(pose, quads, 1,
                    dot.add(right).add(up),
                    dot.add(right).subtract(up),
                    dot.subtract(right)
                            .subtract(up),
                    dot.subtract(right)
                            .add(up));
        }
    }

    /**
     * The Relic aims at the middle of an
     * enemy; the end is shown on its near
     * side, not hidden inside.
     */
    private static Vec3 visibleEnd(
            RelicTargets.Aim aim, Vec3 eye,
            float partial) {
        if (aim.enemy() == null)
            return aim.end();
        Vec3 moved =
                aim.enemy().getPosition(partial)
                        .subtract(aim.enemy()
                                .position());
        Vec3 middle = aim.end().add(moved);
        return aim.enemy().getBoundingBox()
                .move(moved).clip(eye, middle)
                .orElse(middle);
    }

    private static void drawFloorRing(
            PoseStack pose,
            VertexConsumer quads,
            LocalPlayer player, AimZone zone,
            float partial) {
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 center = onGrid(player.getPosition(
                        partial).add(0, LIFT,
                        0), up,
                FLOOR_PIXEL);
        drawRing(pose, quads, center, up,
                (int) Math.round(zone.range() /
                        FLOOR_PIXEL),
                FLOOR_PIXEL, 1);
    }

    /**
     * Horizontal direction in the plane of
     * the normal.
     */
    private static Vec3 across(Vec3 normal) {
        return normal.cross(
                        Math.abs(normal.y) > 0.99 ?
                                new Vec3(1, 0
                                        , 0) :
                                new Vec3(0, 1
                                        , 0))
                .normalize();
    }

    /**
     * Nearest corner of the pixels of the
     * block face, so the ring covers whole
     * pixels of its texture.
     */
    private static Vec3 onGrid(Vec3 point,
                               Vec3 normal,
                               double pixel) {
        Vec3 across = across(normal), up =
                across.cross(normal);
        double u = point.dot(across), v =
                point.dot(up);
        return point.add(across.scale(
                        Math.round(u / pixel) * pixel -
                                u))
                .add(up.scale(
                        Math.round(v / pixel) *
                                pixel - v));
    }

    /**
     * Pixel circle, one pixel thick, like
     * the usual circle charts for building.
     */
    private static void drawRing(PoseStack pose,
                                 VertexConsumer quads,
                                 Vec3 center,
                                 Vec3 normal,
                                 int radius,
                                 double pixel,
                                 float other) {
        Vec3 across = across(normal), up =
                across.cross(normal);
        for (int row = -radius; row < radius;
             row++) {
            int start = -radius;
            // Neighbours in a row are drawn
            // as one quad.
            for (int column = -radius;
                 column <= radius; column++) {
                if (isEdge(column, row, radius))
                    continue;
                if (column > start) {
                    Vec3 low = center.add(
                            up.scale(row *
                                    pixel)),
                            high =
                                    low.add(up.scale(
                                            pixel));
                    Vec3 left = across.scale(
                            start * pixel),
                            right =
                                    across.scale(
                                            column *
                                                    pixel);
                    quad(pose, quads, other,
                            low.add(left),
                            low.add(right),
                            high.add(right),
                            high.add(left));
                }
                start = column + 1;
            }
        }
    }

    private static boolean isEdge(int column,
                                  int row,
                                  int radius) {
        return isInside(column, row, radius) &&
                !(isInside(column - 1, row,
                        radius)
                        && isInside(column + 1,
                        row, radius) &&
                        isInside(column,
                                row - 1, radius)
                        && isInside(column,
                        row + 1, radius));
    }

    /**
     * By the middle of the pixel.
     */
    private static boolean isInside(int column,
                                    int row,
                                    int radius) {
        double x = column + 0.5, y = row + 0.5;
        return x * x + y * y <= radius * radius;
    }

    /**
     * other: green and blue, 1 for white.
     */
    private static void quad(PoseStack pose,
                             VertexConsumer quads,
                             float other,
                             Vec3... corners) {
        for (Vec3 corner : corners)
            quads.vertex(pose.last().pose(),
                            (float) corner.x,
                            (float) corner.y,
                            (float) corner.z)
                    .color(1, other, other, 1)
                    .endVertex();
    }
}
