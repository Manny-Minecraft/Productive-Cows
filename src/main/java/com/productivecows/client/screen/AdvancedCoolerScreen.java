package com.productivecows.client.screen;

import com.productivecows.ProductiveCows;
import com.productivecows.block.entity.AdvancedCoolerBlockEntity;
import com.productivecows.data.CowDefinition;
import com.productivecows.menu.AdvancedCoolerMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;

public class AdvancedCoolerScreen extends AbstractContainerScreen<AdvancedCoolerMenu> {

    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(ProductiveCows.MODID, "textures/gui/advanced_cooler.png");

    public AdvancedCoolerScreen(AdvancedCoolerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 202, 166);
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 72;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
        this.renderGaugesTooltips(guiGraphics, mouseX, mouseY);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;

        // Draw main custom background texture
        guiGraphics.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight, 220, 166);

        // --- GAUGE 1: COOLABLE FLUID TANK (Left: X=8, Y=17, Width=42, Height=52) ---
        int fluidGaugeX = x + 8;
        int fluidGaugeY = y + 17;

        int fluidAmount = menu.getFluidAmount();
        int fluidMax = menu.getFluidCapacity();
        if (fluidAmount > 0 && fluidMax > 0 && menu.getBlockEntity() instanceof AdvancedCoolerBlockEntity cooler) {
            com.productivecows.transfer.MachineTank tank = cooler.getFluidTank();
            if (!tank.getFluid().isEmpty()) {
int fillHeight = Math.min(52, (fluidAmount * 52) / fluidMax);
                int fluidTopY = fluidGaugeY + 52 - fillHeight;
                // Draw colored fluid column taking the entire space
                FluidGuiRenderer.render(guiGraphics, tank.getFluid(), fluidGaugeX, fluidTopY, 42, fluidGaugeY + 52 - fluidTopY);
            }
        }

        // --- GAUGE 2: RF ENERGY STORAGE (Right: X=156, Y=17, Width=14, Height=52) ---
        int energyGaugeX = x + 156;
        int energyGaugeY = y + 17;

        int energyAmount = menu.getEnergyStored();
        int energyMax = menu.getMaxEnergyStored();
        if (energyAmount > 0 && energyMax > 0) {
            int fillHeight = Math.min(52, (energyAmount * 52) / energyMax);
            int energyTopY = energyGaugeY + 52 - fillHeight;
            // Draw energy bar overlay from the texture itself (located at 204, 1)
            guiGraphics.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, TEXTURE, energyGaugeX, energyTopY, 204, 1 + (52 - fillHeight), 14, fillHeight, 220, 166);
        }

        // --- PROGRESS HORIZONTAL BAR (X=83, Y=42, Width=39, Height=2) ---
        int progressX = x + 83;
        int progressY = y + 42;

        int progress = menu.getCookTime();
        int total = menu.getCookTimeTotal();
        if (total > 0 && progress > 0) {
            int fillWidth = Math.min(39, (progress * 39) / total);
            // Draw progress bar filling
            guiGraphics.fillGradient(progressX, progressY, progressX + fillWidth, progressY + 2, 0xFF00F0FF, 0xFF00FF88);
        }
    }



    private void renderGaugesTooltips(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;

        // Fluid tank tooltip
        int fluidX = x + 8;
        int fluidY = y + 17;
        if (mouseX >= fluidX && mouseX < fluidX + 42 && mouseY >= fluidY && mouseY < fluidY + 52) {
            List<Component> text = new ArrayList<>();
            int amount = menu.getFluidAmount();
            int max = menu.getFluidCapacity();
            if (amount > 0 && menu.getBlockEntity() instanceof AdvancedCoolerBlockEntity cooler) {
                String name = cooler.getFluidTank().getFluid().getHoverName().getString();
                text.add(Component.literal(name).withStyle(net.minecraft.ChatFormatting.AQUA));
                text.add(Component.literal(amount + " / " + max + " mB").withStyle(net.minecraft.ChatFormatting.GRAY));
            } else {
                text.add(Component.translatable("gui.productivecows.empty_tank").withStyle(net.minecraft.ChatFormatting.GRAY));
            }
            guiGraphics.setComponentTooltipForNextFrame(this.font, text, mouseX, mouseY);
            return;
        }

        // Energy storage tooltip
        int energyX = x + 156;
        int energyY = y + 17;
        if (mouseX >= energyX && mouseX < energyX + 14 && mouseY >= energyY && mouseY < energyY + 52) {
            List<Component> text = new ArrayList<>();
            int energyAmount = menu.getEnergyStored();
            int energyMax = menu.getMaxEnergyStored();
            text.add(Component.translatable("gui.productivecows.energy").withStyle(net.minecraft.ChatFormatting.RED));
            text.add(Component.literal(energyAmount + " / " + energyMax + " RF").withStyle(net.minecraft.ChatFormatting.GRAY));
            
            // If currently cooling, show the dynamic RF/t consumption rate
            int progress = menu.getCookTime();
            if (progress > 0) {
                // Computed by the block entity from the config and the upgrades, so the tooltip matches the real cost
                int currentRfCost = menu.getEnergyCostPerTick();

                text.add(Component.translatable("gui.productivecows.consuming", currentRfCost).withStyle(net.minecraft.ChatFormatting.YELLOW));
            } else {
                text.add(Component.translatable("gui.productivecows.idle").withStyle(net.minecraft.ChatFormatting.GREEN));
            }
            guiGraphics.setComponentTooltipForNextFrame(this.font, text, mouseX, mouseY);
        }
    }
}
