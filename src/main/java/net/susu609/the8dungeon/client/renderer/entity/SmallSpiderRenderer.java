package net.susu609.the8dungeon.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.SpiderRenderer;
import net.minecraft.world.entity.monster.Spider;

/**
 * Vanilla spider model and texture at 50%,
 * matching the small_spider hitbox (same
 * approach as vanilla CaveSpiderRenderer).
 */
public class SmallSpiderRenderer
        extends SpiderRenderer<Spider> {

    private static final float SCALE = 0.5F;

    public SmallSpiderRenderer(
            EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius *= SCALE;
    }

    @Override
    protected void scale(Spider spider,
                         PoseStack pose,
                         float partialTick) {
        pose.scale(SCALE, SCALE, SCALE);
    }
}
