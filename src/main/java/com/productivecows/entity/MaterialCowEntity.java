package com.productivecows.entity;

import com.productivecows.ProductiveCows;
import com.productivecows.data.CowDefinition;
import com.productivecows.data.MaterialCowDataLoader;
import com.productivecows.network.ClientCowData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import javax.annotation.Nullable;
import java.util.ArrayList;

public class MaterialCowEntity extends Cow {

    private static final EntityDataAccessor<String> COW_DEFINITION_ID = SynchedEntityData.defineId(MaterialCowEntity.class, EntityDataSerializers.STRING);

    // Server-only: the client never reads it (Jade gets it from server data), so it is not synced entity data
    private int milkingCooldown;
    /** Yield, Metabolism and Fertility; saved with the cow and carried by the Cow Stick. */
    private com.productivecows.genetics.CowStats stats = com.productivecows.genetics.CowStats.BASE;

    public com.productivecows.genetics.CowStats getStats() {
        return stats;
    }

    public void setStats(com.productivecows.genetics.CowStats stats) {
        this.stats = stats;
    }

    /** The 20-minute bucket cooldown, shortened by Metabolism. */
    private int bucketCooldown() {
        return (int) Math.round(24000 / com.productivecows.genetics.CowStatsNbt.metabolismMultiplier(stats));
    }

    public MaterialCowEntity(EntityType<? extends Cow> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Cow.createAttributes();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(COW_DEFINITION_ID, "");
    }

    public void setCowDefinitionId(Identifier id) {
        this.entityData.set(COW_DEFINITION_ID, id == null ? "" : id.toString());
    }

    @Nullable
    public Identifier getCowDefinitionId() {
        String idStr = this.entityData.get(COW_DEFINITION_ID);
        if (idStr.isEmpty()) {
            return null;
        }
        return Identifier.tryParse(idStr);
    }

    @Nullable
    public CowDefinition getCowDefinition() {
        Identifier id = getCowDefinitionId();
        if (id == null) {
            return null;
        }
        return this.level().isClientSide() ? ClientCowData.getDefinition(id) : MaterialCowDataLoader.getDefinition(id);
    }

    public int getMilkingCooldown() {
        return this.milkingCooldown;
    }

