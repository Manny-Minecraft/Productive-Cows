package com.productivecows.block.entity;

import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Item handler exposed to hoppers and pipes. Insertion goes through the machine's own
 * handler (which already validates slots); extraction is limited to the output slots,
 * so automation cannot pull parents, input buckets or upgrades out of a machine.
 * Menus keep using the machine's handler directly, so players can still take any item.
 */
public class AutomationItemHandler extends DelegatingResourceHandler<ItemResource> {

    private final int[] outputSlots;

    public AutomationItemHandler(ResourceHandler<ItemResource> inner, int... outputSlots) {
        super(inner);
        this.outputSlots = outputSlots;
    }

    private boolean isOutput(int slot) {
        for (int output : outputSlots) {
            if (output == slot) {
                return true;
            }
        }
        return false;
    }

    @Override
    public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
        return isOutput(index) ? super.extract(index, resource, amount, transaction) : 0;
    }

    @Override
    public int extract(ItemResource resource, int amount, TransactionContext transaction) {
        int extracted = 0;
        for (int slot : outputSlots) {
            if (extracted >= amount) {
                break;
            }
            if (resource.equals(getResource(slot))) {
                extracted += super.extract(slot, resource, amount - extracted, transaction);
            }
        }
        return extracted;
    }
}
