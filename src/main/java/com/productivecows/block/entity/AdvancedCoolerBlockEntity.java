package com.productivecows.block.entity;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import com.productivecows.ProductiveCows;
import com.productivecows.data.CowDefinition;
import com.productivecows.menu.AdvancedCoolerMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import com.productivecows.transfer.MachineEnergy;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import com.productivecows.transfer.MachineTank;
import net.neoforged.neoforge.transfer.item.ItemResource;
import com.productivecows.transfer.Transfers;
import com.productivecows.transfer.MachineItems;
import org.jetbrains.annotations.Nullable;

public class AdvancedCoolerBlockEntity extends BlockEntity implements MenuProvider {



    // Only what the client renders is synced, throttled; GUI values travel through ContainerData
    private final ClientSyncThrottle clientSync = new ClientSyncThrottle();

    private final NeighborCapabilities<ResourceHandler<FluidResource>> neighborFluids = new NeighborCapabilities<>(Capabilities.Fluid.BLOCK);
    private final NeighborCapabilities<ResourceHandler<ItemResource>> neighborItems = new NeighborCapabilities<>(Capabilities.Item.BLOCK);

    private final MachineItems itemHandler = new MachineItems(6, (slot, stack) -> switch (slot) {
        case 0 -> getFluidFromBucket(stack) != null;
        case 2 -> stack.is(ProductiveCows.SPEED_UPGRADE.get());
        case 3 -> stack.is(ProductiveCows.EFFICIENCY_UPGRADE.get());
        case 5 -> stack.is(ProductiveCows.ENERGY_UPGRADE.get());
        default -> false; // Slots 1 and 4 are output only
    }, slot -> slot == 2 || slot == 3 || slot == 5 ? 3 : 64, slot -> setChanged());

    private final MachineTank fluidTank = new MachineTank(8000, stack -> isCoolable(stack.getFluid()), () -> {
        setChanged();
        clientSync.mark();
    });

    private final MachineEnergy energyStorage = new MachineEnergy(Math.max(1000, com.productivecows.Config.advancedCoolerCapacity), 2000, 2000, this::setChanged);

    private boolean isCoolable(Fluid fluid) {
        Identifier fluidKey = BuiltInRegistries.FLUID.getKey(fluid);
        for (CowDefinition def : ProductiveCows.getDefinitions(level).values()) {
            if (def.fluidId().equals(fluidKey)) {
                return true;
            }
        }
        return false;
    }
    private int cookTime = 0;
    private Identifier lastActiveFluid = null;

