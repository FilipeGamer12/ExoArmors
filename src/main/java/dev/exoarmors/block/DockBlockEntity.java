package dev.exoarmors.block;

import dev.exoarmors.*;
import dev.exoarmors.data.*;
import dev.exoarmors.item.ExoArmorItem;
import dev.exoarmors.net.Net;
import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Estoque de ate 10 armaduras (vagas de 4 pecas), elevador central e bracos de montagem. */
public class DockBlockEntity extends BlockEntity {
    public static final int BAYS = 10, START = 2;
    /** Linha do tempo em ticks, por slot (0 cabeca .. 3 pes). As pecas ficam na doca ate o instante exato do encaixe. */
    public static final int DRESS = 1, UNDRESS = 2, PACK = 3, PAINT = 4, ABSORB = 5, ABSORB_END = 52, CARRY = 26, STOW = 20;
    public static final int[] LOCK = {120, 94, 68, 42}, RELEASE = {28, 60, 92, 124};
    public static final int DRESS_END = 146, UNDRESS_END = 172, PACK_END = 58, PAINT_AT = 84, PAINT_END = 112;
    /** Ao retirar, a peca espera presa ao corpo ate a doca confirmar a troca, e so entao o braco a leva. */
    public static final int HANDOVER = 3;
    /** Tempos de cada jeito de vestir. nos instantes lock e release o servidor troca a peca; os bracos se organizam em volta deles. */
    public record Times(int[] lock, int[] release, int dress, int undress, int carry, int stow) {}
    /** Doca MK2, Doca MK3 com os dois bracos, e nanobos da MK4. */
    private static final Times CLASSIC = new Times(LOCK, RELEASE, DRESS_END, UNDRESS_END, CARRY, STOW), FAST = new Times(new int[]{78, 64, 46, 22}, new int[]{12, 24, 52, 78}, 92, 100, 12, 10), /** MK2.5: tudo de uma vez, dentro da maleta que um so braco leva. */
        BAG = new Times(new int[]{30, 30, 30, 30}, new int[]{26, 26, 26, 26}, 104, 104, 26, 20), NANO = new Times(new int[]{52, 42, 32, 22}, new int[]{10, 16, 22, 28}, 78, 66, 12, 10);
    public boolean nano() { return getBlockState().getBlock() instanceof DockBlock b && b.nano; }
    /** A armadura em movimento e feita de nanobos: nada de bracos. */
    public boolean bots;
    /** A armadura em movimento e a MK2.5: um braco, uma maleta. */
    public boolean bag; public Paint bagPaint;
    public Times times() { return bag ? BAG : !nano() ? CLASSIC : bots ? NANO : FAST; }
    /** Nome dado pelo dono; vazio usa o do bloco. */
    public String name = "";
    /** De onde os nanobos vem quando o jogador guarda a MK4 a distancia. */
    public Vec3 source = Vec3.ZERO;
    /** Forma que a MK4 vai receber junto da pintura; nulo para so pintar. */
    public String design;

