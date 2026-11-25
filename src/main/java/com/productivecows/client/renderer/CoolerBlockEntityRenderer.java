package com.productivecows.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;
import com.productivecows.transfer.MachineTank;
import org.joml.Matrix4f;
import com.productivecows.block.entity.AdvancedCoolerBlockEntity;
import com.productivecows.block.entity.LiquidCoolerBlockEntity;

/** Draws the fluid inside the Basic and Advanced Coolers, as tall as the tank is full. */
public class CoolerBlockEntityRenderer<T extends BlockEntity> implements BlockEntityRenderer<T, CoolerBlockEntityRenderer.State> {

    public CoolerBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    public static class State extends net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState {
        @org.jetbrains.annotations.Nullable
        TextureAtlasSprite sprite;
        float r, g, b, a;
        float minX, minY, minZ, maxX, maxY, maxZ;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T blockEntity, State state, float partialTick, net.minecraft.world.phys.Vec3 cameraPosition,
                                   @org.jetbrains.annotations.Nullable net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTick, cameraPosition, breakProgress);
        state.sprite = null;
        MachineTank tank = null;
        if (blockEntity instanceof AdvancedCoolerBlockEntity adv) {
            tank = adv.getFluidTank();
        } else if (blockEntity instanceof LiquidCoolerBlockEntity liq) {
            tank = liq.getFluidTank();
        }

        if (tank == null || tank.isEmpty()) return;

        FluidStack fluidStack = tank.getFluid();
        int amount = fluidStack.getAmount();
        int capacity = tank.getCapacity();
        if (amount <= 0) return;

        IClientFluidTypeExtensions fluidExt = IClientFluidTypeExtensions.of(fluidStack.getFluid());
        Identifier stillTexture = fluidExt.getStillTexture(fluidStack);
        if (stillTexture == null) return;

        state.sprite = net.minecraft.client.Minecraft.getInstance().getAtlasManager()
                .getAtlasOrThrow(net.minecraft.data.AtlasIds.BLOCKS).getSprite(stillTexture);

        int color = fluidExt.getTintColor(fluidStack);
        state.r = ((color >> 16) & 0xFF) / 255f;
        state.g = ((color >> 8) & 0xFF) / 255f;
        state.b = (color & 0xFF) / 255f;
        state.a = ((color >> 24) & 0xFF) / 255f;
        if (state.a == 0f) state.a = 1f;

