package com.productivecows.fluid;

import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.fluids.FluidType;

/**
 * A fluid drawn like water, tinted with the cow's colour. The client side (textures, tint, fog) is registered
 * by {@code client.TintedFluidClient}, which reads these values.
 */
public class TintedFluidType extends FluidType {

    private final int tintColor;
    private final Identifier stillTexture;
    private final Identifier flowingTexture;

    public TintedFluidType(Properties properties, int tintColor, Identifier stillTexture, Identifier flowingTexture) {
        super(properties);
        this.tintColor = tintColor;
        this.stillTexture = stillTexture;
        this.flowingTexture = flowingTexture;
    }

    /** RGB, without alpha. */
    public int tintColor() {
        return tintColor;
    }

    public Identifier stillTexture() {
        return stillTexture;
    }

    public Identifier flowingTexture() {
        return flowingTexture;
    }
}