    public final ExoEnergy energy = new ExoEnergy(() -> ExoConfig.get(nano() ? ExoConfig.NANO_DOCK_CAPACITY : ExoConfig.DOCK_CAPACITY), true, false, this::setChanged);
    /** Slot = vaga * 4 + (0 cabeca .. 3 pes). */
    public final ItemStackHandler items = new ItemStackHandler(BAYS * 4) {
        @Override protected void onContentsChanged(int s) { sync(); }
        @Override public int getSlotLimit(int s) { return 1; }
        @Override public boolean isItemValid(int s, ItemStack st) { return mode == 0 && s / 4 < bays && takes(st) && st.getItem() instanceof ExoArmorItem a && slot(a.getEquipmentSlot()) == s % 4; }
        @Override public ItemStack extractItem(int s, int n, boolean sim) { return mode == 0 ? super.extractItem(s, n, sim) : ItemStack.EMPTY; }
    };
    private static boolean is4(SuitType t) { return t != null && (t == SuitType.MK4 || t.tier >= 4); }
    /** A MK4 e feita de nanobos: so a Doca MK3 sabe guarda-la. */
    public boolean takes(ItemStack s) { return nano() || !is4(Suit.type(s)); }
    public int bays = START, selected;
    public final Owner owner = new Owner();
    /** Visao para canos e redes: trancada, ninguem poe nem tira pecas por fora. */
    public final net.neoforged.neoforge.items.IItemHandler automation = new Guarded(items, owner);
    /** Modo exibicao: a armadura selecionada fica erguida no elevador. */
    public boolean display;
    /** Bau pronto no elevador, com as pecas da vaga selecionada. */
    public boolean crate, linked;
    /** Sequencia em andamento, sincronizada com o cliente. */
    public int mode, moving; public long begun, pulse;
    public Paint paint;
    private int shownEnergy;
    private UUID wearer, waiting, painter; private long waitUntil; private boolean checked; private GlobalPos home;
    private final ExoNet.Cache net = new ExoNet.Cache();
    /** Giro da tela em repouso: voltada para quem esta na frente da doca. */
    public static final float FRONT = 24;
    /** Cliente: porta (0-1), elevador (0-1) e o que esta nele (0 nada, 1 armadura, 2 bau). */
    public float door, lift, lastTime = -1, turn = FRONT; public int shown, shownBay;
    /** Cliente: posicao suavizada da garra de cada braco. */
    public final float[][] arms = new float[4][];

    public DockBlockEntity(BlockPos p, BlockState s) { super(Reg.DOCK_BE.get(), p, s); }

    /** 0 = cabeca ... 3 = pes, igual a Suit.SLOTS. */
    public static int slot(EquipmentSlot s) { return 3 - s.getIndex(); }
    /** Onde o jogador fica, nas coordenadas da doca. */
    public Vec3 stand() { return Vec3.atBottomCenterOf(worldPosition).add(0, 5 / 16d, 0); }
    /** O jogador nas coordenadas da doca, que pode estar num navio. */
    private Vec3 here(net.minecraft.world.entity.player.Player p) { return dev.exoarmors.compat.Ships.inside(level, worldPosition, p.position()); }
    public ItemStack get(int bay, int i) { return items.getStackInSlot(bay * 4 + i); }
    public ItemStack cur(int i) { return get(selected, i); }
    public int pieces(int bay) { int n = 0; for (int i = 0; i < 4; i++) if (!get(bay, i).isEmpty()) n++; return n; }
    /** O peitoral define o modelo da vaga; sem ele, a primeira peca encontrada. */
    public ItemStack face(int bay) { if (!get(bay, 1).isEmpty()) return get(bay, 1); for (int i = 0; i < 4; i++) if (!get(bay, i).isEmpty()) return get(bay, i); return ItemStack.EMPTY; }
    public int percent(int bay) { long h = 0, m = 0; for (int i = 0; i < 4; i++) if (get(bay, i).getItem() instanceof ExoArmorItem a) { h += ExoArmorItem.energy(get(bay, i)); m += a.capacity(get(bay, i)); } return m == 0 ? 0 : (int) (100 * h / m); }

