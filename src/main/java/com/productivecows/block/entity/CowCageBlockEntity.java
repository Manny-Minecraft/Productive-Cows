package com.productivecows.block.entity;

import com.productivecows.ProductiveCows;
import com.productivecows.data.CowDefinition;
import com.productivecows.item.CowEntityData;
import com.productivecows.menu.CowCageMenu;
import com.productivecows.transfer.MachineItems;
import com.productivecows.transfer.MachineTank;
import com.productivecows.transfer.Transfers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.EntityType;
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
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jetbrains.annotations.Nullable;

public class CowCageBlockEntity extends BlockEntity implements MenuProvider {

    // Only what the client renders is synced, throttled; GUI values travel through ContainerData
    private final ClientSyncThrottle clientSync = new ClientSyncThrottle();

    private final NeighborCapabilities<ResourceHandler<FluidResource>> neighborFluids = new NeighborCapabilities<>(Capabilities.Fluid.BLOCK);

    private final MachineItems itemHandler = new MachineItems(3, (slot, stack) -> {
        if (slot == 0) {
            if (com.productivecows.item.CapturedCowItem.isCalf(stack)) {
                return false; // Calves cannot be milked
            }
            return stack.is(ProductiveCows.CAPTURED_COW.get()) || stack.is(ProductiveCows.MATERIAL_COW_SPAWN_EGG.get()) || stack.is(Items.COW_SPAWN_EGG);
        }
        if (slot == 1) {
            return stack.is(Items.BUCKET);
        }
        return false; // Slot 2 is output only
    }, slot -> slot == 0 ? 1 : 64, slot -> {
        setChanged();
        if (slot == 0) clientSync.mark(); // the renderer shows the caged cow
    });

    private final MachineTank fluidTank = new MachineTank(8000, () -> {
        setChanged();
        clientSync.mark();
    });

    /** Ticks between two milkings. */
    public static final int MILKING_CYCLE_TICKS = 400;

    private int milkingTimer = MILKING_CYCLE_TICKS;
    /** Length of the current cow's cycle: MILKING_CYCLE_TICKS shortened by its Metabolism. */
    private int cycleTicks = MILKING_CYCLE_TICKS;

