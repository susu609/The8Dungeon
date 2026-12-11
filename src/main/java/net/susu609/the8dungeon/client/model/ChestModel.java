package net.susu609.the8dungeon.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.client.animation.definitions.ChestAnimation;
import net.susu609.the8dungeon.world.level.block.entity.ChestVisual;
import org.jetbrains.annotations.NotNull;

public class ChestModel<T extends Entity & ChestVisual>
        extends HierarchicalModel<T> {
    // This layer location should be baked
    // with EntityRendererProvider.Context in
    // the entity renderer and passed into
    // this model's constructor
    public static final ModelLayerLocation
            LAYER_LOCATION =
            new ModelLayerLocation(
                    ResourceLocation.fromNamespaceAndPath(
                            Susu609Mod.MODID,
                            "chest"), "main");
    private final ModelPart bone;
    private final ModelPart base;
    private final ModelPart lid;
    private final ModelPart knob;

    public ChestModel(ModelPart root) {
        this.bone = root.getChild("bone");
        this.base = this.bone.getChild("base");
        this.lid = this.bone.getChild("lid");
        this.knob = this.lid.getChild("knob");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition =
                new MeshDefinition();
        PartDefinition partdefinition =
                meshdefinition.getRoot();

        PartDefinition bone =
                partdefinition.addOrReplaceChild(
                        "bone",
                        CubeListBuilder.create(),
                        PartPose.offset(-8.0F,
                                24.0F, 8.0F));

        PartDefinition base =
                bone.addOrReplaceChild("base",
                        CubeListBuilder.create()
                                .texOffs(0, 19)
                                .addBox(1.0F,
                                        0.0F,
                                        1.0F,
                                        14.0F,
                                        10.0F,
                                        14.0F,
                                        new CubeDeformation(
                                                0.0F)),
                        PartPose.offsetAndRotation(
                                0.0F, 0.0F,
                                0.0F, 3.1416F,
                                0.0F, 0.0F));

        PartDefinition lid =
                bone.addOrReplaceChild("lid",
                        CubeListBuilder.create()
                                .texOffs(0, 0)
                                .addBox(1.0F,
                                        0.0F,
                                        0.0F,
                                        14.0F,
                                        5.0F,
                                        14.0F,
                                        new CubeDeformation(
                                                0.0F)),
                        PartPose.offsetAndRotation(
                                0.0F, -9.0F,
                                -1.0F, 3.1416F,
                                0.0F, 0.0F));

        PartDefinition knob =
                lid.addOrReplaceChild("knob",
                        CubeListBuilder.create()
                                .texOffs(0, 0)
                                .addBox(-1.0F,
                                        -2.0F,
                                        -0.5F,
                                        2.0F,
                                        4.0F,
                                        1.0F,
                                        new CubeDeformation(
                                                0.0F)),
                        PartPose.offset(8.0F,
                                0.0F, 14.5F));

        return LayerDefinition.create(
                meshdefinition, 64, 64);
    }

    @Override
    public void setupAnim(
            T entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch) {

        this.root()
                .getAllParts()
                .forEach(ModelPart::resetPose);

        if (!entity.isOpen()) {
            return;
        }

        if (entity.getOpenAnimationState()
                .isStarted()) {

            this.animate(
                    entity.getOpenAnimationState(),
                    ChestAnimation.CHEST_OPEN,
                    ageInTicks
            );

        } else {

            this.lid.xRot -=
                    (float) Math.PI / 2F;
        }
    }

    @Override
    public void renderToBuffer(
            @NotNull PoseStack poseStack,
            @NotNull VertexConsumer vertexConsumer,
            int packedLight, int packedOverlay,
            float red, float green, float blue,
            float alpha) {
        bone.render(poseStack, vertexConsumer,
                packedLight, packedOverlay, red,
                green, blue, alpha);
    }

    @Override
    public @NotNull ModelPart root() {
        return this.bone;
    }
}