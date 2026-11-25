package com.productivecows.client;

import com.productivecows.ProductiveCows;
import com.productivecows.client.screen.CowCageScreen;
import com.productivecows.client.screen.LiquidCoolerScreen;
import com.productivecows.fluid.ModFluids;
import com.productivecows.network.ClientCowData;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = ProductiveCows.MODID, value = Dist.CLIENT)
public class ClientModBusEvents {

    // Registered on the game bus from the mod constructor: forget the previous server's cows when leaving it
    public static void onLoggingOut(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        ClientCowData.clear();
    }

    @SubscribeEvent
    public static void onClientSetup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (ModFluids.RegisteredFluid fluid : ModFluids.ALL_FLUIDS) {
                net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(fluid.source().get(), net.minecraft.client.renderer.chunk.ChunkSectionLayer.TRANSLUCENT);
                net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(fluid.flowing().get(), net.minecraft.client.renderer.chunk.ChunkSectionLayer.TRANSLUCENT);
            }
        });
    }

    @SubscribeEvent
    public static void registerClientExtensions(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        TintedFluidClient.register(event);
    }

    @SubscribeEvent
    public static void registerSpecialModels(net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent event) {
        event.register(com.productivecows.client.renderer.CapturedCowItemRenderer.ID, com.productivecows.client.renderer.CapturedCowItemRenderer.Unbaked.MAP_CODEC);
    }

    @SubscribeEvent
    public static void registerItemTints(RegisterColorHandlersEvent.ItemTintSources event) {
        event.register(CowColorTint.ID, CowColorTint.MAP_CODEC);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ProductiveCows.MATERIAL_COW.get(), MaterialCowRenderer::new);
        event.registerBlockEntityRenderer(ProductiveCows.COW_CAGE_BE.get(), com.productivecows.client.renderer.CowCageBlockEntityRenderer::new);
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(com.productivecows.ProductiveCows.COW_CAGE_MENU.get(), com.productivecows.client.screen.CowCageScreen::new);
        event.register(com.productivecows.ProductiveCows.LIQUID_COOLER_MENU.get(), com.productivecows.client.screen.LiquidCoolerScreen::new);
        event.register(com.productivecows.ProductiveCows.BREEDING_CAGE_MENU.get(), com.productivecows.client.screen.BreedingCageScreen::new);
        event.register(com.productivecows.ProductiveCows.MILK_GENERATOR_MENU.get(), com.productivecows.client.screen.MilkGeneratorScreen::new);
        event.register(com.productivecows.ProductiveCows.ADVANCED_COOLER_MENU.get(), com.productivecows.client.screen.AdvancedCoolerScreen::new);
        event.register(com.productivecows.ProductiveCows.COOLER_CONTROLLER_MENU.get(), com.productivecows.client.screen.CoolerControllerScreen::new);
    }
}
