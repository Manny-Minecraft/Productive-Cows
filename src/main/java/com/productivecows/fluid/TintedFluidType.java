package com.productivecows.fluid;

import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidType;

import java.util.function.Consumer;

public class TintedFluidType extends FluidType {
    
    private static final Identifier WATER_OVERLAY = Identifier.withDefaultNamespace("block/water_overlay");
    private static final Identifier UNDERWATER = Identifier.withDefaultNamespace("textures/misc/underwater.png");

    private final int tintColor;
    private final Identifier stillTexture;
    private final Identifier flowingTexture;

    public TintedFluidType(Properties properties, int tintColor, Identifier stillTexture, Identifier flowingTexture) {
        super(properties);
        this.tintColor = tintColor;
        this.stillTexture = stillTexture;
        this.flowingTexture = flowingTexture;
    }

    @Override
    public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
        consumer.accept(new IClientFluidTypeExtensions() {
            @Override
            public Identifier getStillTexture() {
                return stillTexture;
            }

            @Override
            public Identifier getFlowingTexture() {
                return flowingTexture;
            }

            @Override
            public Identifier getOverlayTexture() {
                return WATER_OVERLAY;
            }

            @Override
            public Identifier getRenderOverlayTexture(net.minecraft.client.Minecraft mc) {
                return UNDERWATER;
            }

            @Override
            public int getTintColor() {
                // Opaque tint: the transparency comes from the water texture itself
                return 0xFF000000 | tintColor;
            }

            @Override
            public org.joml.Vector3f modifyFogColor(net.minecraft.client.Camera camera, float partialTick, net.minecraft.client.multiplayer.ClientLevel level,
                                                    int renderDistance, float darkenWorldAmount, org.joml.Vector3f fluidFogColor) {
                // Seen from inside, the fluid tints the fog with its own colour, like water does
                return new org.joml.Vector3f(((tintColor >> 16) & 0xFF) / 255f, ((tintColor >> 8) & 0xFF) / 255f, (tintColor & 0xFF) / 255f);
            }
        });
    }
}