    /** Entrega da bancada: guarda numa vaga a peca recem-fabricada. */
    boolean receive(ItemStack s, UUID who) { if (mode != 0 || !owner.admits(who) || !(s.getItem() instanceof ExoArmorItem) || !store(s, selected)) return false; play(SoundEvents.ARMOR_EQUIP_IRON.value(), .8f, 1.2f); return true; }
    public void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    void tick() {
        ServerLevel l = (ServerLevel) level;
        if (!checked) { checked = true; DockBlock.fill(level, worldPosition); home = Moved.arrive(this, home); }
        ExoNet.View v = net.get(l, worldPosition);
        ExoNet.feed(l, worldPosition, v, energy, ExoConfig.get(ExoConfig.CABLE_RATE));
        if (linked == v.benches().isEmpty()) { linked = !linked; sync(); }
        if (l.getGameTime() % 40 == 0 && owner.refresh()) sync();
        if (mode != 0) { sequence(); return; }
        if (waiting != null) { // pediu para vestir pela tela: comeca quando subir na plataforma
            var p = level.getPlayerByUUID(waiting);
            if (p == null || level.getGameTime() > waitUntil) waiting = null;
            else if (p.onGround() && here(p).distanceToSqr(stand()) < .5) { waiting = null; start((ServerPlayer) p); return; }
        }
        if (crate && pieces(selected) == 0) setCrate(false);
        boolean dirty = false;
        for (int i = 0; i < bays * 4; i++) {
            ItemStack s = items.getStackInSlot(i);
            if (s.isEmpty()) continue;
            int n = ExoArmorItem.charge(s, Math.min(ExoConfig.get(ExoConfig.DOCK_RATE), energy.getEnergyStored()), false);
            if (n > 0) { energy.use(n); dirty = true; }
            if (s.getDamageValue() > 0 && level.getGameTime() % 20 == 0 && energy.use(500)) { s.setDamageValue(s.getDamageValue() - 1); dirty = true; } // autorreparo
        }
        if (level.getGameTime() % 20 == 0 && (dirty || energy.getEnergyStored() != shownEnergy)) { shownEnergy = energy.getEnergyStored(); sync(); }
    }

    int signal() {
        long have = 0, max = 0;
        for (int i = 0; i < 4; i++) if (cur(i).getItem() instanceof ExoArmorItem a) { have += ExoArmorItem.energy(cur(i)); max += a.capacity(cur(i)); }
        return max == 0 ? 0 : 1 + (int) (14 * have / max);
    }

