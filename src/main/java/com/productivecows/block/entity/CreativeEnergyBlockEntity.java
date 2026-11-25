package com.productivecows.block.entity;

import com.productivecows.ProductiveCows;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;

/** Pushes as much RF as each neighbour accepts every tick, and gives any amount to whoever pulls. */
public class CreativeEnergyBlockEntity extends BlockEntity {

    private static final EnergyHandler INFINITE = new EnergyHandler() {
        @Override
        public long getAmountAsLong() {
            return Long.MAX_VALUE;
        }

        @Override
        public long getCapacityAsLong() {
            return Long.MAX_VALUE;
        }

        @Override
        public int insert(int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            return Math.max(0, amount);
        }
    };

    private final NeighborCapabilities<EnergyHandler> neighbors = new NeighborCapabilities<>(Capabilities.Energy.BLOCK);

    public CreativeEnergyBlockEntity(BlockPos pos, BlockState state) {
        super(ProductiveCows.CREATIVE_ENERGY_BE.get(), pos, state);
    }

    public EnergyHandler getEnergyStorageCapability() {
        return INFINITE;
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        for (Direction side : Direction.values()) {
            EnergyHandler target = neighbors.get(serverLevel, worldPosition, side);
            if (target != null) {
                com.productivecows.transfer.Transfers.giveEnergy(target, Integer.MAX_VALUE);
            }
        }
    }
}
