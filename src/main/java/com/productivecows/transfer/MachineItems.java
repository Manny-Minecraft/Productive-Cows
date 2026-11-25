package com.productivecows.transfer;

import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.function.BiPredicate;
import java.util.function.IntConsumer;
import java.util.function.IntUnaryOperator;

/**
 * A machine inventory on NeoForge's transfer API, with the slot-based methods the machines were written against.
 * Validity, slot limits and change notifications come from the machine. It also reads inventories saved by the
 * old {@code ItemStackHandler} ({@code {Items:[{Slot, ...}], Size}}), so machines keep their items in old worlds.
 */
public class MachineItems extends ItemStacksResourceHandler {
    private final BiPredicate<Integer, ItemStack> validator;
    private final IntUnaryOperator slotLimit;
    private final IntConsumer onChanged;

    public MachineItems(int size, BiPredicate<Integer, ItemStack> validator, IntUnaryOperator slotLimit, IntConsumer onChanged) {
        super(size);
        this.validator = validator;
        this.slotLimit = slotLimit;
        this.onChanged = onChanged;
    }

    public MachineItems(int size, BiPredicate<Integer, ItemStack> validator, IntConsumer onChanged) {
        this(size, validator, slot -> 64, onChanged);
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        return resource.isEmpty() || validator.test(index, resource.toStack());
    }

    @Override
    protected int getCapacity(int index, ItemResource resource) {
        return Math.min(slotLimit.applyAsInt(index), super.getCapacity(index, resource));
    }

    @Override
    protected void onContentsChanged(int index, ItemStack previousContents) {
        onChanged.accept(index);
    }

    public int getSlots() {
        return size();
    }

    /** The live stack in a slot, like the old handler: changing it changes the inventory (call the machine's setChanged). */
    public ItemStack getStackInSlot(int slot) {
        return stacks.get(slot);
    }

    public void setStackInSlot(int slot, ItemStack stack) {
        set(slot, ItemResource.of(stack), stack.getCount());
    }

    /** Inserts as the slot allows; returns what didn't fit. */
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        try (Transaction tx = Transaction.openRoot()) {
            int inserted = insert(slot, ItemResource.of(stack), stack.getCount(), tx);
            if (!simulate) {
                tx.commit();
            }
            return stack.copyWithCount(stack.getCount() - inserted);
        }
    }

    /** Takes up to {@code amount} from a slot; returns what was taken. */
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        ItemStack inSlot = getStackInSlot(slot);
        if (inSlot.isEmpty() || amount <= 0) {
            return ItemStack.EMPTY;
        }
        try (Transaction tx = Transaction.openRoot()) {
            int extracted = extract(slot, ItemResource.of(inSlot), amount, tx);
            ItemStack result = inSlot.copyWithCount(extracted);
            if (!simulate) {
                tx.commit();
            }
            return result;
        }
    }

    /** Drops every item into the world, e.g. when the machine is broken. */
    public void dropAll(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos) {
        net.minecraft.world.Containers.dropContents(level, pos, stacks);
    }

    public void save(ValueOutput output, String key) {
        serialize(output.child(key));
    }

    /** Reads the current format, or the old ItemStackHandler one. */
    public void load(ValueInput input, String key) {
        input.child(key).ifPresent(child -> {
            deserialize(child);
            for (ItemStackWithSlot saved : child.listOrEmpty("Items", ItemStackWithSlot.CODEC)) {
                if (saved.slot() >= 0 && saved.slot() < size()) {
                    stacks.set(saved.slot(), saved.stack());
                }
            }
        });
    }
}
