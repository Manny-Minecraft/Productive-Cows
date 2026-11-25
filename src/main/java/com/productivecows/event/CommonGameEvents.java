package com.productivecows.event;

import com.productivecows.data.CowDefinition;
import com.productivecows.data.MaterialCowDataLoader;
import com.productivecows.network.SyncCowDefinitionsPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;

@EventBusSubscriber(modid = "productivecows")
public class CommonGameEvents {

    @SubscribeEvent
    public static void onAddReloadListeners(net.neoforged.neoforge.event.AddServerReloadListenersEvent event) {
        // Register our custom JSON reload listener to the server's resource reload listener list
        event.addListener(Identifier.fromNamespaceAndPath(com.productivecows.ProductiveCows.MODID, "cow_definitions"), new MaterialCowDataLoader());
    }

    @SubscribeEvent
    public static void onDatapackSync(net.neoforged.neoforge.event.OnDatapackSyncEvent event) {
        var definitions = new ArrayList<>(MaterialCowDataLoader.getDefinitions().values());
        var payload = new SyncCowDefinitionsPayload(definitions);
        
        if (event.getPlayer() != null) {
            PacketDistributor.sendToPlayer(event.getPlayer(), payload);
        } else {
            for (ServerPlayer player : event.getPlayerList().getPlayers()) {
                PacketDistributor.sendToPlayer(player, payload);
            }
        }
    }

    @SubscribeEvent
    public static void onEntityInteract(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        net.minecraft.world.entity.player.Player player = event.getEntity();
        net.minecraft.world.InteractionHand hand = event.getHand();
        net.minecraft.world.item.ItemStack itemstack = player.getItemInHand(hand);
        net.minecraft.world.entity.Entity target = event.getTarget();

        // Plain cows only: not mooshrooms, material cows or other mods' Cow subclasses
        if (target.getType() == net.minecraft.world.entity.EntityType.COW && target instanceof net.minecraft.world.entity.animal.cow.Cow vanillaCow) {
            String targetDef = null;
            boolean isBucket = false;

            if (itemstack.is(net.minecraft.world.item.Items.WATER_BUCKET)) {
                targetDef = "water";
                isBucket = true;
            } else if (itemstack.is(net.minecraft.world.item.Items.LAVA_BUCKET)) {
                targetDef = "lava";
                isBucket = true;
            } else if (itemstack.is(net.minecraft.world.item.Items.CLAY) || itemstack.is(net.minecraft.world.item.Items.CLAY_BALL)) {
                targetDef = "clay";
            } else if (itemstack.is(net.minecraft.world.item.Items.STONE) || itemstack.is(net.minecraft.world.item.Items.COBBLESTONE)) {
                targetDef = "stone";
            }

            if (targetDef != null) {
                net.minecraft.world.level.Level level = event.getLevel();
                if (!level.isClientSide() && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                    com.productivecows.entity.MaterialCowEntity materialCow = com.productivecows.ProductiveCows.MATERIAL_COW.get().create(serverLevel, net.minecraft.world.entity.EntitySpawnReason.CONVERSION);
                    if (materialCow != null) {
                        materialCow.snapTo(vanillaCow.getX(), vanillaCow.getY(), vanillaCow.getZ(), vanillaCow.getYRot(), vanillaCow.getXRot());
                        materialCow.setAge(vanillaCow.getAge());
                        materialCow.setCowDefinitionId(Identifier.fromNamespaceAndPath(com.productivecows.ProductiveCows.MODID, targetDef));
                        
                        if (vanillaCow.hasCustomName()) {
                            materialCow.setCustomName(vanillaCow.getCustomName());
                            materialCow.setCustomNameVisible(vanillaCow.isCustomNameVisible());
                        }

                        // Consume item
                        if (!player.isCreative()) {
                            if (isBucket) {
                                net.minecraft.world.item.ItemStack emptyBucket = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BUCKET);
                                net.minecraft.world.item.ItemStack remaining = net.minecraft.world.item.ItemUtils.createFilledResult(itemstack, player, emptyBucket);
                                player.setItemInHand(hand, remaining);
                            } else {
                                itemstack.shrink(1);
                            }
                        }

                        serverLevel.addFreshEntity(materialCow);
                        vanillaCow.discard();

                        // Particles & Sound
                        serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                                materialCow.getX(), materialCow.getY() + 0.5D, materialCow.getZ(), 20, 0.5D, 0.5D, 0.5D, 1.0D);
                        serverLevel.playSound(null, materialCow.getX(), materialCow.getY(), materialCow.getZ(),
                                net.minecraft.sounds.SoundEvents.ZOMBIE_VILLAGER_CONVERTED, net.minecraft.sounds.SoundSource.NEUTRAL, 1.0F, 1.0F);
                    }
                }
                event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
        }
    }
}