    // ------------------------------------------------------------------ estoque
    /** Guarda uma peca: na vaga pedida, senao junto das irmas, senao em qualquer vaga livre. */
    public boolean store(ItemStack s, int bay) {
        if (!(s.getItem() instanceof ExoArmorItem a) || !takes(s)) return false;
        int i = slot(a.getEquipmentSlot());
        for (int pass = 0; pass < 4; pass++) for (int b = 0; b < bays; b++) {
            boolean ok = switch (pass) { case 0 -> b == bay && (pieces(b) == 0 || Suit.type(face(b)) == a.suit); case 1 -> pieces(b) > 0 && Suit.type(face(b)) == a.suit; case 2 -> pieces(b) == 0; default -> true; };
            if (ok && !(crate && b == selected) && get(b, i).isEmpty()) { items.setStackInSlot(b * 4 + i, s.copy()); return true; }
        }
        return false;
    }
    /** Vaga onde tudo que o jogador veste cabe, ou -1. */
    public int room(ServerPlayer p, java.util.function.Predicate<SuitType> which) {
        for (int pass = 0; pass < 3; pass++) for (int k = 0; k < bays; k++) {
            int b = pass == 0 ? selected : k; boolean ok = (pass != 1 || pieces(b) == 0) && !(crate && b == selected);
            for (int i = 0; i < 4; i++) { SuitType t = Suit.at(p, Suit.SLOTS[i]); if (t != null && which.test(t) && !get(b, i).isEmpty()) ok = false; }
            if (ok) return b;
        }
        return -1;
    }
    public void favorite(int b, boolean on) { for (int i = 0; i < 4; i++) { ItemStack s = get(b, i); if (s.isEmpty() || SuitServer.favorite(s) == on) continue; s = s.copy(); if (on) s.set(Reg.FAVORITE.get(), true); else s.remove(Reg.FAVORITE.get()); items.setStackInSlot(b * 4 + i, s); } }
    public void select(int b) { if (mode == 0 && !crate && b >= 0 && b < bays) { selected = b; sync(); } }
    public void toggleDisplay() { display = !display; play(Reg.HATCH.get(), .8f, 1); sync(); }
    public void deposit(ServerPlayer p) {
        int n = 0;
        for (int i = 0; i < p.getInventory().items.size(); i++) { ItemStack s = p.getInventory().getItem(i); if (mode == 0 && s.getItem() instanceof ExoArmorItem && store(s, selected)) { p.getInventory().setItem(i, ItemStack.EMPTY); n++; } }
        if (nano()) for (NanoServer.Held h : NanoServer.cores(p)) if (mode == 0 && NanoStore.of(h.stack()).count() > 0) { ItemStack c = h.stack().copy(); int k = unload(c); if (k > 0) { h.set().accept(c); n += k; } } // MK4 dentro do nucleo tambem conta
        for (int i = 0; i < p.getInventory().items.size(); i++) if (mode == 0 && p.getInventory().getItem(i).is(Reg.SUITCASE.get()) && unload(p.getInventory().getItem(i).copy()) > 0) { p.getInventory().setItem(i, ItemStack.EMPTY); n++; } // a maleta vira a armadura na vaga
        if (n == 0) tell(p, "deposit"); else play(SoundEvents.ARMOR_EQUIP_IRON.value(), 1, 1);
    }
    /** Passa as pecas do nucleo para a primeira vaga livre; devolve quantas. */
    private int unload(ItemStack core) {
        int bay = -1, n = 0; for (int k = 0; k < bays && bay < 0; k++) { int b = (selected + k) % bays; if (pieces(b) == 0 && !(crate && b == selected)) bay = b; } if (bay < 0) return 0; NanoStore s = NanoStore.of(core);
        for (int i = 0; i < 4; i++) if (!s.peek(i).isEmpty()) { items.setStackInSlot(bay * 4 + i, s.piece(i)); s = s.with(i, ItemStack.EMPTY, s.stash(i)); n++; }
        s.put(core); selected = bay; sync(); return n;
    }
    /** A maleta entra na doca: a armadura dela ocupa uma vaga, e o item deixa de existir. */
    public boolean unpack(ServerPlayer p, ItemStack c) {
        if (!ready(p)) return false; if (crate) { tell(p, "crate_up"); return false; } if (unload(c.copy()) == 0) { tell(p, "dock_full"); return false; }
        flash(); play(Reg.LOCK.get(), 1, .9f); p.displayClientMessage(Component.translatable("message.exoarmors.case.stored").withColor(SuitType.MK25.color), true); return true;
    }
    /** Botao da tela: leva a MK2.5 da vaga na maleta ou, em outra vaga, guarda a que o jogador carrega. */
    public void suitcase(ServerPlayer p) {
        if (!ready(p)) return; if (crate) { tell(p, "crate_up"); return; }
        if (Suit.type(face(selected)) == SuitType.MK25) {
            java.util.List<ItemStack> l = new java.util.ArrayList<>(); for (int i = 0; i < 4; i++) { boolean mine = Suit.type(cur(i)) == SuitType.MK25; l.add(mine ? cur(i).copy() : ItemStack.EMPTY); if (mine) items.setStackInSlot(selected * 4 + i, ItemStack.EMPTY); }
            p.getInventory().placeItemBackInInventory(CaseServer.pack(l)); flash(); play(Reg.LOCK.get(), 1, 1.2f); p.displayClientMessage(Component.translatable("message.exoarmors.case.taken").withColor(SuitType.MK25.color), true); return;
        }
        var inv = p.getInventory(); for (int i = 0; i < inv.items.size(); i++) if (inv.items.get(i).is(Reg.SUITCASE.get())) { if (unpack(p, inv.items.get(i))) inv.setItem(i, ItemStack.EMPTY); return; } tell(p, "case_none");
    }
    /** Botao da tela: usa o nucleo que o jogador carrega, na mochila ou no Curios. */
    public void carried(ServerPlayer p) {
        boolean stored = false; for (int b = 0; b < bays; b++) for (int i = 0; i < 4; i++) stored |= Suit.type(get(b, i)) == SuitType.MK4; NanoServer.Held pick = null;
        for (NanoServer.Held h : NanoServer.cores(p)) { boolean full = NanoStore.of(h.stack()).count() > 0; if (full) { pick = h; break; } if (stored && pick == null) pick = h; }
        if (pick == null) { tell(p, "no_core"); return; } ItemStack c = pick.stack().copy(); core(p, c); pick.set().accept(c);
    }
    /** Nucleo Nano na doca: descarrega a MK4 numa vaga ou, vazio, recolhe a que estiver guardada. */
    public void core(ServerPlayer p, ItemStack core) {
        if (!ready(p)) return; if (crate) { tell(p, "crate_up"); return; } if (!nano() && NanoStore.of(core).count() > 0) { tell(p, "mk4_dock"); return; }
        NanoStore s = NanoStore.of(core);
        if (s.count() == 0) {
            int bay = -1; for (int k = 0; k < bays && bay < 0; k++) { int b = (selected + k) % bays; for (int i = 0; i < 4; i++) if (Suit.type(get(b, i)) == SuitType.MK4) bay = b; }
            if (bay < 0) { tell(p, "core_empty"); return; }
            for (int i = 0; i < 4; i++) if (Suit.type(get(bay, i)) == SuitType.MK4) { s = s.with(i, get(bay, i), s.stash(i)); items.setStackInSlot(bay * 4 + i, ItemStack.EMPTY); }
            s.put(core);
        } else if (unload(core) == 0) { tell(p, "dock_full"); return; }
        s = NanoStore.of(core); flash(); play(Reg.NANO.get(), 1, 1.1f); p.displayClientMessage(Component.translatable("message.exoarmors.core." + (s.count() == 0 ? "stored" : "loaded")).withColor(0x3CFFB4), true);
    }
    public Component title() { return name.isEmpty() ? Component.translatable(nano() ? "block.exoarmors.nano_dock" : "block.exoarmors.suit_dock") : Component.literal(name); }
    /** Agachado e a distancia, com a MK4 no nucleo: os nanobos deixam o jogador e entram pelas mini portas. Falso se nao ha o que guardar. */
    boolean absorb(ServerPlayer p) {
        if (!nano()) return false; NanoServer.Held pick = null; for (NanoServer.Held h : NanoServer.cores(p)) if (NanoStore.of(h.stack()).count() > 0) { pick = h; break; } if (pick == null) return false;
        if (!ready(p)) return true; if (crate) { tell(p, "crate_up"); return true; } if (energy.getEnergyStored() < ExoConfig.get(ExoConfig.DOCK_USE_COST)) { pay(p); return true; }
        ItemStack c = pick.stack().copy(); if (unload(c) == 0) { tell(p, "dock_full"); return true; } pick.set().accept(c); pay(p); // as pecas ja estao salvas na vaga; o resto e so a cena
        mode = ABSORB; bots = true; source = here(p); begun = level.getGameTime(); play(Reg.NANO.get(), 1, .9f); play(Reg.HATCH.get(), .7f, 1.2f); p.displayClientMessage(Component.translatable("message.exoarmors.core.stored").withColor(0x3CFFB4), true); sync(); return true;
    }
    public void openScreen(ServerPlayer p) { p.openMenu(new SimpleMenuProvider((id, inv, q) -> new DockMenu(id, inv, worldPosition), title()), worldPosition); }
    public void openCrate(ServerPlayer p) { p.openMenu(new SimpleMenuProvider((id, inv, q) -> new CrateMenu(id, inv, worldPosition, this), Component.translatable("screen.exoarmors.crate")), worldPosition); }

