package com.productivecows.block.entity;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import com.productivecows.ProductiveCows;
import com.productivecows.block.cooler.CoolerPortBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jetbrains.annotations.Nullable;

/**
 * Remembers which Controller a Port belongs to and forwards that Controller's handlers to pipes and cables:
 * fluids and energy in INPUT mode, items in OUTPUT mode, nothing while the tower isn't formed.
 */
public class CoolerPortBlockEntity extends BlockEntity {
    @Nullable
    private BlockPos controllerPos;

    public CoolerPortBlockEntity(BlockPos pos, BlockState state) {
        super(ProductiveCows.COOLER_PORT_BE.get(), pos, state);
    }

    /** Called by the Controller when the tower forms (with its position) or breaks (with null). */
    public void bind(@Nullable BlockPos controller) {
        if (!java.util.Objects.equals(controllerPos, controller)) {
            controllerPos = controller;
            setChanged();
            if (level != null) {
                level.invalidateCapabilities(worldPosition);
            }
        }
    }

    /** The formed tower this Port belongs to, if any. */
    @Nullable
    public CoolerControllerBlockEntity boundController() {
        return controller();
    }

    @Nullable
    private CoolerControllerBlockEntity controller() {
        if (controllerPos == null || level == null || !level.isLoaded(controllerPos)) {
            return null;
        }
        return level.getBlockEntity(controllerPos) instanceof CoolerControllerBlockEntity controller && controller.isFormed()
                ? controller : null;
    }

    private CoolerPortBlock.Mode mode() {
        return getBlockState().getValue(CoolerPortBlock.MODE);
    }

    @Nullable
    public ResourceHandler<FluidResource> getFluidHandlerCapability() {
        CoolerControllerBlockEntity controller = controller();
        return controller != null && mode() == CoolerPortBlock.Mode.INPUT ? controller.getFluidInput() : null;
    }

    @Nullable
    public EnergyHandler getEnergyStorageCapability() {
        CoolerControllerBlockEntity controller = controller();
        return controller != null && mode() == CoolerPortBlock.Mode.INPUT ? controller.getEnergyInput() : null;
    }

    @Nullable
    public ResourceHandler<ItemResource> getItemHandlerCapability() {
        CoolerControllerBlockEntity controller = controller();
        return controller != null && mode() == CoolerPortBlock.Mode.OUTPUT ? controller.getItemOutput() : null;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (controllerPos != null) {
            output.putLong("Controller", controllerPos.asLong());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        controllerPos = input.getLong("Controller").map(BlockPos::of).orElse(null);
    }
}
