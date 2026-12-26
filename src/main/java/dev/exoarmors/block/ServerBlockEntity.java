package dev.exoarmors.block;

import dev.exoarmors.*;
import dev.exoarmors.compat.MaterialSource;
import dev.exoarmors.data.*;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper;

/** Energia, dono e as funcoes do Jervis compradas neste servidor. */
public class ServerBlockEntity extends BlockEntity {
    public final ExoEnergy energy = new ExoEnergy(() -> ExoConfig.get(ExoConfig.SERVER_CAPACITY), true, false, this::setChanged);
    public final Owner owner = new Owner(); public int fns; public boolean on;
    /** Range Boosters instalados, e quantos a energia sustenta agora. */
    public int boosters, live; private int cost; /** Gasto por tick agora. */ public int spend; private long priced = -1000;
    /** Quantas maquinas estao na mesma rede; o cliente acende um led para cada. */
    public int nodes;
    /** Cliente: abertura da porta, 0 a 1. */
    public float door, lastDoor = -1; /** A porta esta parada. */ public boolean still;
    private final ExoNet.Cache net = new ExoNet.Cache(); private int shown = -1;
    public ServerBlockEntity(BlockPos p, BlockState s) { super(Reg.SERVER_BE.get(), p, s); }
    public ExoNet.View view() { return net.get((ServerLevel) level, worldPosition); }
    public void sync() { setChanged(); if (!(level instanceof ServerLevel l)) return; ServerData.get(l.getServer()).put(GlobalPos.of(l.dimension(), worldPosition), owner, fns, live, on); l.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3); }

    private GlobalPos home; private boolean checked;
    void tick() {
        if (!checked) { checked = true; home = Moved.arrive(this, home); }
        ExoNet.View v = view(); ExoNet.feed((ServerLevel) level, worldPosition, v, energy, ExoConfig.get(ExoConfig.CABLE_RATE));
        int base = ExoConfig.get(ExoConfig.SERVER_COST), was = live; if (level.getGameTime() - priced > 100 || level.getGameTime() < priced) { priced = level.getGameTime(); cost = Signal.cost(boosters, level.getServer().levelKeys()); }
        int full = base + cost; energy.spare(full); if (live != boosters && energy.getEnergyStored() >= Math.min(energy.getMaxEnergyStored() / 2, full * 100L)) live = boosters; // so liga com folga, para o sinal nao piscar
        if (live > 0 && !energy.use(full)) live = 0; boolean now = live > 0 || energy.use(base), dirty = now != on || live != was; on = now; int s = !on ? 0 : live > 0 ? full : base; dirty |= s != spend; spend = s;
        if (level.getGameTime() % 20 != 0 && !dirty) return; int n = v.benches().size() + v.docks().size() + v.racks().size() + v.fabs().size(), pct = energy.getEnergyStored() / Math.max(1, energy.getMaxEnergyStored() / 100);
        dirty |= owner.refresh() | n != nodes | pct != shown; nodes = n; shown = pct; if (dirty) sync();
    }
    /** Instala um Range Booster do jogador, ou devolve o ultimo. Verdade se mudou algo. */
    public boolean boost(ServerPlayer p, boolean add) {
        if (!owner.check(p)) return false;
        if (add) { if (boosters >= Signal.MAX) { tell(p, "booster_full"); return false; } if (!p.isCreative() && ContainerHelper.clearOrCountMatchingItems(p.getInventory(), s -> s.is(Reg.BOOSTER.get()), 1, false) == 0) { tell(p, "booster_none"); return false; } }
        else { if (boosters <= 0) return false; ItemStack s = new ItemStack(Reg.BOOSTER.get()); if (!p.isCreative() && !p.getInventory().add(s)) p.drop(s, false); }
        boosters += add ? 1 : -1; live = Math.min(live, boosters); priced = -1000; sync(); level.playSound(null, worldPosition, add ? SoundEvents.BEACON_POWER_SELECT : SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, .6f, 1.3f);
        p.displayClientMessage(Component.translatable("message.exoarmors.server.boosters", boosters, Signal.MAX).withColor(0xFFD27A), true); if (add && boosters == Signal.MAX) Awards.give(p, "booster"); return true;
    }
    /** Compra uma funcao. Dados do jogador, energia do servidor e itens da mochila ou das bancadas da rede. */
    public void unlock(ServerPlayer p, int id) {
        if (id < 0 || id >= JervisFn.values().length || !owner.check(p)) return; JervisFn f = JervisFn.values()[id]; if (f.in(fns)) return; if (!f.open(fns)) { tell(p, "parents"); return; }
        if (!p.isCreative()) {
            PlayerData d = Research.of(p); if (d.data[3] < f.data) { tell(p, "data"); return; } if (energy.getEnergyStored() < f.energy) { tell(p, "energy"); return; }
            List<MaterialSource> src = sources(p); for (ItemStack i : f.items()) if (count(src, i.getItem()) < i.getCount()) { tell(p, "materials"); return; }
            for (ItemStack i : f.items()) { int left = i.getCount(); for (MaterialSource s : src) { if (left <= 0) break; left -= s.extract(i.getItem(), left); } }
            d.data[3] -= f.data; energy.use(f.energy); Net.syncData(p);
        }
        fns |= f.bit(); sync(); boolean feat = f == JervisFn.CORE; level.playSound(null, worldPosition, feat ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : Reg.JERVIS_ON.get(), SoundSource.BLOCKS, .6f, feat ? 1.2f : 1.15f); // a fanfarra e da primeira; a da ultima vem com o aviso da propria conquista
        p.displayClientMessage(Component.translatable("message.exoarmors.server.unlocked", f.title()).withColor(0xFFD27A), true); if (f == JervisFn.CORE) Awards.give(p, "server"); if (fns == JervisFn.ALL) Awards.give(p, "server_full"); JervisServer.link(p);
    }
    private List<MaterialSource> sources(ServerPlayer p) { List<MaterialSource> l = new ArrayList<>(); l.add(MaterialSource.of(new PlayerMainInvWrapper(p.getInventory()))); for (BenchBlockEntity b : view().benches()) l.add(MaterialSource.of(new net.neoforged.neoforge.items.wrapper.RangedWrapper(b.items, 0, BenchBlockEntity.INPUTS))); return l; }
    private static int count(List<MaterialSource> src, Item i) { it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap<Item> m = new it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap<>(); src.forEach(s -> s.collect(m)); return m.getInt(i); }
    private static void tell(ServerPlayer p, String k) { p.displayClientMessage(Component.translatable("message.exoarmors.fail." + k).withColor(0xFF6B5A), true); }

    /** O retrato da rede para o painel da tela, e quantos itens de cada custo o jogador tem ao alcance. */
    public Net.ServerView panel(ServerPlayer p) {
        ExoNet.View v = view(); List<Net.Node> l = new ArrayList<>();
        for (BenchBlockEntity b : v.benches()) l.add(new Net.Node(0, b.getBlockPos(), "", b.energy.getEnergyStored(), b.energy.getMaxEnergyStored(), b.queue().stream().map(Net.Step::out).limit(6).toList(), b.state(), b.progress()));
        for (FabBlockEntity f : v.fabs()) l.add(new Net.Node(1, f.getBlockPos(), String.valueOf(f.tier()), f.energy.getEnergyStored(), f.energy.getMaxEnergyStored(), f.job.isEmpty() ? List.of() : List.of(f.job), f.job.isEmpty() ? 0 : 1, f.done));
        for (DockBlockEntity d : v.docks()) { boolean see = d.owner.allows(p); List<ItemStack> s = new ArrayList<>(); int low = 100; if (see) for (int b = 0; b < d.bays && s.size() < 6; b++) if (d.pieces(b) > 0) { s.add(d.face(b).copy()); low = Math.min(low, d.percent(b)); } l.add(new Net.Node(d.nano() ? 3 : 2, d.getBlockPos(), d.name, d.energy.getEnergyStored(), d.energy.getMaxEnergyStored(), s, !see ? 3 : d.mode != 0 ? 1 : s.isEmpty() ? 0 : low < 100 ? 2 : 0, s.isEmpty() ? 0 : low / 100f)); }
        for (RackBlockEntity r : v.racks()) { boolean see = r.owner.allows(p); List<ItemStack> s = new ArrayList<>(); if (see) for (int i = 0; i < 4 && s.isEmpty(); i++) if (!r.items.getStackInSlot(i).isEmpty()) s.add(r.items.getStackInSlot(i).copy()); l.add(new Net.Node(4, r.getBlockPos(), "", r.energy.getEnergyStored(), r.energy.getMaxEnergyStored(), s, !see ? 3 : 0, 0)); }
        List<MaterialSource> src = sources(p); Map<Item, Integer> have = new HashMap<>(); for (JervisFn f : JervisFn.values()) for (ItemStack i : f.items()) have.computeIfAbsent(i.getItem(), k -> count(src, k)); return new Net.ServerView(worldPosition, l, have);
    }

    @Override protected void collectImplicitComponents(DataComponentMap.Builder b) { super.collectImplicitComponents(b); if (fns != 0) b.set(Reg.JERVIS_FNS.get(), fns); }
    @Override protected void applyImplicitComponents(DataComponentInput in) { super.applyImplicitComponents(in); int old = in.getOrDefault(Reg.JERVIS_FNS.get(), 0); fns = old & JervisFn.ALL; boosters = Math.max(boosters, JervisFn.boosters(old)); }
    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) { super.saveAdditional(t, r); t.putInt("energy", energy.getEnergyStored()); t.putInt("fns", fns); t.putInt("boosters", boosters); t.putInt("live", live); owner.save(t); if (home != null) t.put("home", Moved.write(home)); }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) { super.loadAdditional(t, r); home = Moved.read(t.get("home")); energy.set(t.getInt("energy")); int old = t.getInt("fns"); fns = old & JervisFn.ALL; boosters = t.contains("boosters") ? t.getInt("boosters") : JervisFn.boosters(old); live = t.getInt("live"); owner.load(t); if (t.contains("nodes")) { nodes = t.getInt("nodes"); on = t.getBoolean("on"); spend = t.getInt("spend"); } }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider r) { CompoundTag t = saveCustomOnly(r); t.putInt("nodes", nodes); t.putBoolean("on", on); t.putInt("spend", spend); return t; }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