    protected final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                // Energy can exceed a short: low halves here, high halves at the end (see SplitInt)
                case 0 -> com.productivecows.menu.SplitInt.low(energyStorage.getEnergyStored());
                case 1 -> com.productivecows.menu.SplitInt.low(energyStorage.getMaxEnergyStored());
                case 2 -> fluidTank.getFluidAmount();
                case 3 -> fluidTank.getCapacity();
                case 4 -> cookTime;
                case 5 -> {
                    int speedUpgrades = Math.max(0, Math.min(3, itemHandler.getStackInSlot(2).getCount()));
                    yield getCookTimeTotalForSpeed(speedUpgrades);
                }
                case 6 -> getEnergyCostPerTick();
                case 7 -> com.productivecows.menu.SplitInt.high(energyStorage.getEnergyStored());
                case 8 -> com.productivecows.menu.SplitInt.high(energyStorage.getMaxEnergyStored());
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
case 2 -> {
                    if (fluidTank.getFluid().isEmpty()) {
                        fluidTank.setFluid(FluidStack.EMPTY);
                    } else {
                        fluidTank.setFluid(new FluidStack(fluidTank.getFluid().getFluid(), value));
                    }
                }
                case 4 -> cookTime = value;
            }
        }

        @Override
        public int getCount() {
            return 9;
        }
    };

    public AdvancedCoolerBlockEntity(BlockPos pos, BlockState state) {
        super(ProductiveCows.ADVANCED_COOLER_BE.get(), pos, state);
    }

    public MachineItems getInventory() {
        return itemHandler;
    }

    public MachineTank getFluidTank() {
        return fluidTank;
    }

    public MachineEnergy getEnergyStorage() {
        return energyStorage;
    }

    // Hoppers and pipes may only take empty buckets and results, never upgrades; the menu uses itemHandler directly
    private final ResourceHandler<ItemResource> automationItemHandler = new AutomationItemHandler(itemHandler, 1, 4);

    public ResourceHandler<ItemResource> getItemHandlerCapability() {
        return automationItemHandler;
    }

    public ResourceHandler<FluidResource> getFluidHandlerCapability() {
        return fluidTank;
    }

    public EnergyHandler getEnergyStorageCapability() {
        return energyStorage;
    }

    @Nullable
    public static FluidStack getFluidFromBucket(ItemStack stack) {
        if (stack.is(Items.WATER_BUCKET)) {
            return new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000);
        }
        if (stack.is(Items.LAVA_BUCKET)) {
            return new FluidStack(net.minecraft.world.level.material.Fluids.LAVA, 1000);
        }
        for (com.productivecows.fluid.ModFluids.RegisteredFluid rf : com.productivecows.fluid.ModFluids.ALL_FLUIDS) {
            if (stack.is(rf.bucket().get())) {
                return new FluidStack(rf.source().get(), 1000);
            }
        }
        return null;
    }

    public void tick(Level lvl, BlockPos pos, BlockState state) {
        tickAutoInput(lvl, pos);
        tickBucketEmptying();

        boolean processedThisTick = false;
        FluidStack tankFluid = fluidTank.getFluid();
        if (tankFluid.isEmpty()) {
            if (cookTime != 0) {
                cookTime = 0;
                setChanged();
            }
            lastActiveFluid = null;
        } else {
            Identifier currentFluid = BuiltInRegistries.FLUID.getKey(tankFluid.getFluid());
            if (lastActiveFluid != null && !lastActiveFluid.equals(currentFluid)) {
                cookTime = 0;
                setChanged();
            }
            lastActiveFluid = currentFluid;
        }

        if (!tankFluid.isEmpty()) {
            Identifier fluidKey = BuiltInRegistries.FLUID.getKey(tankFluid.getFluid());
            CowDefinition matchingDef = null;
            for (CowDefinition def : ProductiveCows.getDefinitions(level).values()) {
                if (def.fluidId().equals(fluidKey)) {
                    matchingDef = def;
                    break;
                }
            }

            if (matchingDef != null) {
                Item resultItem = Items.AIR;
                if (matchingDef.coolingResult() != null) {
                    resultItem = BuiltInRegistries.ITEM.getValue(matchingDef.coolingResult());
                } else if (matchingDef.coolingResultTag() != null) {
                    net.minecraft.tags.TagKey<Item> tagKey = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, Identifier.tryParse(matchingDef.coolingResultTag()));
                    var registry = lvl.registryAccess().lookup(net.minecraft.core.registries.Registries.ITEM).orElse(null);
                    if (registry != null) {
                        java.util.Optional<net.minecraft.core.HolderSet.Named<Item>> tagItem = registry.get(tagKey);
                        if (tagItem.isPresent() && tagItem.get().size() > 0) {
                            resultItem = tagItem.get().get(0).value();
                        }
                    }
                }

                if (resultItem != Items.AIR) {
                    int speedUpgrades = Math.max(0, Math.min(3, itemHandler.getStackInSlot(2).getCount()));
                    int efficiencyUpgrades = Math.max(0, Math.min(3, itemHandler.getStackInSlot(3).getCount()));
                    int energyUpgrades = Math.max(0, Math.min(3, itemHandler.getStackInSlot(5).getCount()));

                    int cookTimeTotal = getCookTimeTotalForSpeed(speedUpgrades);
                    int fluidCost = getFluidCostForEfficiency(efficiencyUpgrades);
                    
                    int energyCostPerTick = getEnergyCostPerTick(speedUpgrades, efficiencyUpgrades, energyUpgrades);

                    if (fluidTank.getFluidAmount() >= fluidCost && energyStorage.getEnergyStored() >= energyCostPerTick) {
                        ItemStack outputSlot = itemHandler.getStackInSlot(4);
                        if (outputSlot.isEmpty() || (outputSlot.is(resultItem) && outputSlot.getCount() < outputSlot.getMaxStackSize())) {
                            
                            energyStorage.consumeEnergy(energyCostPerTick);
                            processedThisTick = true;
                            
                            cookTime++;
                            if (cookTime >= cookTimeTotal) {
                                fluidTank.drain(fluidCost, false);
                                if (outputSlot.isEmpty()) {
                                    itemHandler.setStackInSlot(4, new ItemStack(resultItem));
                                } else {
                                    outputSlot.grow(1);
                                }
                                cookTime = 0;
                                setChanged();
                            }
                            setChanged();
                        }
                    }
                } else {
                    if (cookTime != 0) {
                        cookTime = 0;
                        setChanged();
                    }
                }
            } else {
                if (cookTime != 0) {
                    cookTime = 0;
                    setChanged();
                }
            }
        }

        tickAutoOutput(lvl, pos);
        clientSync.flush(lvl, pos, state);
    }

    private int getCookTimeTotalForSpeed(int upgrades) {
        int baseTime = Math.max(1, com.productivecows.Config.advancedCoolerCookTime);
        if (upgrades == 1) return (int)(baseTime * 0.75f);
        if (upgrades == 2) return (int)(baseTime * 0.50f);
        if (upgrades == 3) return (int)(baseTime * 0.25f);
        return baseTime;
    }

    private int getFluidCostForEfficiency(int upgrades) {
        int baseCost = Math.max(1, com.productivecows.Config.advancedCoolerFluidCost);
        if (upgrades == 1) return (int)(baseCost * 0.90f);
        if (upgrades == 2) return (int)(baseCost * 0.75f);
        if (upgrades == 3) return (int)(baseCost * 0.50f);
        return baseCost;
    }

    /** RF/t used while cooling with the installed upgrades; also sent to the GUI so its tooltip matches. */
    public int getEnergyCostPerTick() {
        return getEnergyCostPerTick(
                Math.max(0, Math.min(3, itemHandler.getStackInSlot(2).getCount())),
                Math.max(0, Math.min(3, itemHandler.getStackInSlot(3).getCount())),
                Math.max(0, Math.min(3, itemHandler.getStackInSlot(5).getCount())));
    }

    private int getEnergyCostPerTick(int speedUpgrades, int efficiencyUpgrades, int energyUpgrades) {
        return (int) (getBaseEnergyPerTick(speedUpgrades)
                * getEfficiencyEnergyMultiplier(efficiencyUpgrades)
                * getEnergyUpgradeMultiplier(energyUpgrades));
    }

    private int getBaseEnergyPerTick(int speedUpgrades) {
        int baseCost = Math.max(0, com.productivecows.Config.advancedCoolerEnergyCost);
        if (speedUpgrades == 1) return (int)(baseCost * 1.5f);
        if (speedUpgrades == 2) return (int)(baseCost * 2.0f);
        if (speedUpgrades == 3) return (int)(baseCost * 3.0f);
        return baseCost;
    }

    private float getEfficiencyEnergyMultiplier(int efficiencyUpgrades) {
        return switch (efficiencyUpgrades) {
            case 1 -> 1.2f;
            case 2 -> 1.5f;
            case 3 -> 2.0f;
            default -> 1.0f;
        };
    }

    private float getEnergyUpgradeMultiplier(int energyUpgrades) {
        return switch (energyUpgrades) {
            case 1 -> 0.7f;
            case 2 -> 0.5f;
            case 3 -> 0.3f;
            default -> 1.0f;
        };
    }

    private void tickAutoInput(Level lvl, BlockPos pos) {
        if (!(lvl instanceof net.minecraft.server.level.ServerLevel serverLevel)) {
            return;
        }
        // Query neighbors in all 6 directions to pull fluid from
        for (Direction dir : Direction.values()) {
            // Check if our fluid tank has room to pull fluid (at least 100 mB room)
            int spaceLeft = fluidTank.getCapacity() - fluidTank.getFluidAmount();
            if (spaceLeft <= 0) {
                break;
            }

            ResourceHandler<FluidResource> neighborFluidHandler = neighborFluids.get(serverLevel, pos, dir);
            BlockEntity neighborBE = neighborFluidHandler == null ? null : lvl.getBlockEntity(pos.relative(dir));
            if (neighborBE instanceof AdvancedCoolerBlockEntity || neighborBE instanceof LiquidCoolerBlockEntity) {
                continue;
            }
            if (neighborFluidHandler != null) {
                // If our local tank has fluid, we can only pull matching fluid. If empty, we can pull any coolable fluid.
                FluidStack localFluid = fluidTank.getFluid();
                int amountToDrain = Math.min(spaceLeft, 1000); // Pull up to 1000 mB per tick

                FluidResource wanted = localFluid.isEmpty() ? FluidResource.EMPTY : FluidResource.of(localFluid);
                if (wanted.isEmpty()) {
                    // Empty tank: take the first coolable fluid the neighbour holds
                    for (int i = 0; i < neighborFluidHandler.size(); i++) {
                        FluidResource candidate = neighborFluidHandler.getResource(i);
                        if (!candidate.isEmpty() && neighborFluidHandler.getAmountAsLong(i) > 0 && isCoolable(candidate.getFluid())) {
                            wanted = candidate;
                            break;
                        }
                    }
                }
                if (!wanted.isEmpty()) {
                    int drained = com.productivecows.transfer.Transfers.drain(neighborFluidHandler, wanted, amountToDrain, false);
                    if (drained > 0) {
                        fluidTank.fill(wanted.toStack(drained), false);
                        setChanged();
                    }
                }
            }
        }
    }

    private void tickAutoOutput(Level lvl, BlockPos pos) {
        ItemStack outputStack = itemHandler.getStackInSlot(4);
        if (!outputStack.isEmpty() && lvl instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            ResourceHandler<ItemResource> neighborItemHandler = neighborItems.get(serverLevel, pos, Direction.UP);
            if (neighborItemHandler != null) {
                ItemStack remainder = com.productivecows.transfer.Transfers.insertItem(neighborItemHandler, outputStack.copy());
                if (remainder.getCount() != outputStack.getCount()) {
                    itemHandler.setStackInSlot(4, remainder);
                    setChanged();
                }
            }
        }
    }

    private void tickBucketEmptying() {
        ItemStack inputBucket = itemHandler.getStackInSlot(0);
        if (!inputBucket.isEmpty()) {
            FluidStack bucketFluid = getFluidFromBucket(inputBucket);
            if (bucketFluid != null) {
                int filled = fluidTank.fill(bucketFluid, true);
                if (filled >= 1000) {
                    ItemStack outputSlot = itemHandler.getStackInSlot(1);
                    if (outputSlot.isEmpty() || (outputSlot.is(Items.BUCKET) && outputSlot.getCount() < outputSlot.getMaxStackSize())) {
                        fluidTank.fill(bucketFluid, false);
                        inputBucket.shrink(1);
                        if (outputSlot.isEmpty()) {
                            itemHandler.setStackInSlot(1, new ItemStack(Items.BUCKET));
                        } else {
                            outputSlot.grow(1);
                        }
                        setChanged();
                    }
                }
            }
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        // Saves from before the energy upgrade slot had 5 slots: their items still land in the same slots
        this.itemHandler.load(input, "Inventory");
        this.fluidTank.load(input, "FluidTank");
        this.energyStorage.setEnergy(input.getIntOr("Energy", 0));
        this.cookTime = input.getIntOr("CookTime", 0);
        if (input.getString("LastActiveFluid").isPresent()) {
            this.lastActiveFluid = Identifier.tryParse(input.getStringOr("LastActiveFluid", ""));
        } else {
            this.lastActiveFluid = null;
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.itemHandler.save(output, "Inventory");
        this.fluidTank.save(output, "FluidTank");
        output.putInt("Energy", this.energyStorage.getEnergyStored());
        output.putInt("CookTime", this.cookTime);
        if (this.lastActiveFluid != null) {
            output.putString("LastActiveFluid", this.lastActiveFluid.toString());
        }
    }

    // Getters for Jade/WAILA
    public int getCookTime() {
        return this.cookTime;
    }
    
    public int getCookTimeTotal() {
        int speedUpgrades = Math.max(0, Math.min(3, itemHandler.getStackInSlot(2).getCount()));
        return getCookTimeTotalForSpeed(speedUpgrades);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) {
            itemHandler.dropAll(level, pos);
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.productivecows.advanced_cooler");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new AdvancedCoolerMenu(id, playerInventory, this, this.dataAccess);
    }
}
