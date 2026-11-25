package com.productivecows.transfer;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.function.Predicate;

/**
 * A single-fluid machine tank on NeoForge's transfer API, with the FluidTank-style methods the machines use. It also
 * reads tanks saved by the old {@code FluidTank} ({@code {Fluid:{...}}}), so machines keep their fluid in old worlds.
 */
public class MachineTank extends FluidStacksResourceHandler {
    private final Predicate<FluidStack> validator;
    private final Runnable onChanged;

    public MachineTank(int capacity, Predicate<FluidStack> validator, Runnable onChanged) {
        super(1, capacity);
        this.validator = validator;
        this.onChanged = onChanged;
    }

    public MachineTank(int capacity, Runnable onChanged) {
        this(capacity, stack -> true, onChanged);
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        return resource.isEmpty() || validator.test(resource.toStack(1));
    }

    @Override
    protected void onContentsChanged(int index, FluidStack previousContents) {
        onChanged.run();
    }

    public FluidStack getFluid() {
        return getResource(0).toStack(getAmountAsInt(0));
    }

    public int getFluidAmount() {
        return getAmountAsInt(0);
    }

    public int getCapacity() {
        return capacity;
    }

    public boolean isEmpty() {
        return getFluidAmount() <= 0;
    }

    public void setFluid(FluidStack stack) {
        set(0, FluidResource.of(stack), stack.getAmount());
    }

    /** Fills as the tank allows; returns how much went (or would go) in. */
    public int fill(FluidStack stack, boolean simulate) {
        if (stack.isEmpty()) {
            return 0;
        }
        try (Transaction tx = Transaction.openRoot()) {
            int filled = insert(0, FluidResource.of(stack), stack.getAmount(), tx);
            if (!simulate) {
                tx.commit();
            }
            return filled;
        }
    }

    /** Drains up to {@code amount} of whatever the tank holds; returns what came (or would come) out. */
    public FluidStack drain(int amount, boolean simulate) {
        FluidResource resource = getResource(0);
        if (resource.isEmpty() || amount <= 0) {
            return FluidStack.EMPTY;
        }
        try (Transaction tx = Transaction.openRoot()) {
            int drained = extract(0, resource, amount, tx);
            if (!simulate) {
                tx.commit();
            }
            return resource.toStack(drained);
        }
    }

    public void save(ValueOutput output, String key) {
        serialize(output.child(key));
    }

    /** Reads the current format, or the old FluidTank one. */
    public void load(ValueInput input, String key) {
        input.child(key).ifPresent(child -> {
            deserialize(child);
            child.read("Fluid", FluidStack.CODEC).ifPresent(this::setFluid);
        });
    }
}
