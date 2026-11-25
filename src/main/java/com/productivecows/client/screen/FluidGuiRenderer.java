package com.productivecows.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/** Draws a fluid in a GUI gauge with its animated still texture, tinted and tiled from the bottom up. */
public final class FluidGuiRenderer {
    private FluidGuiRenderer() {}

    public static void render(GuiGraphics graphics, FluidStack stack, int x, int y, int width, int height) {
        if (stack.isEmpty() || width <= 0 || height <= 0) {
            return;
        }
        IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(stack.getFluid());
        TextureAtlasSprite sprite = Minecraft.getInstance().getAtlasManager()
                .getAtlasOrThrow(AtlasIds.BLOCKS).getSprite(ext.getStillTexture(stack));
        int color = ext.getTintColor(stack);

        // Whole 16x16 tiles from the bottom up, cut to the gauge
        graphics.enableScissor(x, y, x + width, y + height);
        for (int ty = 0; ty < height; ty += 16) {
            for (int tx = 0; tx < width; tx += 16) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x + tx, y + height - ty - 16, 16, 16, color);
            }
        }
        graphics.disableScissor();
    }
}