    // ------------------------------------------------------------------ acoes
    private boolean ready(ServerPlayer p) {
        if (mode != 0) { tell(p, "busy"); return false; }
        return true;
    }
    /** Toda operacao da doca gasta energia; sem ela, nada se move. */
    public boolean pay(ServerPlayer p) {
        if (energy.use(ExoConfig.get(ExoConfig.DOCK_USE_COST))) return true;
        tell(p, linked ? "dock_energy" : "dock_offline"); return false;
    }
    private boolean occupied() { return !level.getEntitiesOfClass(LivingEntity.class, new AABB(worldPosition).inflate(-.05, 0, -.05).expandTowards(0, 1.6, 0), e -> e.isAlive() && !e.isSpectator()).isEmpty(); }

    public void pack(ServerPlayer p) {
        if (!ready(p)) return;
        if (crate) { setCrate(false); return; }
        if (pieces(selected) == 0) { tell(p, "bay_empty"); return; }
        if (occupied()) { tell(p, "step_off"); return; }
        if (!pay(p)) return;
        mode = PACK; begun = level.getGameTime(); play(Reg.HATCH.get(), .9f, .9f); sync();
    }
    private void setCrate(boolean on) {
        crate = on; if (!on) play(Reg.HATCH.get(), .8f, 1.1f);
        level.setBlock(worldPosition, getBlockState().setValue(DockBlock.CRATE, on), 3); sync();
    }
    public void paint(ServerPlayer p, Paint c) { paint(p, c, null); }
    /** Novo desenho da MK4: os nanobos desmancham e refazem a armadura no elevador. */
    public void sculpt(ServerPlayer p, Paint c, NanoDesign d) {
        if (!nano()) { tell(p, "need_nano_dock"); return; } if (Suit.type(face(selected)) != SuitType.MK4) { tell(p, "need_mk4"); return; }
        paint(p, c, d == null || d.boxes().isEmpty() ? "" : NanoDesigns.get(p.server).add(d));
    }
    /** Cores bloco a bloco da MK2 e da MK3. */
    public void skin(ServerPlayer p, Paint c, String s) { SuitType t = Suit.type(face(selected)); if (t == null || t == SuitType.MK4 || t.paint == null || !BlockPaint.valid(s)) return; paint(p, c, s); }
    private void paint(ServerPlayer p, Paint c, String design) {
        if (!ready(p)) return;
        if (crate) { tell(p, "crate_up"); return; }
        SuitType t = Suit.type(face(selected));
        if (t == null || t.paint == null) { tell(p, t == null ? "bay_empty" : "paint_mk1"); return; }
        if (occupied()) { tell(p, "step_off"); return; }
        if (!pay(p)) return;
        painter = p.getUUID(); paint = c.clean(); this.design = design; bots = nano() && t == SuitType.MK4; if (design != null) paint = paint.as(design); mode = PAINT; begun = level.getGameTime(); play(Reg.HATCH.get(), .9f, 1); sync();
    }

