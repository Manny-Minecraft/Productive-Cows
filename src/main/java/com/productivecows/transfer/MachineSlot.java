package com.productivecows.transfer;

import net.neoforged.neoforge.transfer.item.ResourceHandlerSlot;

/** A menu slot showing one slot of a machine inventory. */
public class MachineSlot extends ResourceHandlerSlot {
    public MachineSlot(MachineItems items, int index, int x, int y) {
        super(items, items::set, index, x, y);
    }
}
