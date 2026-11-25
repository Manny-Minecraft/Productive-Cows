package com.productivecows.client;

import com.productivecows.fluid.ModFluids;
import com.productivecows.fluid.TintedFluidType;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.joml.Vector4f;

/** Client look of the mod's fluids: water textures tinted with the cow's colour, and fog of the same colour. */
public final class TintedFluidClient {
    private static final Identifier WATER_OVERLAY = Identifier.withDefaultNamespace("block/water_overlay");
    private static final Identifier UNDERWATER = Identifier.withDefaultNamespace("textures/misc/underwater.png");

    private TintedFluidClient() {}

    public static void register(RegisterClientExtensionsEvent event) {
        for (ModFluids.RegisteredFluid fluid : ModFluids.ALL_FLUIDS) {
            if (fluid.type().get() instanceof TintedFluidType type) {
                event.registerFluidType(extensions(type), type);
            }
        }
    }

    private static IClientFluidTypeExtensions extensions(TintedFluidType type) {
        int tint = type.tintColor();
        return new IClientFluidTypeExtensions() {
            @Override
            public Identifier getStillTexture() {
                return type.stillTexture();
            }

            @Override
            public Identifier getFlowingTexture() {
                return type.flowingTexture();
            }

            @Override
            public Identifier getOverlayTexture() {
                return WATER_OVERLAY;
            }

            @Override
            public Identifier getRenderOverlayTexture(Minecraft mc) {
                return UNDERWATER;
            }

            @Override
            public int getTintColor() {
                // Opaque tint: the transparency comes from the water texture itself
                return 0xFF000000 | tint;
            }

            @Override
            public Vector4f modifyFogColor(Camera camera, float partialTick, ClientLevel level, int renderDistance,
                                           float darkenWorldAmount, Vector4f fluidFogColor) {
                // Seen from inside, the fluid tints the fog with its own colour, like water does
                return new Vector4f(((tint >> 16) & 0xFF) / 255f, ((tint >> 8) & 0xFF) / 255f, (tint & 0xFF) / 255f, fluidFogColor.w);
            }
        };
    }
}
