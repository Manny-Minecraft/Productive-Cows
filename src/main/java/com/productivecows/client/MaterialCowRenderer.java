package com.productivecows.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.productivecows.ProductiveCows;
import com.productivecows.data.CowDefinition;
import com.productivecows.entity.MaterialCowEntity;
import net.minecraft.client.model.AdultAndBabyModelPair;
import net.minecraft.client.model.animal.cow.CowModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;

/** A cow model with the material texture, tinted with the colour of the cow's definition. */
public class MaterialCowRenderer extends MobRenderer<MaterialCowEntity, MaterialCowRenderer.State, CowModel> {

    private static final Identifier COW_TEXTURE = Identifier.fromNamespaceAndPath(ProductiveCows.MODID, "textures/entity/material_cow.png");

    private final AdultAndBabyModelPair<CowModel> models;

    public MaterialCowRenderer(EntityRendererProvider.Context context) {
        super(context, new CowModel(context.bakeLayer(ModelLayers.COW)), 0.7F);
        this.models = new AdultAndBabyModelPair<>(this.model, new CowModel(context.bakeLayer(ModelLayers.COW_BABY)));
    }

    public static class State extends LivingEntityRenderState {
        /** Opaque ARGB tint from the cow's definition; white when it has none. */
        public int tint = 0xFFFFFFFF;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MaterialCowEntity entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        CowDefinition definition = entity.getCowDefinition();
        state.tint = 0xFF000000 | (definition != null ? definition.hexColor() : 0xFFFFFF);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        this.model = models.getModel(state.isBaby);
        super.submit(state, poseStack, collector, camera);
    }

    @Override
    protected int getModelTint(State state) {
        return state.tint;
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return COW_TEXTURE;
    }
}
