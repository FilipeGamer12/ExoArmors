package dev.exoarmors.block;

import java.util.function.IntSupplier;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** Buffer de FE com capacidade lida da config. */
public class ExoEnergy implements IEnergyStorage {
    private int stored;
    private final IntSupplier capacity;
    private final boolean input, output;
    private final Runnable changed;
    /** Quanto cabe alem da capacidade: o gasto do proximo tick. Com isso, uma maquina que gasta sem parar e esta bem abastecida aparece cheia, e nao sempre um pouco abaixo. */
    private int spare;
    public void spare(int v) { spare = Math.max(0, v); }
    public int room() { return Math.max(0, (int) Math.min(Integer.MAX_VALUE, (long) getMaxEnergyStored() + spare) - stored); }

    public ExoEnergy(IntSupplier capacity, boolean input, boolean output, Runnable changed) {
        this.capacity = capacity; this.input = input; this.output = output; this.changed = changed;
    }
    public void set(int v) { stored = Math.max(0, v); }
    public int insert(int amount, boolean sim) {
        int n = Math.max(0, Math.min(amount, room()));
        if (!sim && n > 0) { stored += n; changed.run(); }
        return n;
    }
    public boolean use(int amount) {
        if (stored < amount) return false;
        if (amount > 0) { stored -= amount; changed.run(); }
        return true;
    }
    @Override public int receiveEnergy(int a, boolean sim) { return input ? insert(a, sim) : 0; }
    @Override public int extractEnergy(int a, boolean sim) {
        if (!output) return 0;
        int n = Math.max(0, Math.min(a, stored));
        if (!sim) use(n);
        return n;
    }
    @Override public int getEnergyStored() { return Math.min(stored, getMaxEnergyStored()); }
    @Override public int getMaxEnergyStored() { return capacity.getAsInt(); }
    @Override public boolean canExtract() { return output; }
    @Override public boolean canReceive() { return input; }
}
