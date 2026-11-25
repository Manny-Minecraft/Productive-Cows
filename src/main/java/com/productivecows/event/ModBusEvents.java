package com.productivecows.event;

import com.productivecows.ProductiveCows;
import com.productivecows.entity.MaterialCowEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

public class ModBusEvents {

    @SubscribeEvent
    public static void registerAttributes(final EntityAttributeCreationEvent event) {
        // Register attributes (health, movement, speed) for our material cow entity
        event.put(ProductiveCows.MATERIAL_COW.get(), MaterialCowEntity.createAttributes().build());
    }

    @SubscribeEvent
    public static void registerCapabilities(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                ProductiveCows.CREATIVE_ENERGY_BE.get(),
                (be, side) -> be.getEnergyStorageCapability()
        );

        // Cooler Ports forward their Controller's handlers, depending on their mode
        event.registerBlockEntity(
                net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK,
                ProductiveCows.COOLER_PORT_BE.get(),
                (be, side) -> be.getFluidHandlerCapability()
        );
        event.registerBlockEntity(
                net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                ProductiveCows.COOLER_PORT_BE.get(),
                (be, side) -> be.getEnergyStorageCapability()
        );
        event.registerBlockEntity(
                net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                ProductiveCows.COOLER_PORT_BE.get(),
                (be, side) -> be.getItemHandlerCapability()
        );

        event.registerBlockEntity(
                net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                ProductiveCows.COW_CAGE_BE.get(),
                (be, side) -> be.getItemHandlerCapability()
        );
        event.registerBlockEntity(
                net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK,
                ProductiveCows.COW_CAGE_BE.get(),
                (be, side) -> be.getFluidHandlerCapability()
        );

        event.registerBlockEntity(
                net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                ProductiveCows.BREEDING_CAGE_BE.get(),
                (be, side) -> be.getItemHandlerCapability()
        );

        event.registerBlockEntity(
                net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                ProductiveCows.LIQUID_COOLER_BE.get(),
                (be, side) -> be.getItemHandlerCapability()
        );
        event.registerBlockEntity(
                net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK,
                ProductiveCows.LIQUID_COOLER_BE.get(),
                (be, side) -> be.getFluidHandlerCapability()
        );

        event.registerBlockEntity(
                net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                ProductiveCows.MILK_GENERATOR_BE.get(),
                (be, side) -> be.getItemHandlerCapability()
        );
        event.registerBlockEntity(
                net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK,
                ProductiveCows.MILK_GENERATOR_BE.get(),
                (be, side) -> be.getFluidHandlerCapability()
        );
        event.registerBlockEntity(
                net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                ProductiveCows.MILK_GENERATOR_BE.get(),
                (be, side) -> be.getEnergyStorageCapability()
        );

        event.registerBlockEntity(
                net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                ProductiveCows.ADVANCED_COOLER_BE.get(),
                (be, side) -> be.getItemHandlerCapability()
        );
        event.registerBlockEntity(
                net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK,
                ProductiveCows.ADVANCED_COOLER_BE.get(),
                (be, side) -> be.getFluidHandlerCapability()
        );
        event.registerBlockEntity(
                net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                ProductiveCows.ADVANCED_COOLER_BE.get(),
                (be, side) -> be.getEnergyStorageCapability()
        );
    }
}
