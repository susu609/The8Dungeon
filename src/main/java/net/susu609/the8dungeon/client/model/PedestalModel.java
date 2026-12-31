package net.susu609.the8dungeon.client.model;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.world.level.block.entity.PedestalEntity;
import org.jetbrains.annotations.NotNull;

public class PedestalModel<T extends PedestalEntity> extends HierarchicalModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(Susu609Mod.MODID, "pedestal"), "main");
    private final ModelPart root;

    public PedestalModel(ModelPart part) {
        this.root = part.getChild("root");

    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition parts = mesh.getRoot();
        parts.addOrReplaceChild("root", CubeListBuilder.create()
                        .texOffs(0, 17).addBox(-7F, -3F, -7F, 14F, 3F, 14F)    // base
                        .texOffs(0, 34).addBox(-5F, -5F, -5F, 10F, 2F, 10F)    // foot of the column
                        .texOffs(0, 46).addBox(-4F, -11F, -4F, 8F, 6F, 8F)     // column
                        .texOffs(0, 34).addBox(-5F, -13F, -5F, 10F, 2F, 10F)   // capital
                        .texOffs(0, 0).addBox(-7F, -16F, -7F, 14F, 3F, 14F),   // top
                PartPose.offset(0F, 24F, 0F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(@NotNull T entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                          float netHeadYaw, float headPitch) {
        this.root().getAllParts().forEach(ModelPart::resetPose);   // bệ đứng yên
    }

    @Override
    public @NotNull ModelPart root() {
        return this.root;
    }
}