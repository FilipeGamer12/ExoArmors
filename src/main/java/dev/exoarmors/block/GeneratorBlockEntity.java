package dev.exoarmors.block;

import dev.exoarmors.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.*;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;

/** Queima combustivel de fornalha: energia inicial para quem joga sem outros mods tecnicos. So queima quando a energia cabe, e reparte o que tem entre os vizinhos. */
public class GeneratorBlockEntity extends BlockEntity implements MenuProvider {
    /** Situacao mostrada na tela. */
    public static final int EMPTY = 0, BURNING = 1, FULL = 2;
    /** Ticks que o fogo continua aceso com o deposito cheio: sem isso, um consumo pequeno faria o bloco piscar. */
    private static final int LINGER = 80, GAUGE = 32;
    /** Do MK1 ao MK4: cada nivel tem uma vaga de combustivel a mais. */
    public final int tier = GeneratorBlock.tier(getBlockState());
    public final ExoEnergy energy = new ExoEnergy(() -> ExoConfig.get(ExoConfig.GENERATOR_CAPACITIES[tier - 1]), false, true, this::touched);
    public final ItemStackHandler items = new ItemStackHandler(tier) {
        @Override public void deserializeNBT(HolderLookup.Provider r, CompoundTag t) { // salvo por um nivel com menos vagas: as novas nascem vazias
            super.deserializeNBT(r, t); if (stacks.size() == tier) return; var old = stacks; stacks = NonNullList.withSize(tier, ItemStack.EMPTY); for (int i = 0; i < Math.min(tier, old.size()); i++) stacks.set(i, old.get(i));
        }
        @Override protected void onContentsChanged(int s) { setChanged(); }
        @Override public boolean isItemValid(int s, ItemStack st) { return fuel(st) > 0; }
    };
    /** Vaga que carrega uma peca de armadura ou qualquer item com energia. */
    public final ItemStackHandler cell = new ItemStackHandler(1) {
        @Override protected void onContentsChanged(int s) { setChanged(); }
        @Override public boolean isItemValid(int s, ItemStack st) { IEnergyStorage e = st.getCapability(Capabilities.EnergyStorage.ITEM); return e != null && e.canReceive(); }
        @Override public int getSlotLimit(int s) { return 1; }
    };
    /** Do MK2 em diante: um Abafador instalado aqui cala o gerador. */
    public final ItemStackHandler mods = new ItemStackHandler(1) {
        @Override protected void onContentsChanged(int s) { setChanged(); boolean q = !getStackInSlot(0).isEmpty(); if (q != quiet) { quiet = q; if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS); } }
        @Override public boolean isItemValid(int s, ItemStack st) { return tier > 1 && muffler(st); }
        @Override public int getSlotLimit(int s) { return 1; }
    };
    private boolean quiet;
    static boolean muffler(ItemStack s) { return s.getItem() instanceof dev.exoarmors.item.ModuleItem m && m.module == dev.exoarmors.data.SuitModule.MUFFLER; }
    /** O que funis e tubos enxergam: nao levam embora o combustivel, so o balde vazio e o item ja carregado. */
    public final IItemHandler port = new CombinedInvWrapper(items, cell) {
        @Override public ItemStack extractItem(int s, int n, boolean sim) {
            ItemStack st = getStackInSlot(s); if (s < tier ? fuel(st) > 0 : !charged(st)) return ItemStack.EMPTY; return super.extractItem(s, n, sim);
        }
    };
    private int burn, burnMax, idle, made, rate, clock; private boolean fire;
    private BlockCapabilityCache<IEnergyStorage, Direction>[] around;
    /** Cliente: ponteiro do manometro, de 0 a GAUGE, e o movimento do volante. */
    private int gauge, beat; public float needle = -1, spin, spinOld, speed;

    public final ContainerData sync = new ContainerData() { // cada valor vai em duas metades: o jogo manda so 16 bits por vez
        public int get(int i) { int v = switch (i / 2) { case 0 -> energy.getEnergyStored(); case 1 -> energy.getMaxEnergyStored(); case 2 -> burn / GeneratorBlock.pace(tier); case 3 -> burnMax / GeneratorBlock.pace(tier); case 4 -> rate; default -> status(); }; return i % 2 == 0 ? v & 0xFFFF : v >>> 16; }
        public void set(int i, int v) {}
        public int getCount() { return GeneratorMenu.DATA; }
    };
    public GeneratorBlockEntity(BlockPos p, BlockState s) { super(Reg.GENERATOR_BE.get(), p, s); }

    static int fuel(ItemStack s) { return s.isEmpty() ? 0 : s.getBurnTime(null); }
    static boolean charged(ItemStack s) { IEnergyStorage e = s.getCapability(Capabilities.EnergyStorage.ITEM); return e == null || e.getEnergyStored() >= e.getMaxEnergyStored(); }
    /** A energia muda a cada tick: basta marcar para salvar, sem avisar os vizinhos. */
    private void touched() { if (level != null) level.blockEntityChanged(worldPosition); }
    public int status() { if (fire) return BURNING; if (burn > 0) return FULL; for (int i = 0; i < tier; i++) if (fuel(items.getStackInSlot(i)) > 0) return FULL; return EMPTY; }

    // ------------------------------------------------------------------ servidor
    void tick() {
        int make = ExoConfig.get(ExoConfig.GENERATOR_RATES[tier - 1]), max = energy.getMaxEnergyStored(); boolean room = energy.room() >= Math.min(make, max);
        int pace = GeneratorBlock.pace(tier), got = 0; while (room && got < pace && (burn > 0 || ignite())) { int k = Math.min(burn, pace - got); burn -= k; got += k; } // os niveis mais altos queimam mais depressa
        if (fire = got > 0) { made += energy.insert((int) Math.ceil((double) make * got / pace), false); idle = 0; } else idle++;
        charge(Math.max(make * 8, max / 20)); emit(Math.max(make * 8, max / 20));
        if (++clock >= 20) { clock = 0; rate = Math.round(made / 20f); made = 0; } // media do ultimo segundo
        boolean lit = getBlockState().getValue(GeneratorBlock.LIT), want = fire || lit && status() == FULL && idle < LINGER; if (lit != want) level.setBlock(worldPosition, getBlockState().setValue(GeneratorBlock.LIT, want), 3);
        int g = Math.round((float) GAUGE * energy.getEnergyStored() / max); if (g != gauge && clock % 10 == 0) { gauge = g; level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS); }
    }
    private boolean ignite() {
        for (int i = 0; i < tier; i++) {
            ItemStack f = items.getStackInSlot(i); int t = fuel(f); if (t <= 0) continue; ItemStack rest = f.getCraftingRemainingItem(); burn = burnMax = t;
            if (f.getCount() == 1) items.setStackInSlot(i, rest); else { items.extractItem(i, 1, false); if (!rest.isEmpty()) Block.popResource(level, worldPosition.above(), rest); } return true;
        } return false;
    }
    private void charge(int max) {
        ItemStack s = cell.getStackInSlot(0); if (s.isEmpty() || energy.getEnergyStored() <= 0) return; IEnergyStorage e = s.getCapability(Capabilities.EnergyStorage.ITEM); if (e == null) return;
        int n = e.receiveEnergy(Math.min(max, energy.getEnergyStored()), false); if (n > 0) { energy.use(n); touched(); if (charged(s)) setChanged(); }
    }
    /** Troca de nivel no lugar: a energia, o fogo e os itens passam para o novo. */
    CompoundTag empty() { CompoundTag t = saveWithoutMetadata(level.registryAccess()); for (int i = 0; i < tier; i++) items.setStackInSlot(i, ItemStack.EMPTY); cell.setStackInSlot(0, ItemStack.EMPTY); mods.setStackInSlot(0, ItemStack.EMPTY); return t; }
    /** Um vizinho mudou: procura as tomadas de novo. O jogo so avisa sozinho no caso de blocos que guardam dados. */
    void look() { around = null; }
    /** Reparte entre os vizinhos: quem pede pouco e atendido primeiro e o resto se divide por igual. As tomadas deles ficam guardadas. */
    @SuppressWarnings("unchecked") private void emit(int max) {
        int left = Math.min(max, energy.getEnergyStored()); if (left <= 0 || !(level instanceof ServerLevel l)) return;
        if (around == null) { around = new BlockCapabilityCache[6]; for (Direction d : Direction.values()) around[d.ordinal()] = BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, l, worldPosition.relative(d), d.getOpposite()); }
        IEnergyStorage[] to = new IEnergyStorage[6]; int[] want = new int[6]; int n = 0;
        for (int i = 0; i < 6; i++) { IEnergyStorage e = around[i].getCapability(); int w = e != null && e.canReceive() ? e.receiveEnergy(left, true) : 0; if (w > 0) { to[n] = e; want[n++] = w; } }
        while (n > 0 && left > 0) {
            int k = 0; for (int i = 1; i < n; i++) if (want[i] < want[k]) k = i; int sent = to[k].receiveEnergy(Math.min(want[k], (left + n - 1) / n), false); energy.use(Math.min(sent, energy.getEnergyStored())); left -= sent; n--; to[k] = to[n]; want[k] = want[n];
        }
    }
    /** Para o comparador: quanto combustivel falta repor. */
    int signal() { return ItemHandlerHelper.calcRedstoneFromInventory(items); }

    // ------------------------------------------------------------------ cliente
    /** O volante ganha e perde velocidade aos poucos; a cada meia volta o cilindro solta vapor. */
    void animate() {
        boolean lit = getBlockState().getValue(GeneratorBlock.LIT); speed += ((lit ? 1 : 0) - speed) * (lit ? .05f : .03f); if (speed < .01f) { speed = 0; spinOld = spin; beat = 99; return; }
        spinOld = spin; spin += speed * .26f; if (tier > 1 && lit && !quiet && ++beat > 34) { beat = 0; GeneratorBlock.hum(level, worldPosition, tier, speed); } int a = (int) (spinOld / Math.PI), b = (int) (spin / Math.PI); if (a != b && lit && tier < 3) GeneratorBlock.puff(level, worldPosition, getBlockState(), speed, b % 2 == 0);
        if (spin > 200 * Math.PI) { spin -= (float) (200 * Math.PI); spinOld -= (float) (200 * Math.PI); }
    }
    public float gauge() { return gauge / (float) GAUGE; }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider r) { CompoundTag t = new CompoundTag(); t.putByte("gauge", (byte) gauge); t.putBoolean("quiet", quiet); return t; }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.saveAdditional(t, r);
        t.putInt("energy", energy.getEnergyStored()); t.putInt("burn", burn); t.putInt("burnMax", burnMax); t.put("items", items.serializeNBT(r)); t.put("cell", cell.serializeNBT(r)); if (quiet) t.put("mods", mods.serializeNBT(r));
    }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r); if (t.contains("gauge")) { gauge = t.getByte("gauge"); quiet = t.getBoolean("quiet"); return; }
        energy.set(t.getInt("energy")); burn = t.getInt("burn"); burnMax = t.getInt("burnMax"); items.deserializeNBT(r, t.getCompound("items")); cell.deserializeNBT(r, t.getCompound("cell")); mods.deserializeNBT(r, t.getCompound("mods")); quiet = !mods.getStackInSlot(0).isEmpty();
        gauge = Math.round((float) GAUGE * energy.getEnergyStored() / energy.getMaxEnergyStored());
    }
    @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) { return new GeneratorMenu(id, inv, worldPosition, tier, items, cell, mods, sync, this); }
}
