package com.productivecows.transfer;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** One-shot moves into other blocks' handlers, each in its own committed transaction. */
public final class Transfers {
    private Transfers() {}

    /** Inserts an item stack anywhere in the target; returns what didn't fit. */
    public static ItemStack insertItem(ResourceHandler<ItemResource> target, ItemStack stack) {
        return insertItem(target, stack, false);
    }

    /** Inserts an item stack anywhere in the target; returns what didn't (or wouldn't) fit. */
    public static ItemStack insertItem(ResourceHandler<ItemResource> target, ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        try (Transaction tx = Transaction.openRoot()) {
            int inserted = target.insert(ItemResource.of(stack), stack.getCount(), tx);
            if (!simulate) {
                tx.commit();
            }
            return stack.copyWithCount(stack.getCount() - inserted);
        }
    }

    /** Fills the target with a fluid; returns how much went in (or would, when simulating). */
    public static int fill(ResourceHandler<FluidResource> target, FluidStack stack, boolean simulate) {
        if (stack.isEmpty()) {
            return 0;
        }
        try (Transaction tx = Transaction.openRoot()) {
            int filled = target.insert(FluidResource.of(stack), stack.getAmount(), tx);
            if (!simulate) {
                tx.commit();
            }
            return filled;
        }
    }

    /** Drains up to {@code amount} of a given fluid from the target; returns how much came out (or would). */
    public static int drain(ResourceHandler<FluidResource> target, FluidResource fluid, int amount, boolean simulate) {
        if (fluid.isEmpty() || amount <= 0) {
            return 0;
        }
        try (Transaction tx = Transaction.openRoot()) {
            int drained = target.extract(fluid, amount, tx);
            if (!simulate) {
                tx.commit();
            }
            return drained;
        }
    }

    /** The first fluid the target holds, or EMPTY. */
    public static FluidResource firstFluid(ResourceHandler<FluidResource> target) {
        for (int i = 0; i < target.size(); i++) {
            FluidResource resource = target.getResource(i);
            if (!resource.isEmpty() && target.getAmountAsLong(i) > 0) {
                return resource;
            }
        }
        return FluidResource.EMPTY;
    }

    /** Gives energy to the target; returns how much it accepted. */
    public static int giveEnergy(EnergyHandler target, int amount) {
        if (amount <= 0) {
            return 0;
        }
        try (Transaction tx = Transaction.openRoot()) {
            int given = target.insert(amount, tx);
            tx.commit();
            return given;
        }
    }
}
