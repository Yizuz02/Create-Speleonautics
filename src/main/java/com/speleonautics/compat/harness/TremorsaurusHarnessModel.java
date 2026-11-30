package com.speleonautics.compat.harness;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;

public final class TremorsaurusHarnessModel {
    private TremorsaurusHarnessModel() {
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder harness = CubeListBuilder.create()
                .texOffs(96, 0)
                .addBox(-24.0F, -47.5F, -24.0F, 48.0F, 3.0F, 48.0F)
                .texOffs(150, 65)
                .addBox(-24.0F, -44.5F, -24.0F, 2.0F, 29.0F, 2.0F)
                .texOffs(166, 65)
                .addBox(22.0F, -44.5F, -24.0F, 2.0F, 29.0F, 2.0F)
                .texOffs(182, 65)
                .addBox(-24.0F, -44.5F, 22.0F, 2.0F, 29.0F, 2.0F)
                .texOffs(198, 65)
                .addBox(22.0F, -44.5F, 22.0F, 2.0F, 29.0F, 2.0F)
                .texOffs(0, 105)
                .addBox(-24.0F, -16.5F, -13.0F, 48.0F, 1.0F, 2.0F)
                .texOffs(110, 105)
                .addBox(-24.0F, -16.5F, 11.0F, 48.0F, 1.0F, 2.0F);
        mesh.getRoot().addOrReplaceChild("overlay", harness, PartPose.offset(0.0F, 28.0F, 0.0F));
        return LayerDefinition.create(mesh, 256, 128);
    }
}
