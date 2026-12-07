package com.productivecows.client;

import com.productivecows.fluid.ModFluids;
import com.productivecows.fluid.TintedFluidType;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import org.joml.Vector4f;

/** Client look of the mod's fluids: water textures tinted with the cow's colour, and fog of the same colour. */
public final class TintedFluidClient {
    private static final Identifier WATER_OVERLAY = Identifier.withDefaultNamespace("block/water_overlay");
    private static final Identifier UNDERWATER = Identifier.withDefaultNamespace("textures/misc/underwater.png");

    private TintedFluidClient() {}

    /** Textures and tint, used in the world, in buckets and by {@link #sprite}. The layer follows the textures. */
    public static void registerModels(RegisterFluidModelsEvent event) {
        for (ModFluids.RegisteredFluid fluid : ModFluids.ALL_FLUIDS) {
            if (fluid.type().get() instanceof TintedFluidType type) {
                // Opaque tint: the transparency comes from the water texture itself
                int tint = 0xFF000000 | type.tintColor();
                event.register(new FluidModel.Unbaked(new Material(type.stillTexture()), new Material(type.flowingTexture()),
                        new Material(WATER_OVERLAY), (net.neoforged.neoforge.client.fluid.FluidTintSource) state -> tint),
                        fluid.source().get(), fluid.flowing().get());
            }
        }
    }

    /** What the player sees from inside the fluid. */
    public static void registerExtensions(RegisterClientExtensionsEvent event) {
        for (ModFluids.RegisteredFluid fluid : ModFluids.ALL_FLUIDS) {
            if (fluid.type().get() instanceof TintedFluidType type) {
                event.registerFluidType(extensions(type.tintColor()), type);
            }
        }
    }

    private static IClientFluidTypeExtensions extensions(int tint) {
        return new IClientFluidTypeExtensions() {
            @Override
            public Identifier getRenderOverlayTexture(Minecraft mc) {
                return UNDERWATER;
            }

            @Override
            public void modifyFogColor(Camera camera, float partialTick, ClientLevel level, int renderDistance,
                                       float darkenWorldAmount, Vector4f fluidFogColor) {
                // The fluid tints the fog with its own colour, like water does
                fluidFogColor.set(((tint >> 16) & 0xFF) / 255f, ((tint >> 8) & 0xFF) / 255f, (tint & 0xFF) / 255f, fluidFogColor.w);
            }
        };
    }

    private static FluidModel model(FluidStack stack) {
        return Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(stack.getFluid().defaultFluidState());
    }

    /** The still texture of any fluid, for gauges and machine tanks. */
    public static TextureAtlasSprite sprite(FluidStack stack) {
        return model(stack).stillMaterial().sprite();
    }

    /** The ARGB tint of any fluid, white when it has none. */
    public static int tint(FluidStack stack) {
        var source = model(stack).fluidTintSource();
        return source == null ? 0xFFFFFFFF : source.colorAsStack(stack);
    }
}
