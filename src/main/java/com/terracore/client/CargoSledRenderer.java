package com.terracore.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.terracore.TerraCore;
import com.terracore.expedition.CargoSled;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Trenó de carga, que balança ao apanhar como os barcos. */
final class CargoSledRenderer extends EntityRenderer<CargoSled, CargoSledRenderer.State> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(TerraCore.id("cargo_sled"), "main");
    private static final Identifier TEXTURE = TerraCore.id("textures/entity/cargo_sled.png");

    private final SledModel model;

    CargoSledRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new SledModel(context.bakeLayer(LAYER));
        this.shadowRadius = 0.7F;
    }

    /** Desenhado de frente para o norte, com o chão em y = 0 e a altura para cima negativa, como nos modelos do jogo. */
    static LayerDefinition createModel() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        CubeListBuilder runner = CubeListBuilder.create()
                .texOffs(0, 0).addBox(-1, -1, -13, 2, 1, 26)
                .texOffs(0, 27).addBox(-1, -4, -14, 2, 4, 1)
                .texOffs(6, 27).addBox(-0.5F, -4, -7, 1, 3, 1)
                .texOffs(6, 27).addBox(-0.5F, -4, 7, 1, 3, 1);
        root.addOrReplaceChild("left_runner", runner, PartPose.offset(7, 0, 0));
        root.addOrReplaceChild("right_runner", runner, PartPose.offset(-7, 0, 0));
        root.addOrReplaceChild("deck", CubeListBuilder.create()
                .texOffs(0, 32).addBox(-8, -5, -12, 16, 1, 24), PartPose.ZERO);
        root.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(58, 0).addBox(-6, -13, 1, 12, 8, 10)
                .texOffs(58, 18).addBox(-1, -10, 0, 2, 3, 1), PartPose.ZERO);
        root.addOrReplaceChild("handle", CubeListBuilder.create()
                .texOffs(12, 27).addBox(-8, -14, 11, 1, 9, 1)
                .texOffs(12, 27).addBox(7, -14, 11, 1, 9, 1)
                .texOffs(58, 22).addBox(-8, -15, 11, 16, 1, 1), PartPose.ZERO);
        return LayerDefinition.create(mesh, 112, 64);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CargoSled sled, State state, float partialTick) {
        super.extractRenderState(sled, state, partialTick);
        state.yaw = sled.getYRot(partialTick);
        state.hurtTime = sled.getHurtTime() - partialTick;
        state.hurtDirection = sled.getHurtDir();
        state.damage = Math.max(sled.getDamage() - partialTick, 0);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.rotateDegrees(Axis.YP, 180 - state.yaw);
        if (state.hurtTime > 0) {
            poseStack.rotateDegrees(Axis.ZP, Mth.sin(state.hurtTime) * state.hurtTime * state.damage / 10 * state.hurtDirection);
        }
        poseStack.scale(-1, -1, 1);
        collector.submitModel(this.model, state, poseStack, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    private static final class SledModel extends EntityModel<State> {
        SledModel(ModelPart root) {
            super(root);
        }
    }

    static final class State extends EntityRenderState {
        private float yaw;
        private float hurtTime;
        private int hurtDirection;
        private float damage;
    }
}