    /** Pedido vindo da tela: comeca ja, ou assim que o jogador subir na plataforma. */
    public void request(ServerPlayer p) {
        if (!ready(p)) return;
        if (over(p)) { start(p); return; }
        waiting = p.getUUID(); waitUntil = level.getGameTime() + 400;
        p.displayClientMessage(Component.translatable("message.exoarmors.step_on").withColor(0x46D6C4), true);
    }
    public boolean over(ServerPlayer p) { Vec3 q = here(p); return Math.abs(q.x - worldPosition.getX() - .5) <= 1.6 && Math.abs(q.z - worldPosition.getZ() - .5) <= 1.6 && Math.abs(q.y - stand().y) <= 1; }
    public void start(ServerPlayer p) {
        if (!ready(p)) return;
        if (!over(p)) { tell(p, "stand"); return; }
        if (crate) { tell(p, "crate_up"); return; }
        boolean worn = Suit.wearing(p); if (worn && !nano()) for (EquipmentSlot e : Suit.SLOTS) if (is4(Suit.at(p, e))) { tell(p, "mk4_dock"); return; }
        if (!worn && pieces(selected) == 0 && NanoServer.cores(p).stream().anyMatch(h -> NanoStore.of(h.stack()).count() > 0)) { carried(p); return; }
        if (!worn && pieces(selected) == 0) { tell(p, "bay_empty"); return; } if (!worn && !Suit.type(face(selected)).enabled()) { tell(p, "suit_disabled"); return; }
        int bay = worn ? room(p, t -> true) : selected;
        if (bay < 0) { tell(p, "dock_full"); return; }
        if (!pay(p)) return;
        selected = bay; moving = 0;
        for (int i = 0; i < 4; i++) if (worn ? Suit.at(p, Suit.SLOTS[i]) != null : !cur(i).isEmpty()) moving |= 1 << i;
        bots = nano() && (worn ? Suit.core(p) : Suit.type(face(selected))) == SuitType.MK4; bag = (worn ? Suit.core(p) : Suit.type(face(selected))) == SuitType.MK25; mode = worn ? UNDRESS : DRESS; if (bots) play(Reg.NANO.get(), 1, worn ? .8f : 1); begun = level.getGameTime(); wearer = p.getUUID();
        SuitServer.ground(p);
        p.stopRiding(); hold(p, true);
        play(Reg.HATCH.get(), .9f, 1); sync();
    }
    private void tell(ServerPlayer p, String k) { p.displayClientMessage(Component.translatable("message.exoarmors.fail." + k).withColor(0xFF6B5A), true); }
    private void play(SoundEvent s, float v, float pitch) { level.playSound(null, worldPosition, s, SoundSource.BLOCKS, v, pitch); }
    /** Abre o piso por um instante: uma armadura esta saindo ou chegando voando. */
    public void flash() { pulse = level.getGameTime(); play(Reg.HATCH.get(), .8f, 1.2f); sync(); }

