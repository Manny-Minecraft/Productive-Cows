package com.productivecows.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.productivecows.Config;
import com.productivecows.ProductiveCows;
import com.productivecows.block.cooler.CoolerControllerBlock;
import com.productivecows.block.cooler.CoolerPartBlock;
import com.productivecows.multiblock.CoolerPart;
import com.productivecows.multiblock.CoolerStructure;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Build preview of the Cooler tower, toggled per player by sneak + right-clicking a Controller. Missing blocks are
 * drawn as see-through ghosts of a complete, valid tower; blocks that don't belong are outlined in red. Positions
 * already holding an allowed part are left alone, and the preview turns itself off once the tower forms.
 */
public final class CoolerPreview {
    private static final Set<BlockPos> ACTIVE = new HashSet<>();
    /** White at 45% opacity. */
    private static final int GHOST_COLOR = 0x73FFFFFF;
    private static final double MAX_DISTANCE = 64.0;

    private CoolerPreview() {}

    public static void toggle(BlockPos controller) {
        BlockPos pos = controller.immutable();
        if (!ACTIVE.remove(pos)) {
            ACTIVE.add(pos);
        }
    }

    public static void onRenderLevel(RenderLevelStageEvent.AfterTranslucentBlocks event) {
        if (ACTIVE.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) {
            ACTIVE.clear();
            return;
        }
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();

        ACTIVE.removeIf(pos -> !(level.getBlockState(pos).getBlock() instanceof CoolerControllerBlock)
                || level.getBlockState(pos).getValue(CoolerPartBlock.FORMED));
        for (BlockPos controller : ACTIVE) {
            if (controller.distToCenterSqr(camera) > MAX_DISTANCE * MAX_DISTANCE) {
                continue;
            }
            Direction facing = level.getBlockState(controller).getValue(CoolerControllerBlock.FACING);
            int maxHeight = Math.max(CoolerStructure.MIN_HEIGHT, Config.coolerMaxHeight);
            CoolerStructure.Frame frame = CoolerStructure.frame(controller, facing, maxHeight,
                    pos -> CoolerPartBlock.partOf(level.getBlockState(pos)));
            BlockPos centre = controller.relative(facing.getOpposite());
            int top = frame.bottom() + frame.height() - 1;
            for (Map.Entry<BlockPos, CoolerPart> entry : CoolerStructure.blueprint(controller, facing, frame).entrySet()) {
                BlockPos pos = entry.getKey();
                boolean cap = pos.getY() == frame.bottom() || pos.getY() == top;
                CoolerPart actual = CoolerPartBlock.partOf(level.getBlockState(pos));
                if (CoolerStructure.allowed(cap, pos.getX() - centre.getX(), pos.getZ() - centre.getZ()).contains(actual)) {
                    continue;
                }
                poseStack.pushPose();
                poseStack.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
                if (actual == CoolerPart.EMPTY) {
                    BlockState ghost = ghostOf(entry.getValue());
                    if (ghost != null) {
                        // Slightly smaller than a block, so it reads as a hologram and never z-fights
                        poseStack.translate(0.02, 0.02, 0.02);
                        poseStack.scale(0.96F, 0.96F, 0.96F);
                        drawGhost(mc, ghost, poseStack.last(), buffers.getBuffer(Sheets.translucentBlockItemSheet()));
                    }
                } else {
                    VertexConsumer lines = buffers.getBuffer(RenderTypes.lines());
                    ShapeRenderer.renderShape(poseStack, lines, Shapes.create(new AABB(-0.002, -0.002, -0.002, 1.002, 1.002, 1.002)),
                            0, 0, 0, 0xFFFF3333, 2.0F);
                }
                poseStack.popPose();
            }
        }
        buffers.endBatch(Sheets.translucentBlockItemSheet());
        buffers.endBatch(RenderTypes.lines());
    }

    private static BlockState ghostOf(CoolerPart part) {
        return switch (part) {
            case CASING -> ProductiveCows.COOLER_BLOCK.get().defaultBlockState();
            case TANK -> ProductiveCows.COOLER_TANK.get().defaultBlockState();
            case PORT -> ProductiveCows.COOLER_PORT.get().defaultBlockState();
            case STAMP -> ProductiveCows.COOLER_STAMP.get().defaultBlockState();
            default -> null;
        };
    }

    /** Draws every face of a block at full brightness with a see-through colour. */
    private static void drawGhost(Minecraft mc, BlockState state, PoseStack.Pose pose, VertexConsumer consumer) {
        QuadInstance look = new QuadInstance();
        look.setColor(GHOST_COLOR);
        look.setLightCoords(LightCoordsUtil.FULL_BRIGHT);
        look.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        List<BlockStateModelPart> parts = new ArrayList<>();
        mc.getModelManager().getBlockStateModelSet().get(state)
                .collectParts(BlockAndTintGetter.EMPTY, BlockPos.ZERO, state, RandomSource.create(42L), parts);
        for (BlockStateModelPart part : parts) {
            for (Direction side : Direction.values()) {
                part.getQuads(side).forEach(quad -> consumer.putBakedQuad(pose, quad, look));
            }
            part.getQuads(null).forEach(quad -> consumer.putBakedQuad(pose, quad, look));
        }
    }
}
