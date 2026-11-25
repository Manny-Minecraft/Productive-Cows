package com.productivecows.block.entity;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import com.productivecows.ProductiveCows;
import com.productivecows.data.CowDefinition;
import com.productivecows.menu.LiquidCoolerMenu;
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
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import com.productivecows.transfer.MachineTank;
import net.neoforged.neoforge.transfer.item.ItemResource;
import com.productivecows.transfer.MachineItems;
import org.jetbrains.annotations.Nullable;

public class LiquidCoolerBlockEntity extends BlockEntity implements MenuProvider {

    // Only what the client renders is synced, throttled; GUI values travel through ContainerData
    private final ClientSyncThrottle clientSync = new ClientSyncThrottle();

    private final NeighborCapabilities<ResourceHandler<ItemResource>> neighborItems = new NeighborCapabilities<>(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK);

    // Only slot 0 accepts items (filled buckets); slots 1 and 4 are outputs
    private final MachineItems itemHandler = new MachineItems(5,
            (slot, stack) -> slot == 0 && getFluidFromBucket(stack) != null,
            slot -> setChanged());

    private final MachineTank fluidTank = new MachineTank(8000, () -> {
        setChanged();
        clientSync.mark();
    });

    private int cookTime = 0;
    private Identifier lastActiveFluid = null;

    protected final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> cookTime;
                case 1 -> Math.max(1, com.productivecows.Config.basicCoolerCookTime);
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            if (index == 0) {
                cookTime = value;
            }
        }

        @Override
        public int getCount() {
            return 2;
        }
    };

    // The Basic Cooler needs no power; only the Advanced Cooler uses energy
    public LiquidCoolerBlockEntity(BlockPos pos, BlockState state) {
        super(ProductiveCows.LIQUID_COOLER_BE.get(), pos, state);
    }

    public MachineItems getInventory() {
        return itemHandler;
    }

    public MachineTank getFluidTank() {
        return fluidTank;
    }

    // Hoppers and pipes may only take empty buckets and results; the menu uses itemHandler directly
    private final ResourceHandler<ItemResource> automationItemHandler = new AutomationItemHandler(itemHandler, 1, 4);

    public ResourceHandler<ItemResource> getItemHandlerCapability() {
        return automationItemHandler;
    }

    public ResourceHandler<FluidResource> getFluidHandlerCapability() {
        return fluidTank;
    }

    public int getCookTime() {
        return cookTime;
    }
    
    public int getCookTimeTotal() {
        return Math.max(1, com.productivecows.Config.basicCoolerCookTime);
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
        tickBucketEmptying();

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
                    int cookTimeTotal = Math.max(1, com.productivecows.Config.basicCoolerCookTime);

                    if (fluidTank.getFluidAmount() >= 1000) {
                        ItemStack outputSlot = itemHandler.getStackInSlot(4);
                        if (outputSlot.isEmpty() || (outputSlot.is(resultItem) && outputSlot.getCount() < outputSlot.getMaxStackSize())) {
                            cookTime++;
                            if (cookTime >= cookTimeTotal) {
                                fluidTank.drain(1000, false);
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

    private void tickAutoOutput(Level lvl, BlockPos pos) {
        ItemStack outputStack = itemHandler.getStackInSlot(4);
        if (!outputStack.isEmpty() && lvl instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            ResourceHandler<ItemResource> neighborItemHandler = neighborItems.get(serverLevel, pos, net.minecraft.core.Direction.UP);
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
        this.itemHandler.load(input, "Inventory");
        this.fluidTank.load(input, "FluidTank");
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
        output.putInt("CookTime", this.cookTime);
        if (this.lastActiveFluid != null) {
            output.putString("LastActiveFluid", this.lastActiveFluid.toString());
        }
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
        return Component.translatable("container.productivecows.liquid_cooler");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new LiquidCoolerMenu(id, playerInventory, this, this.dataAccess);
    }
}