    protected final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return index == 0 ? milkingTimer : index == 1 ? cycleTicks : 0;
        }

        @Override
        public void set(int index, int value) {
            if (index == 0) {
                milkingTimer = value;
            }
        }

        @Override
        public int getCount() {
            return 2;
        }
    };

    public CowCageBlockEntity(BlockPos pos, BlockState state) {
        super(ProductiveCows.COW_CAGE_BE.get(), pos, state);
    }

    public MachineItems getInventory() {
        return itemHandler;
    }

    public MachineTank getFluidTank() {
        return fluidTank;
    }

    // Hoppers and pipes may only take the filled buckets; the menu uses itemHandler directly
    private final ResourceHandler<ItemResource> automationItemHandler = new AutomationItemHandler(itemHandler, 2);

    public ResourceHandler<ItemResource> getItemHandlerCapability() {
        return automationItemHandler;
    }

    public ResourceHandler<FluidResource> getFluidHandlerCapability() {
        return fluidTank;
    }

    public int getMilkingTimer() {
        return milkingTimer;
    }

    @Nullable
    public CowDefinition getCowDefinitionFromEgg() {
        ItemStack eggStack = itemHandler.getStackInSlot(0);
        if (eggStack.is(ProductiveCows.CAPTURED_COW.get()) || eggStack.is(ProductiveCows.MATERIAL_COW_SPAWN_EGG.get())) {
            CompoundTag tag = CowEntityData.read(eggStack);
            Identifier defId = Identifier.tryParse(tag.getStringOr("CowDefinitionId", ""));
            if (defId != null && tag.contains("CowDefinitionId")) {
                return level.isClientSide() ? com.productivecows.network.ClientCowData.getDefinition(defId) : com.productivecows.data.MaterialCowDataLoader.getDefinition(defId);
            }
        }
        return null;
    }

    public boolean isVanillaCow() {
        ItemStack eggStack = itemHandler.getStackInSlot(0);
        if (eggStack.is(Items.COW_SPAWN_EGG)) {
            return true;
        }
        return eggStack.is(ProductiveCows.CAPTURED_COW.get()) && CowEntityData.type(eggStack) == EntityType.COW;
    }

    /** Base production per milking cycle (400 ticks), scaled by the definition's base_yield percentage. */
    private static final int BASE_YIELD_MB = 1000;
    /** base_yield is a percentage; 800 fills the whole 8000 mB tank in one cycle. */
    private static final int MAX_BASE_YIELD = 800;

    /** mB produced per cycle: base_yield 100 = 1000 mB, 50 = 500 mB, 200 = 2000 mB. */
    public static int getYieldPerCycle(CowDefinition def) {
        int percent = net.minecraft.util.Mth.clamp(def.baseYield(), 1, MAX_BASE_YIELD);
        return BASE_YIELD_MB * percent / 100;
    }

    public void tick(Level lvl, BlockPos pos, BlockState state) {
        tickBucketFilling();

        CowDefinition def = getCowDefinitionFromEgg();
        if (def != null) {
            Fluid fluid = BuiltInRegistries.FLUID.getValue(def.fluidId());
            if (fluid != null && fluid != net.minecraft.world.level.material.Fluids.EMPTY) {
                com.productivecows.genetics.CowStats stats = com.productivecows.genetics.CowStatsNbt.of(itemHandler.getStackInSlot(0));
                // Yield multiplies the fluid per cycle (never more than the tank holds), Metabolism shortens the cycle
                int amount = Math.min(fluidTank.getCapacity(),
                        (int) Math.round(getYieldPerCycle(def) * com.productivecows.genetics.CowStatsNbt.yieldMultiplier(stats)));
                cycleTicks = Math.max(20, (int) Math.round(MILKING_CYCLE_TICKS / com.productivecows.genetics.CowStatsNbt.metabolismMultiplier(stats)));
                if (milkingTimer > cycleTicks) {
                    milkingTimer = cycleTicks;
                }
                FluidStack fluidStack = new FluidStack(fluid, amount);
                // Only milk when the whole cycle fits in the tank
                int filled = fluidTank.fill(fluidStack, true);
                if (filled >= amount) {
                    if (milkingTimer > 0) {
                        milkingTimer--;
                        setChanged();
                    } else {
                        fluidTank.fill(fluidStack, false);
                        milkingTimer = cycleTicks;
                        setChanged();
                    }
                }
            }
        } else if (isVanillaCow()) {
            cycleTicks = MILKING_CYCLE_TICKS;
            Fluid fluid = com.productivecows.fluid.ModFluids.LIQUID_MILK.source().get();
            FluidStack fluidStack = new FluidStack(fluid, 1000);
            int filled = fluidTank.fill(fluidStack, true);
            if (filled >= 1000) {
                if (milkingTimer > 0) {
                    milkingTimer--;
                    setChanged();
                } else {
                    fluidTank.fill(fluidStack, false);
                    milkingTimer = MILKING_CYCLE_TICKS;
                    setChanged();
                }
            }
        } else {
            cycleTicks = MILKING_CYCLE_TICKS;
            if (milkingTimer != MILKING_CYCLE_TICKS) {
                milkingTimer = MILKING_CYCLE_TICKS;
                setChanged();
            }
        }

        tickAutoOutputFluid(lvl, pos);
        clientSync.flush(lvl, pos, state);
    }

    private void tickAutoOutputFluid(Level lvl, BlockPos pos) {
        if (fluidTank.getFluidAmount() > 0 && lvl instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
                ResourceHandler<FluidResource> neighborFluidHandler = neighborFluids.get(serverLevel, pos, dir);
                // Do not push fluid into adjacent cow cages to prevent cross-contamination and loops
                if (neighborFluidHandler != null && !(lvl.getBlockEntity(pos.relative(dir)) instanceof CowCageBlockEntity)) {
                    FluidStack toDrain = fluidTank.getFluid().copyWithAmount(Math.min(1000, fluidTank.getFluidAmount()));
                    int filled = Transfers.fill(neighborFluidHandler, toDrain, false);
                    if (filled > 0) {
                        fluidTank.drain(filled, false);
                        setChanged();
                        if (fluidTank.isEmpty()) {
                            break;
                        }
                    }
                }
            }
        }
    }

    private void tickBucketFilling() {
        ItemStack emptyBucket = itemHandler.getStackInSlot(1);
        if (emptyBucket.is(Items.BUCKET) && fluidTank.getFluidAmount() >= 1000) {
            Fluid fluid = fluidTank.getFluid().getFluid();
            Item filledBucketItem = fluid.getBucket();
            if (fluid == com.productivecows.fluid.ModFluids.LIQUID_MILK.source().get()) {
                filledBucketItem = Items.MILK_BUCKET;
            }
            if (filledBucketItem != Items.AIR) {
                ItemStack outputStack = itemHandler.getStackInSlot(2);
                if (outputStack.isEmpty() || (outputStack.is(filledBucketItem) && outputStack.getCount() < outputStack.getMaxStackSize())) {
                    fluidTank.drain(1000, false);
                    itemHandler.setStackInSlot(1, emptyBucket.copyWithCount(emptyBucket.getCount() - 1));
                    itemHandler.setStackInSlot(2, new ItemStack(filledBucketItem, outputStack.getCount() + 1));
                    setChanged();
                }
            }
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.itemHandler.load(input, "Inventory");
        this.fluidTank.load(input, "FluidTank");
        this.milkingTimer = input.getIntOr("MilkingTimer", MILKING_CYCLE_TICKS);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.itemHandler.save(output, "Inventory");
        this.fluidTank.save(output, "FluidTank");
        output.putInt("MilkingTimer", this.milkingTimer);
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
        return Component.translatable("container.productivecows.cow_cage");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new CowCageMenu(id, playerInventory, this, this.dataAccess);
    }
}
