package net.susu609.the8dungeon.client.post;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EffectInstance;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.susu609.the8dungeon.client.light.DynamicLights;
import net.susu609.the8dungeon.client.light.GlowRegistry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Tells bloom_extract.fsh where the glowing
 * parts of dropped items are. They bob and
 * spin, so every frame.
 */
final class DroppedItemGlow {
    /**
     * The shader has as many uniforms.
     */
    private static final int MAX_ITEMS = 4;
    private static final double RANGE = 16;

    private DroppedItemGlow() {
    }

    static void upload(EffectInstance effect,
                       Minecraft mc, Vec3 eye,
                       Vec3 base,
                       float partialTick) {
        List<ItemEntity> items =
                nearest(mc, eye);
        effect.safeGetUniform("ItemCount")
                .set((float) items.size());
        for (int i = 0; i < items.size(); i++) {
            ItemEntity item = items.get(i);
            GlowRegistry.Glow glow =
                    GlowRegistry.itemGlow(
                            item.getItem());
            AABB box =
                    placed(mc, item, glow.box(),
                            partialTick).move(
                            base.reverse());
            effect.safeGetUniform("ItemMin" + i)
                    .set((float) box.minX,
                            (float) box.minY,
                            (float) box.minZ);
            effect.safeGetUniform("ItemMax" + i)
                    .set((float) box.maxX,
                            (float) box.maxY,
                            (float) box.maxZ);
            effect.safeGetUniform(
                            "ItemGlow" + i)
                    .set((float) glow.color().x,
                            (float) glow.color().y,
                            (float) glow.color().z,
                            glow.strength());
        }
    }

    private static List<ItemEntity> nearest(
            Minecraft mc, Vec3 eye) {
        List<ItemEntity> items =
                new ArrayList<>();
        for (Entity entity :
                mc.level.entitiesForRendering()) {
            if (entity instanceof ItemEntity item &&
                    item.distanceToSqr(eye) <
                            RANGE * RANGE
                    && DynamicLights.luminance(
                    item) > 0) {
                items.add(item);
            }
        }
        items.sort(Comparator.comparingDouble(
                item -> item.distanceToSqr(
                        eye)));
        return items.subList(0,
                Math.min(MAX_ITEMS,
                        items.size()));
    }

    /**
     * The same steps as ItemEntityRenderer.
     * The result is the box around the
     * turned box.
     */
    private static AABB placed(Minecraft mc,
                               ItemEntity item,
                               AABB box,
                               float partialTick) {
        ItemTransform ground =
                mc.getItemRenderer().getModel(
                                item.getItem(),
                                mc.level, null,
                                item.getId())
                        .getTransforms()
                        .getTransform(
                                ItemDisplayContext.GROUND);
        float bob = Mth.sin((item.getAge() +
                partialTick) / 10F +
                item.bobOffs) * 0.1F + 0.1F;
        double lift =
                bob + 0.25 * ground.scale.y() +
                        ground.translation.y();
        double x = (box.getCenter().x - 0.5) *
                ground.scale.x();
        double z = (box.getCenter().z - 0.5) *
                ground.scale.z();
        double halfX = box.getXsize() / 2 *
                ground.scale.x();
        double halfZ = box.getZsize() / 2 *
                ground.scale.z();
        double sin = Math.sin(
                item.getSpin(partialTick));
        double cos = Math.cos(
                item.getSpin(partialTick));
        double reachX = Math.abs(cos) * halfX +
                Math.abs(sin) * halfZ;
        double reachZ = Math.abs(sin) * halfX +
                Math.abs(cos) * halfZ;
        double centerX = x * cos + z * sin;
        double centerZ = z * cos - x * sin;
        return new AABB(centerX - reachX,
                (box.minY - 0.5) *
                        ground.scale.y() + lift,
                centerZ - reachZ,
                centerX + reachX,
                (box.maxY - 0.5) *
                        ground.scale.y() + lift,
                centerZ + reachZ)
                .move(item.getPosition(
                        partialTick));
    }
}