        float maxH;
        if (blockEntity instanceof AdvancedCoolerBlockEntity) {
            state.minX = 4f / 16f;
            state.minZ = 4f / 16f;
            state.maxX = 12f / 16f;
            state.maxZ = 12f / 16f;
            state.minY = 1f / 16f;
            maxH = 12f / 16f;
        } else {
            // Liquid Cooler: Pos: 1 2 1, Size: 14 11 14
            state.minX = 1f / 16f;
            state.minZ = 1f / 16f;
            state.maxX = 15f / 16f;
            state.maxZ = 15f / 16f;
            state.minY = 2f / 16f;
            maxH = 11f / 16f;
        }
        state.maxY = state.minY + maxH * amount / capacity;
    }

    @Override
    public void submit(State s, PoseStack poseStack, net.minecraft.client.renderer.SubmitNodeCollector collector,
                       net.minecraft.client.renderer.state.CameraRenderState camera) {
        if (s.sprite == null) return;
        int light = s.lightCoords;
        collector.submitCustomGeometry(poseStack, net.minecraft.client.renderer.Sheets.translucentBlockItemSheet(), (pose, builder) -> {
            for (Direction dir : Direction.values()) {
                buildQuad(builder, pose, s.minX, s.minY, s.minZ, s.maxX, s.maxY, s.maxZ, s.sprite, s.r, s.g, s.b, s.a, light, dir);
            }
        });
    }

    private void buildQuad(VertexConsumer builder, PoseStack.Pose pose, float x1, float y1, float z1, float x2, float y2, float z2,
                           TextureAtlasSprite sprite, float r, float g, float b, float a,
                           int packedLight, Direction dir) {
        float u1, u2, v1, v2;
        float u0 = sprite.getU0();
        float uDiff = sprite.getU1() - u0;
        float v0 = sprite.getV0();
        float vDiff = sprite.getV1() - v0;

        if (dir == Direction.UP || dir == Direction.DOWN) {
            u1 = u0 + uDiff * x1; u2 = u0 + uDiff * x2;
            v1 = v0 + vDiff * z1; v2 = v0 + vDiff * z2;
        } else if (dir == Direction.NORTH || dir == Direction.SOUTH) {
            u1 = u0 + uDiff * x1; u2 = u0 + uDiff * x2;
            v1 = v0 + vDiff * (1f - y2); v2 = v0 + vDiff * (1f - y1);
        } else {
            u1 = u0 + uDiff * z1; u2 = u0 + uDiff * z2;
            v1 = v0 + vDiff * (1f - y2); v2 = v0 + vDiff * (1f - y1);
        }

        switch (dir) {
            case UP:
                addVertex(builder, pose, x1, y2, z2, u1, v2, r, g, b, a, packedLight, 0, 1, 0);
                addVertex(builder, pose, x2, y2, z2, u2, v2, r, g, b, a, packedLight, 0, 1, 0);
                addVertex(builder, pose, x2, y2, z1, u2, v1, r, g, b, a, packedLight, 0, 1, 0);
                addVertex(builder, pose, x1, y2, z1, u1, v1, r, g, b, a, packedLight, 0, 1, 0);
                break;
            case DOWN:
                addVertex(builder, pose, x1, y1, z1, u1, v1, r, g, b, a, packedLight, 0, -1, 0);
                addVertex(builder, pose, x2, y1, z1, u2, v1, r, g, b, a, packedLight, 0, -1, 0);
                addVertex(builder, pose, x2, y1, z2, u2, v2, r, g, b, a, packedLight, 0, -1, 0);
                addVertex(builder, pose, x1, y1, z2, u1, v2, r, g, b, a, packedLight, 0, -1, 0);
                break;
            case NORTH:
                addVertex(builder, pose, x1, y2, z1, u2, v1, r, g, b, a, packedLight, 0, 0, -1);
                addVertex(builder, pose, x2, y2, z1, u1, v1, r, g, b, a, packedLight, 0, 0, -1);
                addVertex(builder, pose, x2, y1, z1, u1, v2, r, g, b, a, packedLight, 0, 0, -1);
                addVertex(builder, pose, x1, y1, z1, u2, v2, r, g, b, a, packedLight, 0, 0, -1);
                break;
            case SOUTH:
                addVertex(builder, pose, x2, y2, z2, u2, v1, r, g, b, a, packedLight, 0, 0, 1);
                addVertex(builder, pose, x1, y2, z2, u1, v1, r, g, b, a, packedLight, 0, 0, 1);
                addVertex(builder, pose, x1, y1, z2, u1, v2, r, g, b, a, packedLight, 0, 0, 1);
                addVertex(builder, pose, x2, y1, z2, u2, v2, r, g, b, a, packedLight, 0, 0, 1);
                break;
            case WEST:
                addVertex(builder, pose, x1, y2, z2, u2, v1, r, g, b, a, packedLight, -1, 0, 0);
                addVertex(builder, pose, x1, y2, z1, u1, v1, r, g, b, a, packedLight, -1, 0, 0);
                addVertex(builder, pose, x1, y1, z1, u1, v2, r, g, b, a, packedLight, -1, 0, 0);
                addVertex(builder, pose, x1, y1, z2, u2, v2, r, g, b, a, packedLight, -1, 0, 0);
                break;
            case EAST:
                addVertex(builder, pose, x2, y2, z1, u2, v1, r, g, b, a, packedLight, 1, 0, 0);
                addVertex(builder, pose, x2, y2, z2, u1, v1, r, g, b, a, packedLight, 1, 0, 0);
                addVertex(builder, pose, x2, y1, z2, u1, v2, r, g, b, a, packedLight, 1, 0, 0);
                addVertex(builder, pose, x2, y1, z1, u2, v2, r, g, b, a, packedLight, 1, 0, 0);
                break;
        }
    }

    private void addVertex(VertexConsumer builder, PoseStack.Pose pose, float x, float y, float z, float u, float v, float r, float g, float b, float a, int packedLight, float nx, float ny, float nz) {
        builder.addVertex(pose, x, y, z).setColor(r, g, b, a).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(pose, nx, ny, nz);
    }
}
