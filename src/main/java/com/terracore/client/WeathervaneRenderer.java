package com.terracore.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.terracore.TerraCore;
import com.terracore.instrument.WeathervaneBlockEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Seta do catavento, que gira sobre o mastro. */
final class WeathervaneRenderer implements BlockEntityRenderer<WeathervaneBlockEntity, WeathervaneRenderer.State> {
    static final ModelLayerLocation ARROW = new ModelLayerLocation(TerraCore.id("weathervane"), "arrow");
    private static final RenderType RENDER_TYPE = RenderTypes.entitySolid(TerraCore.id("textures/entity/weathervane.png"));

    private final ModelPart arrow;

    WeathervaneRenderer(BlockEntityRendererProvider.Context context) {
        this.arrow = context.bakeLayer(ARROW);
    }

    /** Haste, ponta e cauda ao longo do eixo x, com a ponta para o leste, que é o ângulo zero do vento. */
    static LayerDefinition createArrow() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("arrow", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7, -0.5F, -0.5F, 12, 1, 1)
                .texOffs(0, 2).addBox(4, -2.5F, -0.5F, 1, 5, 1)
                .texOffs(4, 2).addBox(5, -1.5F, -0.5F, 1, 3, 1)
                .texOffs(8, 2).addBox(6, -0.5F, -0.5F, 1, 1, 1)
                .texOffs(12, 2).addBox(-8, -2.5F, -0.5F, 3, 5, 1)
                .texOffs(20, 2).addBox(-1, -1, -1, 2, 2, 2), PartPose.offset(0, 13, 0));
        return LayerDefinition.create(mesh, 32, 16);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(WeathervaneBlockEntity vane, State state, float partialTick, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(vane, state, partialTick, camera, breakProgress);
        // O giro em torno de y é anti-horário visto de cima, ao contrário do ângulo do vento.
        state.degrees = (float) -Math.toDegrees(vane.motion().angle(partialTick) % (2 * Math.PI));
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0, 0.5F);
        poseStack.rotateDegrees(Axis.YP, state.degrees);
        collector.submitModelPart(this.arrow, poseStack, RENDER_TYPE, state.lightCoords, OverlayTexture.NO_OVERLAY, null);
        if (state.breakProgress != null) {
            collector.order(1).submitCrumblingOverlay(this.arrow, poseStack, RENDER_TYPE, state.lightCoords, OverlayTexture.NO_OVERLAY, -1,
                    state.breakProgress);
        }
        poseStack.popPose();
    }

    static final class State extends BlockEntityRenderState {
        private float degrees;
    }
}
