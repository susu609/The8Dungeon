package net.susu609.the8dungeon.client.renderer.entity;

import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.resources.ResourceLocation;
import net.susu609.the8dungeon.world.entity.MerchantEntity;
import org.jetbrains.annotations.NotNull;

/**
 * Vanilla villager-shaped model (head
 * follows the look goals) with the
 * wandering trader skin.
 */
public class MerchantRenderer extends
        MobRenderer<MerchantEntity,
                VillagerModel<MerchantEntity>> {
    private static final ResourceLocation SKIN =
            ResourceLocation.fromNamespaceAndPath(
                    "minecraft",
                    "textures/entity/wandering_trader.png");

    public MerchantRenderer(
            EntityRendererProvider.Context ctx) {
        super(ctx, new VillagerModel<>(
                ctx.bakeLayer(
                        ModelLayers.WANDERING_TRADER)),
                0.5F);
        addLayer(new CrossedArmsItemLayer<>(this,
                ctx.getItemInHandRenderer()));
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(
            @NotNull MerchantEntity e) {
        return SKIN;
    }
}