    public void setMilkingCooldown(int ticks) {
        this.milkingCooldown = Math.max(0, ticks);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide()) {
            int cooldown = this.getMilkingCooldown();
            if (cooldown > 0) {
                this.setMilkingCooldown(cooldown - 1);
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        Identifier id = getCowDefinitionId();
        output.putString("CowDefinitionId", id == null ? "" : id.toString());
        output.putInt("MilkingCooldown", this.getMilkingCooldown());
        com.productivecows.genetics.CowStatsNbt.write(output, stats);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        String idStr = input.getStringOr("CowDefinitionId", "");
        if (!idStr.isEmpty()) {
            setCowDefinitionId(MaterialCowDataLoader.resolveId(Identifier.tryParse(idStr)));
        }
        input.getInt("MilkingCooldown").ifPresent(this::setMilkingCooldown);
        // Also reached by spawn eggs and captured cows, whose ENTITY_DATA is loaded into the new cow
        stats = com.productivecows.genetics.CowStatsNbt.read(input);
    }

    @Override
    public Component getName() {
        CowDefinition definition = getCowDefinition();
        if (definition != null) {
            return Component.literal(definition.name());
        }
        return super.getName();
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason spawnType, @Nullable SpawnGroupData spawnGroupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
        
        // Only assign a random definition if none has been set yet (e.g. from NBT summon commands or breeding)
        if (this.getCowDefinitionId() == null) {
            var definitions = MaterialCowDataLoader.getDefinitions().values();
            if (!definitions.isEmpty()) {
                var list = new ArrayList<>(definitions);
                var randomDef = list.get(this.getRandom().nextInt(list.size()));
                this.setCowDefinitionId(randomDef.id());
            }
        }

        // Set milking cooldown to 24,000 ticks (20 minutes) if spawned from a spawn egg to prevent infinite milking exploits
        if (spawnType == EntitySpawnReason.SPAWN_ITEM_USE) {
            this.setMilkingCooldown(bucketCooldown());
        }
        
        return data;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack itemstack = player.getItemInHand(hand);

        // Milking logic with empty bucket; feedback goes to the action bar, not the chat
        if (itemstack.is(Items.BUCKET) && !this.isBaby()) {
            if (!this.level().isClientSide()) {
                CowDefinition definition = getCowDefinition();
                if (definition != null) {
                    if (this.getMilkingCooldown() <= 0) {
                        Identifier fluidId = definition.fluidId();
                        Fluid fluid = BuiltInRegistries.FLUID.getValue(fluidId);
                        
                        if (fluid != null && fluid != Fluids.EMPTY) {
                            Item bucketItem = fluid.getBucket();
                            if (bucketItem != Items.AIR) {
                                // Play milking sound
                                player.playSound(SoundEvents.COW_MILK, 1.0F, 1.0F);

                                // Replace empty bucket with filled fluid bucket
                                ItemStack filledBucket = new ItemStack(bucketItem);
                                ItemStack remaining = ItemUtils.createFilledResult(itemstack, player, filledBucket);
                                player.setItemInHand(hand, remaining);

                                // Set milking cooldown to 24,000 ticks (20 minutes)
                                this.setMilkingCooldown(bucketCooldown());
                                return InteractionResult.SUCCESS;
                            } else {
                                player.displayClientMessage(Component.translatable("message.productivecows.cow.no_bucket", fluidId.toString()), true);
                            }
                        } else {
                            player.displayClientMessage(Component.translatable("message.productivecows.cow.unknown_fluid", fluidId.toString()), true);
                        }
                    } else {
                        int remainingSeconds = this.getMilkingCooldown() / 20;
                        player.displayClientMessage(Component.translatable("message.productivecows.cow.not_ready", remainingSeconds), true);
                    }
                } else {
                    player.displayClientMessage(Component.translatable("message.productivecows.cow.no_definition"), true);
                }
            }
            return InteractionResult.SUCCESS;
        }

        return super.mobInteract(player, hand);
    }

    @Override
    public MaterialCowEntity getBreedOffspring(ServerLevel level, AgeableMob otherParent) {
        MaterialCowEntity baby = ProductiveCows.MATERIAL_COW.get().create(level, EntitySpawnReason.BREEDING);
        if (baby != null && otherParent instanceof MaterialCowEntity otherMC) {
            Identifier parentA = this.getCowDefinitionId();
            Identifier parentB = otherMC.getCowDefinitionId();

            if (parentA != null && parentB != null) {
                Identifier babyId = null;

                // 1. Scan for custom cross-breeding recipe defined in the dynamic JSONs (parent1 & parent2)
                CowDefinition mutationDef = null;
                for (CowDefinition def : MaterialCowDataLoader.getDefinitions().values()) {
                    if (def.parent1() != null && def.parent2() != null) {
                        if ((def.parent1().equals(parentA) && def.parent2().equals(parentB)) ||
                            (def.parent1().equals(parentB) && def.parent2().equals(parentA))) {
                            mutationDef = def;
                            break;
                        }
                    }
                }

                if (mutationDef != null) {
                    // Mutation recipe exists! Roll based on its configured breed chance.
                    double chance = mutationDef.breedChance();
                    if (this.getRandom().nextDouble() < chance) {
                        babyId = mutationDef.id();
                    }
                }

                // 2. If no mutation recipe exists or the mutation roll failed,
                // fall back to a 50/50 genetic inheritance from the parents.
                if (babyId == null) {
                    babyId = this.getRandom().nextBoolean() ? parentA : parentB;
                }

                baby.setCowDefinitionId(babyId);
                // Calves inherit their parents' stats, as in the Breeding Cage
                baby.setStats(com.productivecows.genetics.CowStats.breed(this.stats, otherMC.stats, com.productivecows.genetics.CowStatsNbt.max(),
                        com.productivecows.Config.cowStatGrowthChance, com.productivecows.Config.cowStatMinGrowthChance, this.getRandom()::nextDouble));
            }
        }
        return baby;
    }
}