    private void hold(ServerPlayer p, boolean force) {
        Vec3 c = stand();
        SuitState s = Suit.state(p);
        s.dockTicks = 3;
        if (s.set(SuitState.DOCKED, true)) Net.syncState(p);
        if (force || here(p).distanceToSqr(c) > dev.exoarmors.compat.Ships.slack(p, .02)) SuitServer.place(p, dev.exoarmors.compat.Ships.real(level, c));
        p.setDeltaMovement(Vec3.ZERO); p.resetFallDistance();
    }

    private void sequence() {
        int t = (int) (level.getGameTime() - begun);
        if (mode == ABSORB) { if (t < 0 || t >= ABSORB_END) { mode = 0; bots = false; play(Reg.LOCK.get(), .9f, 1.1f); sync(); } return; }
        if (mode == PACK) {
            if (t == 12 || t == 34) play(Reg.SERVO_SOUND.get(), .7f, .8f);
            if (t >= PACK_END && !occupied()) { mode = 0; play(Reg.LOCK.get(), 1, .8f); setCrate(true); }
            return;
        }
        if (mode == PAINT) {
            if (t == 40) play(Reg.SERVO_SOUND.get(), .7f, 1.1f);
            if (t > 56 && t < PAINT_AT + 4 && t % 7 == 0) play(SoundEvents.FIRE_EXTINGUISH, .18f, 1.7f);
            if (t == PAINT_AT) for (int i = 0; i < 4; i++) {
                ItemStack s = cur(i).copy(); SuitType k = Suit.type(s);
                if (k == null || k.paint == null) continue;
                if (design != null && k == SuitType.MK4) { if (design.isEmpty()) s.remove(Reg.DESIGN.get()); else s.set(Reg.DESIGN.get(), design); if (painter != null && level.getPlayerByUUID(painter) instanceof ServerPlayer q) Awards.give(q, "sculpt"); }
                if (design != null && k != SuitType.MK4 && k == Suit.type(face(selected))) { if (design.isEmpty()) s.remove(Reg.SKIN.get()); else s.set(Reg.SKIN.get(), design); }
                if (paint.as("").equals(Paint.standard(k))) s.remove(Reg.PAINT.get()); else s.set(Reg.PAINT.get(), paint.as(""));
                items.setStackInSlot(selected * 4 + i, s);
                if (painter != null && level.getPlayerByUUID(painter) instanceof ServerPlayer q) { Awards.give(q, "paint"); if (paint.hero()) Awards.give(q, "fan"); }
            }
            if (t >= PAINT_END) { mode = 0; paint = null; design = null; bots = false; play(Reg.HATCH.get(), .8f, 1.1f); sync(); }
            return;
        }
        ServerPlayer p = wearer == null ? null : (ServerPlayer) level.getPlayerByUUID(wearer);
        if (p == null || !p.isAlive() || p.isSpectator() || t < 0 || here(p).distanceToSqr(stand()) > 16) { finish(p); return; }
        hold(p, false);
        Times z = times(); int[] at = mode == DRESS ? z.lock : z.release;
        for (int i = 0; i < 4; i++) {
            EquipmentSlot es = Suit.SLOTS[i];
            boolean used = (moving & 1 << i) != 0 && (mode == DRESS ? !cur(i).isEmpty() : Suit.at(p, es) != null);
            if (used && !bots && (!bag || i == 1) && t == at[i] - (mode == DRESS ? z.carry - 2 : 10)) play(Reg.SERVO_SOUND.get(), .7f, .95f + i * .05f);
            if (!used || t != at[i]) continue;
            if (bag && i == 1) CaseServer.docked(p, mode == UNDRESS); if (!bag || i == 1) play(Reg.LOCK.get(), 1, .9f + level.random.nextFloat() * .15f);
            int k = selected * 4 + i;
            if (mode == DRESS) {
                ItemStack old = p.getItemBySlot(es), mine = cur(i).copy();
                items.setStackInSlot(k, ItemStack.EMPTY); p.setItemSlot(es, mine);
                if (!old.isEmpty()) p.getInventory().placeItemBackInInventory(old.copy());
            } else {
                ItemStack mine = CaseServer.release(p, p.getItemBySlot(es).copy());
                p.setItemSlot(es, ItemStack.EMPTY); items.setStackInSlot(k, mine);
            }
        }
        int end = mode == DRESS ? z.dress : z.undress; if (bag && (mode == DRESS ? t == 34 || t == 62 : t == 44 || t == 76)) play(t == 34 || t == 76 ? Reg.HATCH.get() : Reg.SERVO_SOUND.get(), .7f, 1.5f);
        if (t == end - 24) play(Reg.HATCH.get(), .8f, 1.1f);
        if (t >= end) { if (mode == DRESS) play(Reg.BEAM_READY.get(), .5f, 1.2f); finish(p); }
    }
    private void finish(ServerPlayer p) {
        mode = 0; wearer = null; bots = bag = false;
        if (p != null && Suit.state(p).set(SuitState.DOCKED, false)) Net.syncState(p);
        sync();
    }

    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.saveAdditional(t, r); t.putInt("energy", energy.getEnergyStored()); t.put("items", items.serializeNBT(r));
        t.putInt("bays", bays); t.putInt("selected", selected); t.putBoolean("display", display); t.putBoolean("crate", crate); if (!name.isEmpty()) t.putString("name", name); owner.save(t); if (home != null) t.put("home", Moved.write(home));
    }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r); home = Moved.read(t.get("home")); energy.set(t.getInt("energy"));
        ItemStackHandler old = new ItemStackHandler(BAYS * 4); old.deserializeNBT(r, t.getCompound("items")); // docas da 0.2.0 tinham so 4 slots
        CompoundTag all = new CompoundTag(); all.putInt("Size", BAYS * 4); all.put("Items", old.serializeNBT(r).get("Items")); items.deserializeNBT(r, all);
        boolean before = !t.contains("bays"); // versoes antigas sempre exibiam a armadura
        bays = before ? START : t.getInt("bays"); selected = Math.min(t.getInt("selected"), bays - 1); display = before || t.getBoolean("display"); crate = t.getBoolean("crate"); name = t.getString("name"); owner.load(t);
        // daqui para baixo so vem do pacote de sincronizacao; no disco nunca existe
        mode = t.getInt("mode"); moving = t.getInt("moving"); begun = t.getLong("begun"); pulse = t.getLong("pulse"); linked = t.getBoolean("linked"); bots = t.getBoolean("bots"); bag = t.getBoolean("bag"); source = new Vec3(t.getDouble("sx"), t.getDouble("sy"), t.getDouble("sz"));
        paint = t.contains("paint") ? new Paint(t.getIntArray("paint")[0], t.getIntArray("paint")[1], t.getIntArray("paint")[2], t.getString("design")) : null;
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider r) {
        CompoundTag t = saveCustomOnly(r); t.putInt("mode", mode); t.putInt("moving", moving); t.putLong("begun", begun); t.putLong("pulse", pulse); t.putBoolean("linked", linked); t.putBoolean("bots", bots); t.putBoolean("bag", bag); if (mode == ABSORB) { t.putDouble("sx", source.x); t.putDouble("sy", source.y); t.putDouble("sz", source.z); }
        if (paint != null) { t.putIntArray("paint", new int[]{paint.primary(), paint.secondary(), paint.light()}); t.putString("design", design != null ? design : Paint.of(face(selected)).design()); }
        return t;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
