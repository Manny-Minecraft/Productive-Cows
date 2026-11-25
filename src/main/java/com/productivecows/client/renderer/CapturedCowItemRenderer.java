package com.productivecows.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.serialization.MapCodec;
import com.productivecows.ProductiveCows;
import com.productivecows.data.CowDefinition;
import com.productivecows.item.CapturedCowItem;
import com.productivecows.item.CowEntityData;
import com.productivecows.network.ClientCowData;
import net.minecraft.client.model.animal.cow.CowModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/**
 * Draws the cow inside a Captured Cow item as a small 3D cow: a material cow with its definition's colour, or a
 * plain cow. Empty or unknown items draw nothing. Registered as the special model "productivecows:captured_cow".
 */
public class CapturedCowItemRenderer implements SpecialModelRenderer<CapturedCowItemRenderer.Cow> {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(ProductiveCows.MODID, "captured_cow");

    private static final Identifier MATERIAL_TEXTURE = Identifier.fromNamespaceAndPath(ProductiveCows.MODID, "textures/entity/material_cow.png");
    private static final Identifier VANILLA_TEXTURE = Identifier.withDefaultNamespace("textures/entity/cow/temperate_cow.png");
    private static final float SCALE = 0.55F;

    /** What to draw: texture, ARGB tint and whether it is a calf. */
    public record Cow(Identifier texture, int tint, boolean baby) {}

    private final CowModel adult;
    private final CowModel baby;
    private final LivingEntityRenderState pose = new LivingEntityRenderState();

    public CapturedCowItemRenderer(CowModel adult, CowModel baby) {
        this.adult = adult;
        this.baby = baby;
    }

    @Override
    @Nullable
    public Cow extractArgument(ItemStack stack) {
        if (!CowEntityData.has(stack)) {
            return null;
        }
        CompoundTag tag = CowEntityData.read(stack);
        boolean calf = CapturedCowItem.isCalf(stack);
        if (CowEntityData.type(stack) == EntityType.COW) {
            return new Cow(VANILLA_TEXTURE, 0xFFFFFFFF, calf);
        }
        Identifier defId = Identifier.tryParse(tag.getStringOr("CowDefinitionId", ""));
        CowDefinition def = defId == null ? null : ClientCowData.getDefinition(defId);
        return def == null ? null : new Cow(MATERIAL_TEXTURE, 0xFF000000 | def.hexColor(), calf);
    }

    @Override
    public void submit(@Nullable Cow cow, ItemDisplayContext context, PoseStack poseStack, SubmitNodeCollector collector,
                       int packedLight, int packedOverlay, boolean hasFoil, int outlineColor) {
        if (cow == null) {
            return;
        }
        CowModel model = cow.baby() ? baby : adult;
        poseStack.pushPose();
        position(poseStack, context);
        model.setupAnim(pose);
        collector.submitModel(model, pose, poseStack, RenderTypes.entityCutoutNoCull(cow.texture()), packedLight, packedOverlay,
                cow.tint(), null, outlineColor, null);
        poseStack.popPose();
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        PoseStack poseStack = new PoseStack();
        position(poseStack, ItemDisplayContext.GUI);
        adult.setupAnim(pose);
        adult.root().getExtentsForGui(poseStack, output);
    }

    /** Same placement the cow had as a 1.21.1 item, then the flip every entity model needs. */
    private static void position(PoseStack poseStack, ItemDisplayContext context) {
        poseStack.translate(0.5F, 0.0F, 0.5F);
        if (context == ItemDisplayContext.GUI) {
            poseStack.translate(0.0F, 0.05F, 0.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(15F));
            poseStack.mulPose(Axis.YP.rotationDegrees(315F));
        } else if (context == ItemDisplayContext.GROUND) {
            poseStack.translate(0.0F, 0.2F, 0.0F);
        } else if (context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND || context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND) {
            poseStack.mulPose(Axis.YP.rotationDegrees(180F));
        }
        poseStack.scale(SCALE, SCALE, SCALE);
        // As LivingEntityRenderer does: face the viewer, models are built upside down
        poseStack.mulPose(Axis.YP.rotationDegrees(180F));
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
    }

    public record Unbaked() implements SpecialModelRenderer.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(new Unbaked());

        @Override
        public SpecialModelRenderer<?> bake(SpecialModelRenderer.BakingContext context) {
            return new CapturedCowItemRenderer(new CowModel(context.entityModelSet().bakeLayer(ModelLayers.COW)),
                    new CowModel(context.entityModelSet().bakeLayer(ModelLayers.COW_BABY)));
        }

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }
    }
}
