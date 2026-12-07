package com.productivecows.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.productivecows.ProductiveCows;
import com.productivecows.block.entity.CowCageBlockEntity;
import com.productivecows.data.CowDefinition;
import com.productivecows.entity.MaterialCowEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Shows the caged cow, small and slowly turning, like a mob in a spawner. */
public class CowCageBlockEntityRenderer implements BlockEntityRenderer<CowCageBlockEntity, CowCageBlockEntityRenderer.State> {
    private final EntityRenderDispatcher entityRenderer;
    private MaterialCowEntity cachedCow;

    public CowCageBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.entityRenderer = context.entityRenderer();
    }

    public static class State extends BlockEntityRenderState {
        @Nullable
        public EntityRenderState cow;
        public float spin;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CowCageBlockEntity blockEntity, State state, float partialTick, Vec3 cameraPosition,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTick, cameraPosition, breakProgress);
        state.cow = null;
        CowDefinition def = blockEntity.getCowDefinitionFromEgg();
        if (def == null || blockEntity.getLevel() == null) {
            return;
        }
        if (cachedCow == null || cachedCow.level() != blockEntity.getLevel()) {
            cachedCow = new MaterialCowEntity(ProductiveCows.MATERIAL_COW.get(), blockEntity.getLevel());
        }
        cachedCow.setCowDefinitionId(def.id());
        state.cow = entityRenderer.extractEntity(cachedCow, partialTick);
        state.cow.lightCoords = state.lightCoords;
        // No name tag inside the cage
        state.cow.nameTag = null;
        state.spin = (blockEntity.getLevel().getGameTime() + partialTick) * 1.5F;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.cow == null) {
            return;
        }
        poseStack.pushPose();
        // Centre of the block, slightly up, turning, scaled down to fit in the cage
        poseStack.translate(0.5D, 0.25D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(state.spin));
        poseStack.scale(0.4F, 0.4F, 0.4F);
        entityRenderer.submit(state.cow, camera, 0.0, 0.0, 0.0, poseStack, collector);
        poseStack.popPose();
    }
}
