package dev.exoarmors.block;

import dev.exoarmors.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Queima combustivel de fornalha: energia inicial para quem joga sem outros mods tecnicos. */
public class GeneratorBlockEntity extends BlockEntity implements MenuProvider {
    public final ExoEnergy energy = new ExoEnergy(() -> 50_000, false, true, this::setChanged);
    public final ItemStackHandler items = new ItemStackHandler(1) {
        @Override protected void onContentsChanged(int s) { setChanged(); }
        @Override public boolean isItemValid(int s, ItemStack st) { return st.getBurnTime(null) > 0; }
    };
    private int burn, burnMax;
    public final ContainerData sync = new ContainerData() {
        public int get(int i) { return switch (i) { case 0 -> energy.getEnergyStored() & 0xFFFF; case 1 -> burn; default -> burnMax; }; }
        public void set(int i, int v) {}
        public int getCount() { return 3; }
    };
    public GeneratorBlockEntity(BlockPos p, BlockState s) { super(Reg.GENERATOR_BE.get(), p, s); }

    void tick() {
        boolean was = burn > 0;
        int rate = ExoConfig.get(ExoConfig.GENERATOR_RATE);
        if (burn <= 0 && energy.getEnergyStored() < energy.getMaxEnergyStored()) {
            ItemStack f = items.getStackInSlot(0);
            int t = f.getBurnTime(null);
            if (t > 0) {
                ItemStack rest = f.getCraftingRemainingItem();
                burn = burnMax = t;
                if (f.getCount() == 1 && !rest.isEmpty()) items.setStackInSlot(0, rest); else items.extractItem(0, 1, false);
            }
        }
        if (burn > 0) { burn--; energy.insert(rate, false); }
        if (was != burn > 0) level.setBlock(worldPosition, getBlockState().setValue(GeneratorBlock.LIT, burn > 0), 3);
        if (energy.getEnergyStored() > 0) for (Direction d : Direction.values()) {
            IEnergyStorage n = level.getCapability(Capabilities.EnergyStorage.BLOCK, worldPosition.relative(d), d.getOpposite());
            if (n != null && n.canReceive()) energy.use(n.receiveEnergy(Math.min(energy.getEnergyStored(), rate * 8), false));
        }
    }
    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.saveAdditional(t, r);
        t.putInt("energy", energy.getEnergyStored()); t.putInt("burn", burn); t.putInt("burnMax", burnMax); t.put("items", items.serializeNBT(r));
    }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r);
        energy.set(t.getInt("energy")); burn = t.getInt("burn"); burnMax = t.getInt("burnMax"); items.deserializeNBT(r, t.getCompound("items"));
    }
    @Override public Component getDisplayName() { return Component.translatable("block.exoarmors.steam_generator"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) { return new GeneratorMenu(id, inv, worldPosition, items, sync); }
}
