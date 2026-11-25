package com.productivecows.transfer;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;

/**
 * A machine energy buffer on NeoForge's transfer API, with the EnergyStorage-style methods the machines use.
 * It keeps the machines' own save key ("Energy"), so old worlds keep their stored RF.
 */
public class MachineEnergy extends SimpleEnergyHandler {
    private final Runnable onChanged;

    public MachineEnergy(int capacity, int maxInsert, int maxExtract, Runnable onChanged) {
        super(capacity, maxInsert, maxExtract);
        this.onChanged = onChanged;
    }

    @Override
    protected void onEnergyChanged(int previousAmount) {
        onChanged.run();
    }

    public int getEnergyStored() {
        return getAmountAsInt();
    }

    public int getMaxEnergyStored() {
        return getCapacityAsInt();
    }

    public void setEnergy(int amount) {
        set(Math.max(0, Math.min(getMaxEnergyStored(), amount)));
    }

    public void addEnergy(int amount) {
        setEnergy(getEnergyStored() + amount);
    }

    public void consumeEnergy(int amount) {
        setEnergy(getEnergyStored() - amount);
    }

    public void save(ValueOutput output, String key) {
        output.putInt(key, getEnergyStored());
    }

    public void load(ValueInput input, String key) {
        setEnergy(input.getIntOr(key, 0));
    }
}
