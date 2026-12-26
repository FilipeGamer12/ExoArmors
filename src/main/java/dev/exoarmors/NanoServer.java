package dev.exoarmors;

import dev.exoarmors.compat.CuriosBridge;
import dev.exoarmors.data.*;
import dev.exoarmors.item.*;
import dev.exoarmors.net.Net;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;

/** Tudo que so a MK4 faz: nucleo portatil, ferramentas nano, reatores, camuflagem, salto espacial e os modulos exclusivos. */
@EventBusSubscriber(modid = ExoArmors.ID)
public final class NanoServer {
    private static final int MINT = 0x3CFFB4;
    private static void say(ServerPlayer p, String k, Object... a) { p.displayClientMessage(Component.translatable("message.exoarmors." + k, a).withColor(MINT), true); }

    // ------------------------------------------------------------------ nucleo
    /** Um nucleo que o jogador carrega e como troca-lo de lugar. */
    public record Held(ItemStack stack, Consumer<ItemStack> set) {}
    /** Todos os nucleos que o jogador carrega, os do Curios primeiro. */
    public static List<Held> cores(ServerPlayer p) {
        List<Held> l = new ArrayList<>(); CuriosBridge.each(p, s -> s.is(Reg.NANO_CORE.get()), (s, set) -> l.add(new Held(s, set)));
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) { int k = i; ItemStack s = p.getInventory().getItem(i); if (s.is(Reg.NANO_CORE.get())) l.add(new Held(s, n -> p.getInventory().setItem(k, n))); }
        return l;
    }
    /** full: com pecas dentro; senao, com lugar para as que estao vestidas. */
    private static Held find(ServerPlayer p, boolean full) {
        for (Held h : cores(p)) { NanoStore s = NanoStore.of(h.stack); if (full ? s.count() > 0 : fits(p, s)) return h; }
        return null;
    }
    private static boolean fits(ServerPlayer p, NanoStore s) { for (int i = 0; i < 4; i++) if (Suit.at(p, Suit.SLOTS[i]) == SuitType.MK4 && !s.peek(i).isEmpty()) return false; return true; }
    static boolean worn(Player p) { for (EquipmentSlot s : Suit.SLOTS) if (Suit.at(p, s) == SuitType.MK4) return true; return false; }

    /** Ha um nucleo com a armadura dentro. */
    public static boolean ready(ServerPlayer p) { return SuitType.MK4.enabled() && !worn(p) && find(p, true) != null; }
    static boolean favorite(ServerPlayer p) { Held h = find(p, true); return h != null && SuitServer.favorite(NanoStore.of(h.stack).peek(1)); }
    /** Marca ou desmarca como favorita a armadura dentro do nucleo; verdadeiro se mudou. */
    static boolean star(ItemStack core, boolean on) { NanoStore s = NanoStore.of(core); boolean any = false; for (int i = 0; i < 4; i++) if (!s.peek(i).isEmpty() && SuitServer.favorite(s.peek(i)) != on) { ItemStack q = s.piece(i); if (on) q.set(Reg.FAVORITE.get(), true); else q.remove(Reg.FAVORITE.get()); s = s.with(i, q, s.stash(i)); any = true; } if (any) s.put(core); return any; }
    /** Os nanobos saem do nucleo e cobrem o corpo. O que o jogador vestia fica guardado no nucleo. */
    public static boolean deploy(ServerPlayer p, boolean rescue) {
        if (worn(p)) return false; if (!SuitType.MK4.enabled()) { SuitServer.tell(p, "suit_disabled"); return false; } Held h = find(p, true); if (h == null) { SuitServer.tell(p, "core_empty"); return false; } CaseServer.fold(p, true); if (Suit.state(p).has(SuitState.DOCKED)) return false; h = find(p, true);
        ItemStack core = h.stack.copy(); NanoStore s = NanoStore.of(core);
        for (int i = 0; i < 4; i++) { ItemStack mine = s.piece(i); if (mine.isEmpty()) continue; ItemStack old = p.getItemBySlot(Suit.SLOTS[i]).copy(); s = s.with(i, ItemStack.EMPTY, old); p.setItemSlot(Suit.SLOTS[i], mine); }
        s.put(core); h.set.accept(core); Suit.state(p).toolIdle = 0;
        SuitServer.sound(p, Reg.NANO.get(), 1, rescue ? 1.3f : 1); Awards.give(p, "nano"); if (!rescue) say(p, "core.deploy"); return true;
    }
    /** Recolhe para um nucleo com lugar e devolve a armadura que estava antes. */
    public static boolean retract(ServerPlayer p, boolean dead) {
        if (!worn(p)) return false; Held h = find(p, false); if (h == null) return false;
        SuitState st = Suit.state(p); boolean air = p.isCreative() && p.getAbilities().flying; if (st.has(SuitState.FLIGHT)) SuitServer.setFlight(p, st, false); if (air) { p.getAbilities().flying = true; p.onUpdateAbilities(); } clearTools(p, true);
        ItemStack core = h.stack.copy(); NanoStore s = NanoStore.of(core);
        for (int i = 0; i < 4; i++) if (Suit.at(p, Suit.SLOTS[i]) == SuitType.MK4) { ItemStack mine = p.getItemBySlot(Suit.SLOTS[i]).copy(), old = s.stash(i); s = s.with(i, mine, ItemStack.EMPTY); p.setItemSlot(Suit.SLOTS[i], old); }
        s.put(core); h.set.accept(core); st.set(SuitState.CLOAK | SuitState.SHIFTING | SuitState.DOME, false); Net.syncState(p);
        if (!dead) { SuitServer.sound(p, Reg.NANO.get(), 1, .8f); say(p, "core.retract"); } return true;
    }
    /** Agachado, com o botao direito num suporte de armadura a menos de 2 blocos: os nanobos passam para ele; sem a MK4 no corpo, voltam. */
    @SubscribeEvent static void stand(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific e) {
        Player p = e.getEntity(); if (!(e.getTarget() instanceof net.minecraft.world.entity.decoration.ArmorStand a) || a.isMarker() || !p.isSecondaryUseActive() || p.isSpectator() || p.distanceTo(a) >= 2) return; boolean mine = worn(p), his = false; for (EquipmentSlot s : Suit.SLOTS) his |= Suit.at(a, s) == SuitType.MK4;
        if (!mine && !his) return; e.setCanceled(true); e.setCancellationResult(net.minecraft.world.InteractionResult.sidedSuccess(p.level().isClientSide)); if (!(p instanceof ServerPlayer sp) || e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || Suit.state(p).has(SuitState.DOCKED)) return;
        for (EquipmentSlot s : Suit.SLOTS) if (Suit.at(mine ? sp : a, s) == SuitType.MK4 && !(mine ? a : sp).getItemBySlot(s).isEmpty()) { SuitServer.tell(sp, mine ? "stand_full" : "other_armor"); return; }
        SuitState st = Suit.state(sp); if (mine) { boolean air = sp.isCreative() && sp.getAbilities().flying; if (st.has(SuitState.FLIGHT)) SuitServer.setFlight(sp, st, false); if (air) { sp.getAbilities().flying = true; sp.onUpdateAbilities(); } clearTools(sp, true); }
        for (int i = 0; i < 4; i++) { EquipmentSlot s = Suit.SLOTS[i]; if (Suit.at(mine ? sp : a, s) != SuitType.MK4) continue; ItemStack q = (mine ? sp : a).getItemBySlot(s).copy(); (mine ? sp : a).setItemSlot(s, ItemStack.EMPTY); (mine ? a : sp).setItemSlot(s, q); if (mine) unstash(sp, i); }
        if (mine) { st.set(SuitState.CLOAK | SuitState.SHIFTING | SuitState.DOME | SuitState.SHIELD | SuitState.THERMAL, false); Net.syncState(sp); } a.setShowArms(true); SuitServer.sound(sp, Reg.NANO.get(), 1, mine ? .85f : 1); say(sp, mine ? "stand.on" : "stand.off");
    }
    /** Devolve a armadura comum que estava guardada no nucleo desde que a MK4 cobriu o jogador. */
    private static void unstash(ServerPlayer p, int i) { for (Held h : cores(p)) { NanoStore s = NanoStore.of(h.stack); if (!s.peek(i).isEmpty() || s.stash(i).isEmpty()) continue; ItemStack old = s.stash(i).copy(), core = h.stack.copy(); s.with(i, ItemStack.EMPTY, ItemStack.EMPTY).put(core); h.set.accept(core); p.setItemSlot(Suit.SLOTS[i], old); return; } }
    /** Pecas da MK4 soltas na mochila voltam sozinhas para o nucleo. */
    private static void gather(ServerPlayer p) {
        var inv = p.getInventory(); for (int i = 0; i < inv.items.size(); i++) if (inv.items.get(i).getItem() instanceof ExoArmorItem a && a.suit == SuitType.MK4) {
            int k = dev.exoarmors.block.DockBlockEntity.slot(a.getEquipmentSlot()); for (Held h : cores(p)) { NanoStore s = NanoStore.of(h.stack); if (!s.peek(k).isEmpty()) continue; ItemStack core = h.stack.copy(), old = s.stash(k); s.with(k, inv.items.get(i), ItemStack.EMPTY).put(core); inv.items.set(i, ItemStack.EMPTY); h.set.accept(core); if (!old.isEmpty()) inv.placeItemBackInInventory(old); break; }
        }
    }
    /** Resgate: um golpe que mataria encontra a armadura ja fechada. */
    @SubscribeEvent(priority = EventPriority.LOWEST) static void rescue(LivingDamageEvent.Pre e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.isCreative() || worn(p) || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || e.getNewDamage() < p.getHealth() + p.getAbsorptionAmount() || Suit.state(p).has(SuitState.DOCKED)) return;
        Held h = find(p, true); if (h == null || NanoStore.of(h.stack).count() < 4 || NanoCoreItem.energy(h.stack, false) <= 0) return; long now = p.server.overworld().getGameTime();
        if (h.stack.getOrDefault(Reg.READY_AT.get(), 0L) > now) return;
        h.stack.set(Reg.READY_AT.get(), now + ExoConfig.get(ExoConfig.RESCUE_WAIT)); if (!deploy(p, true)) return;
        e.setNewDamage(0); p.invulnerableTime = 40; p.resetFallDistance(); p.clearFire(); if (p.getHealth() < 6) p.setHealth(6);
        for (LivingEntity x : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(4), x -> x instanceof net.minecraft.world.entity.monster.Enemy)) { Vec3 d = x.position().subtract(p.position()).multiply(1, 0, 1).normalize(); x.push(d.x * 1.2, .4, d.z * 1.2); x.hurtMarked = true; }
        p.sendSystemMessage(Component.translatable("message.exoarmors.core.rescue").withColor(MINT)); Awards.give(p, "rescue");
    }

    // ------------------------------------------------------------------ teclas
    static void key(ServerPlayer p, SuitState s, Net.Key k) {
        if (Suit.core(p) != SuitType.MK4) { SuitServer.tell(p, "need_mk4_worn"); return; }
        if (k == Net.Key.DOME) { Dome.toggle(p, s); return; }
        if (k == Net.Key.REACTOR) { openReactor(p); return; }
        if (k == Net.Key.CLOAK) {
            boolean on = !s.has(SuitState.CLOAK); if (on && Suit.energy(p) < ExoConfig.get(ExoConfig.CLOAK_COST) * 20L && !p.isCreative()) { SuitServer.tell(p, "energy"); return; }
            s.set(SuitState.CLOAK, on); Net.syncState(p); SuitServer.sound(p, Reg.NANO.get(), .5f, on ? 1.5f : 1.2f); say(p, on ? "cloak.on" : "cloak.off");
            if (on) forget(p, 0);
        } else if (k == Net.Key.SHIFT) shift(p, s);
    }
    /** Quem persegue o jogador e esta alem desta distancia (ao quadrado) perde o rastro. */
    private static void forget(ServerPlayer p, double beyond) { for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(40), m -> m.getTarget() == p && (beyond == 0 || m.distanceToSqr(p) > beyond && m.getLastHurtByMob() != p))) { m.setTarget(null); m.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET); } }
    /** Atacar entrega a posicao. */
    static void reveal(ServerPlayer p) { SuitState s = Suit.state(p); if (s.has(SuitState.CLOAK)) { s.set(SuitState.CLOAK, false); Net.syncState(p); say(p, "cloak.lost"); } }

    // ------------------------------------------------------------------ salto espacial
    private static ItemStack chest(Player p) { return p.getItemBySlot(EquipmentSlot.CHEST); }
    /** Modulo ligado e permitido, mesmo com a armadura sem carga. */
    private static boolean on(Player p, SuitModule m) { ItemStack c = chest(p); return Suit.type(c) == SuitType.MK4 && Modules.of(c).on(m) && ExoConfig.get(m.config().enabled); }
    /** 0 sem reator funcionando, 1 fissao, 2 fusao. */
    public static int reactor(Player p) { Reactor r = Reactor.of(chest(p)); if (r.has(Reactor.OFF)) return 0; return on(p, SuitModule.FUSION) ? ReactorGrid.left(chest(p), false) > 0 ? 2 : 0 : on(p, SuitModule.FISSION) && ReactorGrid.left(chest(p), true) > 0 && r.lock() == 0 ? 1 : 0; }
    public static void openReactor(ServerPlayer p) { if (!dev.exoarmors.block.ReactorMenu.has(p)) { SuitServer.tell(p, "no_reactor"); return; } p.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, q) -> new dev.exoarmors.block.ReactorMenu(id, inv), SuitModule.FISSION.title())); }
    private static void shift(ServerPlayer p, SuitState s) {
        if (s.has(SuitState.SHIFTING)) { s.set(SuitState.SHIFTING, false); Net.syncState(p); say(p, "shift.cancel"); return; }
        if (!on(p, SuitModule.SPACE_SHIFT)) { SuitServer.tell(p, "need_shift"); return; }
        GlobalPos to = chest(p).get(Reg.SHIFT_POINT.get());
        if (to == null || p.isShiftKeyDown()) {
            BlockPos q = p.blockPosition(); chest(p).set(Reg.SHIFT_POINT.get(), GlobalPos.of(p.level().dimension(), dev.exoarmors.compat.Ships.block(p))); say(p, "shift.set", q.getX(), q.getY(), q.getZ()); // a bordo, o ponto anda com o navio
            SuitServer.sound(p, Reg.LOCK.get(), .8f, 1.5f); p.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + .1, p.getZ(), 60, .4, .1, .4, .05); return;
        }
        if (reactor(p) == 0) { SuitServer.tell(p, "need_reactor"); return; }
        if (to.dimension() != p.level().dimension() && !ExoConfig.get(ExoConfig.SHIFT_CROSS) || p.server.getLevel(to.dimension()) == null) { SuitServer.tell(p, "shift_dimension"); return; }
        if (dev.exoarmors.compat.Ships.away(p.server.getLevel(to.dimension()), to.pos())) { SuitServer.tell(p, "ship_away"); return; }
        if (Suit.energy(p) < ExoConfig.get(SuitModule.SPACE_SHIFT.config().cost) && !p.isCreative()) { SuitServer.tell(p, "energy"); return; }
        s.shift = 0; s.set(SuitState.SHIFTING, true); Net.syncState(p); SuitServer.sound(p, Reg.SHIFT.get(), .9f, 60f / shiftTicks(p));
    }
    public static int shiftTicks(Player p) { return ExoConfig.get(on(p, SuitModule.FUSION) ? ExoConfig.SHIFT_FUSION : ExoConfig.SHIFT_FISSION); }
    private static void shifting(ServerPlayer p, SuitState s) {
        GlobalPos to = chest(p).get(Reg.SHIFT_POINT.get()); ServerLevel l = to == null ? null : p.server.getLevel(to.dimension());
        if (l == null || dev.exoarmors.compat.Ships.away(l, to.pos()) || !on(p, SuitModule.SPACE_SHIFT) || reactor(p) == 0 || s.has(SuitState.DOCKED)) { s.set(SuitState.SHIFTING, false); return; }
        float k = s.shift / (float) shiftTicks(p); double a = s.shift * .5, r = 1.5 - k; ServerLevel from = p.serverLevel();
        for (int i = 0; i < 3; i++) { double q = a + i * Math.PI * 2 / 3; from.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX() + Math.cos(q) * r, p.getY() + k * 1.9, p.getZ() + Math.sin(q) * r, 2, .03, .03, .03, .01); }
        if (++s.shift < shiftTicks(p)) return;
        s.set(SuitState.SHIFTING, false); if (!Suit.drain(p, ExoConfig.get(SuitModule.SPACE_SHIFT.config().cost))) { SuitServer.tell(p, "energy"); return; }
        from.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 90, .3, .7, .3, .3); SuitServer.sound(p, SoundEvents.PLAYER_TELEPORT, 1, .8f);
        p.stopRiding(); Vec3 v = dev.exoarmors.compat.Ships.real(l, to.pos().getBottomCenter()); p.teleportTo(l, v.x, v.y, v.z, p.getYRot(), p.getXRot()); p.resetFallDistance();
        l.sendParticles(ParticleTypes.REVERSE_PORTAL, v.x, v.y + 1, v.z, 90, .3, .7, .3, .3); s.arrive = 6; Awards.give(p, "shift");
    }

    // ------------------------------------------------------------------ ferramentas nano
    public static void pick(ServerPlayer p, int tool, int precision) { SuitState s = Suit.state(p); s.tool(Math.clamp(tool, 0, NanoToolItem.KINDS + 1), Math.clamp(precision, 0, 2)); clearTools(p, true); s.toolIdle = 0; Net.syncState(p); }
    public static boolean canTool(Player p) { return Suit.core(p) == SuitType.MK4 && ExoConfig.get(ExoConfig.NANO_TOOLS) && Suit.state(p).tool() != 1 && !Suit.state(p).has(SuitState.DOCKED) && (p.isCreative() || Suit.energy(p) >= Suit.cost(p, ExoConfig.get(ExoConfig.MINE_COST))); }
    /** Vale nos dois lados, para o cliente nao esperar a resposta: troca o que estiver na mao se ela estiver livre. */
    private static void form(Player p, int kind) {
        ItemStack now = p.getMainHandItem(); SuitState s = Suit.state(p); s.toolIdle = 0;
        if (now.is(Reg.NANO_TOOL.get()) && NanoToolItem.kind(now) == kind || !now.isEmpty() && !now.is(Reg.NANO_TOOL.get())) return;
        p.getInventory().setItem(p.getInventory().selected, NanoToolItem.of(kind, s.precision(), p.level().registryAccess()));
        if (!p.level().isClientSide) SuitServer.sound(p, Reg.NANO.get(), .25f, 1.8f);
    }
    @SubscribeEvent static void hit(PlayerInteractEvent.LeftClickBlock e) {
        Player p = e.getEntity(); if (!canTool(p) || Suit.state(p).tool() != 0 || e.getAction() == PlayerInteractEvent.LeftClickBlock.Action.ABORT) return;
        int k = NanoToolItem.fit(e.getLevel().getBlockState(e.getPos())); if (k >= 0) form(p, k);
    }
    /** Some da mochila tudo que for ferramenta nano fora da mao; all: a da mao tambem. */
    private static void clearTools(ServerPlayer p, boolean all) {
        var inv = p.getInventory(); for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(Reg.NANO_TOOL.get()) && (all || i != inv.selected)) inv.setItem(i, ItemStack.EMPTY);
        if (p.containerMenu.getCarried().is(Reg.NANO_TOOL.get())) p.containerMenu.setCarried(ItemStack.EMPTY); if (p.inventoryMenu.getCraftSlots().hasAnyMatching(q -> q.is(Reg.NANO_TOOL.get()))) for (int i = 0; i < p.inventoryMenu.getCraftSlots().getContainerSize(); i++) if (p.inventoryMenu.getCraftSlots().getItem(i).is(Reg.NANO_TOOL.get())) p.inventoryMenu.getCraftSlots().setItem(i, ItemStack.EMPTY);
    }
    private static void tools(ServerPlayer p, SuitState s) {
        ItemStack h = p.getMainHandItem(); boolean have = h.is(Reg.NANO_TOOL.get()), can = canTool(p) && p.containerMenu == p.inventoryMenu; int mode = s.tool();
        clearTools(p, !can); if (!can) return;
        if (mode >= 2) { if (h.isEmpty() || have && NanoToolItem.kind(h) != mode - 2) form(p, mode - 2); }
        else if (have && ++s.toolIdle > 50) clearTools(p, true);
    }
    /** Chamado a cada tick enquanto um bloco e minerado. */
    @SubscribeEvent static void mining(PlayerEvent.BreakSpeed e) { if (e.getEntity().getMainHandItem().is(Reg.NANO_TOOL.get())) Suit.state(e.getEntity()).toolIdle = 0; }
    @SubscribeEvent static void toss(ItemTossEvent e) { if (e.getEntity().getItem().is(Reg.NANO_TOOL.get())) e.setCanceled(true); }
    @SubscribeEvent static void drops(LivingDropsEvent e) { e.getDrops().removeIf(i -> i.getItem().is(Reg.NANO_TOOL.get())); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) static void open(PlayerContainerEvent.Open e) { if (e.getEntity() instanceof ServerPlayer p) clearTools(p, true); }

    // ------------------------------------------------------------------ reatores
    /** Peso de cada passo: a grade e revista 4 vezes por segundo, a energia entra a cada tick. */
    private static final int STEP = 5, COOL = 50;
    private static void reactors(ServerPlayer p, SuitState s) {
        ItemStack c = chest(p); boolean fis = on(p, SuitModule.FISSION), fus = !fis && on(p, SuitModule.FUSION); Reactor r = Reactor.of(c), old = r; long room = Suit.capacity(p) - Suit.energy(p);
        if (r.out() > 0) give(p, Math.min(room, r.out()));
        if (p.tickCount % STEP != 0) return; var l = ReactorGrid.of(c); List<ItemStack> was = List.copyOf(l); int k = Reactor.size(p), cols = ReactorGrid.cols(p); boolean auto = r.has(Reactor.AUTO), off = r.has(Reactor.OFF), work = false, want = room > 0 && (r.has(Reactor.SURGE) || r.out() > 0 || Suit.energy(p) < Suit.capacity(p) * .98);
        boolean seat = Modules.of(c).levels().containsKey(SuitModule.FISSION), any = seat || Modules.of(c).levels().containsKey(SuitModule.FUSION);
        for (int i = 0; i < l.size(); i++) if (!l.get(i).isEmpty() && (!any || !ReactorGrid.open(i, cols) || !ReactorGrid.fits(l.get(i), seat))) { p.getInventory().placeItemBackInInventory(l.get(i).copy()); l.set(i, ItemStack.EMPTY); } // trocou de reator ou tirou um Tanque: nada se perde
        if (!fis && !fus) { if (r.out() != 0) c.set(Reg.REACTOR.get(), r.out(0)); store(c, was, l); return; }
        if (auto) seed(p, l, fis, cols); // antes de beber: a unica celula da mochila vai cheia para a grade, e nao vazia para o tanque
        boolean wet = any(p, SuitModule.WATER_ABSORB) && p.isInWaterRainOrBubble(); if (wet) r = soak(p, r, l, fis, k); else if (auto && p.tickCount % (STEP * 2) == 0) r = drink(p, r, l, fis, k);
        double power = 0;
        if (fus) {
            for (int i = 0; i < l.size() && r.water() > 0; i++) if (ReactorGrid.fuel(l.get(i)) && CellItem.water(l.get(i)) == 0) { ItemStack q = l.get(i).copy(); int t = Math.min(r.water(), Reactor.WATER); CellItem.water(q, t); r = r.water(r.water() - t); l.set(i, q); } // celula seca volta a encher do tanque
            int n = ReactorGrid.count(l, q -> ReactorGrid.fuel(q) && CellItem.water(q) > 0); work = !off && n > 0 && want; if (work) power = SuitModule.FUSION.force(1) * (1 + .15 * (n - 1));
            if (work && p.tickCount % 20 == 0) for (int i = 0; i < l.size(); i++) if (ReactorGrid.fuel(l.get(i)) && CellItem.water(l.get(i)) > 0) { ItemStack q = l.get(i).copy(); int t = Math.min(r.water(), Reactor.WATER - CellItem.water(q) + 1); CellItem.water(q, CellItem.water(q) - 1 + t); r = r.water(r.water() - t); l.set(i, q); }
            r = r.heat(r.heat() - 100 * STEP);
        } else if (r.lock() > 0) r = r.lock(r.lock() - STEP).heat(r.heat() - 20 * STEP);
        else {
            double u = ReactorGrid.units(l); work = !off && u > 0 && want; int heat = r.heat();
            if (work) {
                power = SuitModule.FISSION.force(1) / 4 * u; heat += (int) (u * 12.5 * STEP);
                for (int i = 0; i < l.size(); i++) if (ReactorGrid.rod(l.get(i))) { ItemStack q = FuelRodItem.burn(l.get(i), STEP); if (q.isEmpty() && auto) q = take(p, ReactorGrid::rod); l.set(i, q); }
            } else heat -= 10 * STEP;
            for (int i = 0; i < l.size() && heat > 0; i++) if (ReactorGrid.coolant(l.get(i)) && CellItem.water(l.get(i)) > 0 && ReactorGrid.near(l, i, ReactorGrid::rod) > 0) { int mb = Math.min(Math.min(CellItem.water(l.get(i)), STEP), (heat + 29) / 30); ItemStack q = l.get(i).copy(); CellItem.water(q, CellItem.water(q) - mb); l.set(i, q); heat -= mb * 30; } // encostada na vareta
            if (heat > 0) { int mb = Math.min(Math.min(r.coolant(), STEP), (heat + COOL - 1) / COOL); r = r.coolant(r.coolant() - mb); heat -= mb * COOL; }
            r = r.heat(heat); if (r.heat() >= Reactor.HOT) { r = r.lock(1200); power = 0; scram(p); } else if (r.heat() > Reactor.HOT * .6 && old.heat() <= Reactor.HOT * .6) { SuitServer.sound(p, Reg.JERVIS_ALERT.get(), 1, .8f); SuitServer.tell(p, "reactor_hot"); }
        }
        r = r.out((int) power); if (!r.equals(old)) c.set(Reg.REACTOR.get(), r); store(c, was, l);
    }
    private static void store(ItemStack c, List<ItemStack> was, List<ItemStack> now) { if (!ItemStack.listMatches(was, now)) ReactorGrid.put(c, now); }
    private static ItemStack take(ServerPlayer p, java.util.function.Predicate<ItemStack> f) { var inv = p.getInventory(); for (int i = 0; i < inv.getContainerSize(); i++) if (f.test(inv.getItem(i))) return inv.removeItem(i, 1); return ItemStack.EMPTY; }
    /** Grade vazia e material na mochila: monta sozinho um arranjo simples e seguro. */
    private static void seed(ServerPlayer p, List<ItemStack> l, boolean fis, int cols) {
        if (ReactorGrid.count(l, fis ? ReactorGrid::rod : ReactorGrid::fuel) > 0) return; int n = 0;
        for (int i : new int[]{0, 2, 18, 20}) { if (!l.get(i).isEmpty() || !ReactorGrid.open(i, cols)) continue; ItemStack q = take(p, fis ? ReactorGrid::rod : s -> ReactorGrid.fuel(s) && (CellItem.water(s) > 0 || Reactor.of(chest(p)).water() > 0)); if (q.isEmpty()) return; l.set(i, q); if (!fis && ++n >= 1) return; }
    }
    private static void scram(ServerPlayer p) {
        ServerLevel l = p.serverLevel(); l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.getX(), p.getY() + 1.2, p.getZ(), 30, .3, .4, .3, .02); SuitServer.sound(p, SoundEvents.FIRE_EXTINGUISH, 1, .5f); SuitServer.tell(p, "reactor_scram"); Awards.give(p, "scram");
        if (ExoConfig.get(ExoConfig.MELTDOWN)) l.explode(p, p.getX(), p.getY() + 1, p.getZ(), 6, true, Level.ExplosionInteraction.MOB); else p.hurt(p.damageSources().inFire(), 6);
    }
    /** Agua das celulas da mochila para o tanque e para as celulas da grade. */
    private static Reactor drink(ServerPlayer p, Reactor r, List<ItemStack> l, boolean fis, int k) {
        var inv = p.getInventory(); Item kind = (fis ? Reg.COOLANT_CELL : Reg.FUEL_CELL).get();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i); if (!s.is(kind) || CellItem.water(s) == 0) continue; int cap = (fis ? Reactor.COOLANT : Reactor.WATER) * k, have = fis ? r.coolant() : r.water(), n = Math.min(cap - have, CellItem.water(s)); if (n > 0) { CellItem.water(s, CellItem.water(s) - n); r = fis ? r.coolant(have + n) : r.water(have + n); }
            for (int j = 0; j < l.size() && CellItem.water(s) > 0; j++) if (l.get(j).is(kind)) { ItemStack q = l.get(j).copy(); int m = ((CellItem) kind).fill(q, CellItem.water(s)); if (m > 0) { CellItem.water(s, CellItem.water(s) - m); l.set(j, q); } }
        }
        return r;
    }
    /** Absorcao de Agua: enche tanque, grade e celulas da mochila. */
    private static Reactor soak(ServerPlayer p, Reactor r, List<ItemStack> l, boolean fis, int k) {
        int n = (int) SuitModule.WATER_ABSORB.force(1) * STEP; r = fis ? r.coolant(Math.min(Reactor.COOLANT * k, r.coolant() + n)) : r.water(Math.min(Reactor.WATER * k, r.water() + n / 8)); var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).getItem() instanceof CellItem c) c.fill(inv.getItem(i), c.rate == 400 ? n : n / 8);
        for (int i = 0; i < l.size(); i++) if (l.get(i).getItem() instanceof CellItem c && CellItem.water(l.get(i)) < c.size) { ItemStack q = l.get(i).copy(); c.fill(q, c.rate == 400 ? n : n / 8); l.set(i, q); }
        return r;
    }
    private static boolean any(Player p, SuitModule m) { for (int i = 0; i < 4; i++) if (m.fits(i)) { ItemStack s = p.getItemBySlot(Suit.SLOTS[i]); if (Suit.type(s) == SuitType.MK4 && Modules.of(s).on(m)) return ExoConfig.get(m.config().enabled); } return false; }
    /** Reparte entre as pecas; o que uma nao aceitar vai para as outras. */
    private static void give(ServerPlayer p, long fe) {
        for (int pass = 0; pass < 2; pass++) { long part = pass == 0 ? fe / 4 : fe;
            for (EquipmentSlot q : Suit.SLOTS) if (p.getItemBySlot(q).getItem() instanceof ExoArmorItem a) { ItemStack s = p.getItemBySlot(q); int have = ExoArmorItem.energy(s); long n = Math.min(Math.min(part, fe), a.capacity(s) - have); if (n > 0) { s.set(Reg.ENERGY.get(), (int) (have + n)); fe -= n; } } }
    }

    // ------------------------------------------------------------------ tick
    static void tick(ServerPlayer p, SuitState s, SuitType t) {
        if (p.tickCount % 10 == 0) gather(p);
        if (t != SuitType.MK4) { if (s.set(SuitState.CLOAK | SuitState.SHIFTING | SuitState.DOME, false)) Net.syncState(p); if (p.getMainHandItem().is(Reg.NANO_TOOL.get()) || p.tickCount % 20 == 0) clearTools(p, true); return; }
        reactors(p, s); tools(p, s);
        if (s.has(SuitState.SHIFTING)) shifting(p, s);
        if (s.has(SuitState.CLOAK) && (s.has(SuitState.FIRING) || s.has(SuitState.CHARGING))) reveal(p);
        if (s.has(SuitState.CLOAK) && !Suit.drain(p, ExoConfig.get(ExoConfig.CLOAK_COST))) { s.set(SuitState.CLOAK, false); SuitServer.tell(p, "energy"); }
        if (s.has(SuitState.CLOAK) && p.tickCount % 10 == 0) forget(p, 4); // quem viu de perto nao segue para sempre
        if (p.tickCount % 4 == 0) for (EquipmentSlot q : Suit.SLOTS) { ItemStack c = p.getItemBySlot(q); if (Suit.type(c) == SuitType.MK4 && c.getDamageValue() > 0 && Suit.drain(p, ExoConfig.get(ExoConfig.REPAIR_COST))) c.setDamageValue(Math.max(0, c.getDamageValue() - 1 - c.getMaxDamage() / 400)); }
        if (p.tickCount % 20 == 0) { p.setAirSupply(p.getMaxAirSupply()); if (on(p, SuitModule.GODUS)) Awards.give(p, "godus"); }
    }

    // ------------------------------------------------------------------ quem enxerga e quem ataca
    public static final TagKey<EntityType<?>> NETHER = TagKey.create(Registries.ENTITY_TYPE, ExoArmors.id("nether_mobs")), KING_IGNORES = TagKey.create(Registries.ENTITY_TYPE, ExoArmors.id("nether_king_ignores"));
    private static boolean subject(LivingEntity e) { return !e.getType().is(KING_IGNORES) && (e.getType().is(NETHER) || e.level().dimension() == Level.NETHER && e instanceof Mob); }
    @SubscribeEvent static void target(LivingChangeTargetEvent e) {
        if (!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || !(e.getEntity() instanceof Mob m) || Suit.core(p) != SuitType.MK4) return;
        if (m.getLastHurtByMob() == p) return; // quem apanha revida
        if (Suit.state(p).has(SuitState.CLOAK) && m.distanceToSqr(p) > 4 || subject(m) && Modules.active(p, SuitModule.NETHER_KING) > 0) e.setCanceled(true);
    }
    @SubscribeEvent static void sight(LivingEvent.LivingVisibilityEvent e) { if (e.getEntity() instanceof ServerPlayer p && Suit.state(p).has(SuitState.CLOAK)) e.modifyVisibility(.06); }

    // ------------------------------------------------------------------ Godus
    @SubscribeEvent(priority = EventPriority.HIGHEST) static void immortal(LivingIncomingDamageEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && on(p, SuitModule.GODUS) && !e.getSource().is(DamageTypes.GENERIC_KILL)) { e.setCanceled(true); p.clearFire(); return; }
        if (e.getSource().getEntity() instanceof ServerPlayer p && e.getEntity() != p) { reveal(p); if (on(p, SuitModule.GODUS)) e.setAmount(Math.max(e.getAmount(), (float) SuitModule.GODUS.force(1))); }
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST) static void undying(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && on(p, SuitModule.GODUS) && !e.getSource().is(DamageTypes.GENERIC_KILL)) { e.setCanceled(true); p.setHealth(p.getMaxHealth()); }
    }
    private NanoServer() {}
}
