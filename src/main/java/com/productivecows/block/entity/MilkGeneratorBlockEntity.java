package com.productivecows.block.entity;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import com.productivecows.ProductiveCows;
import com.productivecows.menu.MilkGeneratorMenu;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import com.productivecows.transfer.MachineEnergy;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import com.productivecows.transfer.MachineTank;
import net.neoforged.neoforge.transfer.item.ItemResource;
import com.productivecows.transfer.MachineItems;
import org.jetbrains.annotations.Nullable;

public class MilkGeneratorBlockEntity extends BlockEntity implements MenuProvider {



    // No renderer reads this block entity and the GUI uses ContainerData, so changes only mark it for saving
    private final NeighborCapabilities<EnergyHandler> neighborEnergy = new NeighborCapabilities<>(Capabilities.Energy.BLOCK);

    // Slot 0 takes fuel buckets, slot 1 is output only
    private final MachineItems itemHandler = new MachineItems(2,
            (slot, stack) -> slot == 0 && isFuel(GeneratorFuel.bucketFluid(stack)),
            slot -> setChanged());

    private final MachineTank fluidTank = new MachineTank(4000, stack -> isFuel(stack.getFluid()), this::setChanged);

    private final MachineEnergy energyStorage = new MachineEnergy(50000, 0, 200, this::setChanged);
    private double fractionalMilk = 0.0;
    /** RF produced in the last tick, shown in the GUI; not saved. */
    private int currentRate = 0;

    private boolean isFuel(Fluid fluid) {
        return GeneratorFuel.tier(fluid, com.productivecows.ProductiveCows.getDefinitions(level)) >= 0;
    }

    protected final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                // Energy can exceed a short: low halves here, high halves at the end (see SplitInt)
                case 0 -> com.productivecows.menu.SplitInt.low(energyStorage.getEnergyStored());
                case 1 -> com.productivecows.menu.SplitInt.low(energyStorage.getMaxEnergyStored());
                case 2 -> fluidTank.getFluidAmount();
                case 3 -> fluidTank.getCapacity();
                case 4 -> com.productivecows.menu.SplitInt.high(energyStorage.getEnergyStored());
                case 5 -> com.productivecows.menu.SplitInt.high(energyStorage.getMaxEnergyStored());
                case 6 -> currentRate;
                case 7 -> BuiltInRegistries.FLUID.getId(fluidTank.getFluid().getFluid());
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
case 2 -> {
                    Fluid milkFluid = com.productivecows.fluid.ModFluids.LIQUID_MILK.source().get();
                    fluidTank.setFluid(new FluidStack(milkFluid, value));
                }
            }
        }

        @Override
        public int getCount() {
            return 8;
        }
    };

    public MilkGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(ProductiveCows.MILK_GENERATOR_BE.get(), pos, state);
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

    // Hoppers and pipes may only take empty buckets; the menu uses itemHandler directly
    private final ResourceHandler<ItemResource> automationItemHandler = new AutomationItemHandler(itemHandler, 1);

    public ResourceHandler<ItemResource> getItemHandlerCapability() {
        return automationItemHandler;
    }

    public ResourceHandler<FluidResource> getFluidHandlerCapability() {
        return fluidTank;
    }

    public EnergyHandler getEnergyStorageCapability() {
        return energyStorage;
    }

    public void tick(Level lvl, BlockPos pos, BlockState state) {
        tickBucketEmptying();

        // 1. Burn fuel: milk or a material cow's fluid; higher tiers give more RF per mB and more RF/t
        currentRate = 0;
        int tier = GeneratorFuel.tier(fluidTank.getFluid().getFluid(), com.productivecows.ProductiveCows.getDefinitions(lvl));
        int space = energyStorage.getMaxEnergyStored() - energyStorage.getEnergyStored();
        if (tier >= 0 && space > 0 && fluidTank.getFluidAmount() > 0) {
            int rfPerMb = GeneratorFuel.rfPerMb(tier);
            int toGenerate = Math.min(GeneratorFuel.rfPerTick(tier), space);
            double fuelCost = (double) toGenerate / rfPerMb;

            // fractionalMilk is the part of a mB already burned but not yet drained from the tank
            double availableFuel = fluidTank.getFluidAmount() - fractionalMilk;
            if (availableFuel <= 0.0) {
                fractionalMilk = 0.0;
            } else {
                if (fuelCost > availableFuel) {
                    fuelCost = availableFuel;
                    toGenerate = (int) (fuelCost * rfPerMb);
                }
                if (toGenerate > 0) {
                    energyStorage.addEnergy(toGenerate);
                    currentRate = toGenerate;
                    fractionalMilk += fuelCost;
                    if (fractionalMilk >= 1.0) {
                        int wholeMbToDrain = (int) Math.floor(fractionalMilk);
                        fluidTank.drain(wholeMbToDrain, false);
                        fractionalMilk -= wholeMbToDrain;
                    }
                    setChanged();
                }
            }
        }

        // 2. Auto-push generated energy to neighboring blocks (max 400 RF/t, above the best fuel's output)
        int energyStored = energyStorage.getEnergyStored();
        if (energyStored > 0 && lvl instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            int maxSend = Math.min(400, energyStored);
            int sent = 0;

            for (Direction dir : Direction.values()) {
                if (sent >= maxSend) break;

                EnergyHandler targetEnergy = neighborEnergy.get(serverLevel, pos, dir);
                if (targetEnergy != null) {
                    int toSend = maxSend - sent;
                    int accepted = com.productivecows.transfer.Transfers.giveEnergy(targetEnergy, toSend);
                    if (accepted > 0) {
                        sent += accepted;
                        energyStorage.consumeEnergy(accepted);
                        setChanged();
                    }
                }
            }
        }
    }

    private void tickBucketEmptying() {
        ItemStack inputBucket = itemHandler.getStackInSlot(0);
        Fluid bucketFluid = GeneratorFuel.bucketFluid(inputBucket);
        if (bucketFluid == null || !isFuel(bucketFluid)) {
            return;
        }
        FluidStack fuel = new FluidStack(bucketFluid, 1000);
        if (fluidTank.fill(fuel, true) < 1000) {
            return;
        }
        ItemStack outputSlot = itemHandler.getStackInSlot(1);
        if (outputSlot.isEmpty() || (outputSlot.is(Items.BUCKET) && outputSlot.getCount() < outputSlot.getMaxStackSize())) {
            fluidTank.fill(fuel, false);
            inputBucket.shrink(1);
            if (outputSlot.isEmpty()) {
                itemHandler.setStackInSlot(1, new ItemStack(Items.BUCKET));
            } else {
                outputSlot.grow(1);
            }
            setChanged();
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.itemHandler.load(input, "Inventory");
        this.fluidTank.load(input, "FluidTank");
        this.energyStorage.setEnergy(input.getIntOr("Energy", 0));
        this.fractionalMilk = input.getDoubleOr("FractionalMilk", 0.0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.itemHandler.save(output, "Inventory");
        this.fluidTank.save(output, "FluidTank");
        output.putInt("Energy", this.energyStorage.getEnergyStored());
        output.putDouble("FractionalMilk", this.fractionalMilk);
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
        return Component.translatable("container.productivecows.milk_generator");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new MilkGeneratorMenu(id, playerInventory, this, this.dataAccess);
    }
}
