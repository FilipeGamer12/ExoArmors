package dev.exoarmors;

import dev.exoarmors.data.*;
import dev.exoarmors.item.*;
import dev.exoarmors.net.Net;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** A MK2.5 Suitcase. Dobrada, ela e um item com as quatro pecas; vestida, a maleta deixa de existir e o que ela guardava vai no peitoral. */
@EventBusSubscriber(modid = ExoArmors.ID)
public final class CaseServer {
    /** No chao, com a cena completa; no ar, direto da mao; resgate, num instante; na doca, pelo braco dela. */
    public static final int GROUND = 0, AIR = 1, RESCUE = 2, DOCK = 3;
    public static int time(int mode, boolean off) { return mode == DOCK ? off ? 52 : 60 : off ? mode == GROUND ? 52 : 22 : mode == GROUND ? 100 : mode == AIR ? 32 : 14; }
    /** A que distancia da frente do jogador a maleta fica no chao, em blocos. */
    public static final double REACH = .72;
    private static void say(ServerPlayer p, String k) { p.displayClientMessage(Component.translatable("message.exoarmors.case." + k).withColor(SuitType.MK25.color), true); }

    // ------------------------------------------------------------------ a maleta
    private record Held(ItemStack stack, Consumer<ItemStack> set) {}
    /** As maletas do jogador; a que esta na mao primeiro. */
    private static List<Held> cases(ServerPlayer p) {
        List<Held> l = new ArrayList<>(); for (InteractionHand h : InteractionHand.values()) if (p.getItemInHand(h).is(Reg.SUITCASE.get())) l.add(new Held(p.getItemInHand(h), n -> p.setItemInHand(h, n)));
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) { int k = i; ItemStack s = p.getInventory().getItem(i); if (s.is(Reg.SUITCASE.get()) && l.stream().noneMatch(h -> h.stack == s)) l.add(new Held(s, n -> p.getInventory().setItem(k, n))); }
        return l;
    }
    /** A primeira que pode ser vestida agora, ou nulo. */
    private static Held usable(ServerPlayer p, boolean power) { for (Held h : cases(p)) if (why(h.stack) == null && !(power && NanoCoreItem.energy(h.stack, false) <= 0)) return h; return null; }
    /** Por que esta maleta nao abre: falta peca ou esta quebrada demais. */
    private static String why(ItemStack c) { if (!SuitType.MK25.enabled()) return "suit_disabled"; NanoStore s = NanoStore.of(c); if (s.count() < 4) return "case_missing"; for (int i = 0; i < 4; i++) if (spent(s.peek(i))) return "case_broken"; return null; }
    /** No limite: as pecas nunca somem, mas a armadura se fecha ate ser consertada. */
    public static boolean spent(ItemStack s) { return s.isDamageableItem() && s.getDamageValue() >= s.getMaxDamage() - 1; }
    public static boolean worn(LivingEntity p) { for (EquipmentSlot s : Suit.SLOTS) if (Suit.at(p, s) == SuitType.MK25) return true; return false; }
    public static boolean ready(ServerPlayer p) { return !Suit.wearing(p) && usable(p, false) != null; }
    /** Linha da roda de armaduras, ou nulo. */
    static Net.DockEntry entry(ServerPlayer p, net.minecraft.core.GlobalPos here) { Held h = usable(p, false); if (h == null || worn(p)) return null; return new Net.DockEntry(here, SuitServer.CASE, SuitType.MK25, Paint.of(NanoStore.of(h.stack).peek(1)), (int) (100 * NanoCoreItem.energy(h.stack, false) / Math.max(1, NanoCoreItem.energy(h.stack, true))), 4, "", false); }
    /** A maleta que o peitoral carrega: vazia, so com o que o jogador vestia antes. */
    public static ItemStack kept(ItemStack chest) { ItemContainerContents c = chest.get(Reg.CASE.get()); return c == null ? ItemStack.EMPTY : c.copyOne(); }
    private static NanoStore empty(List<ItemStack> stash) { return new NanoStore(List.of(), stash); }
    /** Monta a maleta a partir de pecas soltas; quem chama ja as tirou de onde estavam. */
    public static ItemStack pack(List<ItemStack> pieces) {
        ItemStack c = new ItemStack(Reg.SUITCASE.get()); NanoStore s = empty(List.of()); for (int i = 0; i < 4; i++) { ItemStack q = pieces.get(i).copy(); q.remove(Reg.CASE.get()); s = s.with(i, q, ItemStack.EMPTY); } s.put(c); return c;
    }

    // ------------------------------------------------------------------ vestir e guardar
    public static boolean deploy(ServerPlayer p, int mode) {
        SuitState st = Suit.state(p); if (worn(p) || !p.isAlive() || p.isSpectator() || st.has(SuitState.DOCKED)) return false;
        for (EquipmentSlot s : Suit.SLOTS) if (Suit.at(p, s) != null) { if (mode != RESCUE) SuitServer.tell(p, "case_other"); return false; }
        Held h = usable(p, mode == RESCUE); if (h == null) { if (mode != RESCUE) { var l = cases(p); SuitServer.tell(p, l.isEmpty() ? "case_none" : why(l.get(0).stack)); } return false; }
        float yaw = p.getYRot(); if (mode == GROUND && !floor(p, yaw)) mode = AIR;
        NanoStore in = NanoStore.of(h.stack); ItemStack shell = h.stack.copy(); List<ItemStack> old = new ArrayList<>(); for (EquipmentSlot s : Suit.SLOTS) old.add(p.getItemBySlot(s).copy());
        empty(old).put(shell); h.set.accept(ItemStack.EMPTY);
        for (int i = 0; i < 4; i++) { ItemStack q = in.piece(i); if (i == 1) q.set(Reg.CASE.get(), ItemContainerContents.fromItems(List.of(shell))); Suit.swap(p, Suit.SLOTS[i], q); }
        begin(p, st, mode, false, yaw); if (mode != RESCUE) say(p, "on"); return true;
    }
    /** Dobra a armadura de volta e devolve o que o jogador vestia antes. quick: sem a cena no chao. */
    public static boolean fold(ServerPlayer p, boolean quick) {
        if (!worn(p)) return false; SuitState st = Suit.state(p); boolean air = p.isCreative() && p.getAbilities().flying; if (st.has(SuitState.FLIGHT)) SuitServer.setFlight(p, st, false); if (air) { p.getAbilities().flying = true; p.onUpdateAbilities(); }
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST), c = Suit.type(chest) == SuitType.MK25 ? kept(chest) : ItemStack.EMPTY; if (!c.is(Reg.SUITCASE.get())) c = new ItemStack(Reg.SUITCASE.get()); NanoStore was = c.has(Reg.NANO_STORE.get()) ? NanoStore.of(c) : empty(List.of()), s = empty(List.of());
        for (int i = 0; i < 4; i++) {
            EquipmentSlot e = Suit.SLOTS[i]; ItemStack back = was.stash(i); if (Suit.at(p, e) != SuitType.MK25) { if (!back.isEmpty()) p.getInventory().placeItemBackInInventory(back); continue; }
            ItemStack mine = p.getItemBySlot(e).copy(); mine.remove(Reg.CASE.get()); s = s.with(i, mine, ItemStack.EMPTY); Suit.swap(p, e, back);
        }
        s.put(c); st.set(SuitState.THERMAL | SuitState.FIRING | SuitState.BOOST, false);
        if (p.getMainHandItem().isEmpty()) p.setItemInHand(InteractionHand.MAIN_HAND, c); else if (!p.getInventory().add(c)) p.drop(c, false);
        if (p.isAlive()) begin(p, st, quick || !floor(p, p.getYRot()) ? AIR : GROUND, true, p.getYRot()); else Net.syncState(p); return true;
    }
    /** A doca ja trocou as pecas; aqui so comeca a cena, com a maleta na garra. */
    public static void docked(ServerPlayer p, boolean off) { Suit.state(p).foldAge = -1; Net.fx(p, off ? 7 : 6, p.position(), new Vec3(DOCK, p.getYRot(), 0)); }
    /** Pes firmes e espaco livre a frente para apoiar a maleta. */
    private static boolean floor(ServerPlayer p, float yaw) {
        if (!p.onGround() || p.isPassenger() || p.isInWater() || p.getAbilities().flying || p.isSleeping() || p.isFallFlying()) return false; Vec3 c = spot(p, yaw); ServerLevel l = p.serverLevel();
        return l.noCollision(new AABB(c.x - .32, c.y + .05, c.z - .32, c.x + .32, c.y + .5, c.z + .32)) && !l.getBlockState(BlockPos.containing(c.x, c.y - .06, c.z)).getCollisionShape(l, BlockPos.containing(c.x, c.y - .06, c.z)).isEmpty();
    }
    private static Vec3 spot(Entity p, float yaw) { return p.position().add(Vec3.directionFromRotation(0, yaw).scale(REACH)); }
    private static void begin(ServerPlayer p, SuitState s, int mode, boolean off, float yaw) {
        s.fold = mode; s.foldOff = off; s.foldAge = 0; s.foldAt = p.position();
        if (mode == GROUND) { s.dockTicks = time(mode, off); s.set(SuitState.DOCKED | SuitState.FOLDING, true); p.setDeltaMovement(Vec3.ZERO); }
        Net.syncState(p); Net.fx(p, off ? 7 : 6, mode == GROUND ? spot(p, yaw) : p.position(), new Vec3(mode, yaw, 0)); step(p, s);
    }

    // ------------------------------------------------------------------ tick
    /** Sons e trava da cena, um por instante marcante. */
    private static void step(ServerPlayer p, SuitState s) {
        if (s.foldAge < 0) return; int t = s.foldAge++, end = time(s.fold, s.foldOff);
        if (s.fold == GROUND) {
            if (t > 0 && p.position().distanceToSqr(s.foldAt) > 9) { s.foldAge = -1; s.set(SuitState.DOCKED | SuitState.FOLDING, false); Net.syncState(p); return; } // levado para longe: a armadura ja esta no corpo
            p.setDeltaMovement(0, Math.min(0, p.getDeltaMovement().y), 0); if (t > 0 && p.position().distanceToSqr(s.foldAt) > .01 && Math.abs(p.getY() - s.foldAt.y) < .5) SuitServer.place(p, s.foldAt); p.resetFallDistance();
            if (!s.foldOff) switch (t) { case 7 -> { play(p, net.minecraft.sounds.SoundEvents.ANVIL_LAND, .16f, 1.7f); play(p, Reg.LOCK.get(), .5f, .8f); } case 12 -> play(p, Reg.LOCK.get(), .8f, 1.3f); case 14 -> play(p, Reg.HATCH.get(), .7f, 1.5f); case 28, 38, 46, 56, 64, 72, 79 -> { play(p, Reg.SERVO_SOUND.get(), .55f, 1.05f + t * .005f); play(p, Reg.LOCK.get(), .35f, 1.2f + t * .006f); } case 90 -> play(p, Reg.LOCK.get(), .9f, 1); case 95 -> play(p, Reg.BEAM_READY.get(), .45f, 1.25f); default -> {} }
            else switch (t) { case 2 -> play(p, Reg.SERVO_SOUND.get(), .6f, 1.1f); case 10, 18, 26 -> { play(p, Reg.SERVO_SOUND.get(), .5f, 1.35f - t * .008f); play(p, Reg.LOCK.get(), .35f, 1.7f - t * .01f); } case 38 -> play(p, Reg.HATCH.get(), .6f, 1.7f); case 42 -> play(p, Reg.LOCK.get(), .8f, .95f); default -> {} }
        } else if (t == 0) { play(p, Reg.HATCH.get(), .7f, s.foldOff ? 1.5f : 1.8f); play(p, Reg.SERVO_SOUND.get(), .7f, s.fold == RESCUE ? 1.8f : 1.4f); } else if (t == end - 4) play(p, Reg.LOCK.get(), .8f, s.foldOff ? .95f : 1.15f);
        if (s.foldAge >= end) s.foldAge = -1;
    }
    private static void play(ServerPlayer p, net.minecraft.sounds.SoundEvent e, float v, float k) { SuitServer.sound(p, e, v, k); }
    static void tick(ServerPlayer p, SuitState s) {
        step(p, s); if (p.tickCount % 10 != 0) return;
        if (s.foldAge < 0 && worn(p)) for (EquipmentSlot e : Suit.SLOTS) if (Suit.at(p, e) == SuitType.MK25 && spent(p.getItemBySlot(e))) { fold(p, true); SuitServer.tell(p, "case_broken"); return; }
        gather(p);
    }
    /** Pecas soltas na mochila voltam para uma maleta, ou formam uma. */
    private static void gather(ServerPlayer p) {
        var inv = p.getInventory(); for (int i = 0; i < inv.items.size(); i++) if (inv.items.get(i).getItem() instanceof ExoArmorItem a && a.suit == SuitType.MK25) {
            ItemStack q = release(p, inv.items.get(i).copy()); int k = dev.exoarmors.block.DockBlockEntity.slot(a.getEquipmentSlot()); inv.items.set(i, ItemStack.EMPTY); boolean done = false;
            for (Held h : cases(p)) { NanoStore s = NanoStore.of(h.stack); if (!s.peek(k).isEmpty()) continue; ItemStack c = h.stack.copy(); s.with(k, q, ItemStack.EMPTY).put(c); h.set.accept(c); done = true; break; }
            if (!done) { ItemStack c = new ItemStack(Reg.SUITCASE.get()); empty(List.of()).with(k, q, ItemStack.EMPTY).put(c); inv.items.set(i, c); }
        }
    }
    /** O peitoral vai para uma doca: o que ele guardava volta para o jogador. */
    public static ItemStack release(ServerPlayer p, ItemStack chest) { ItemStack c = kept(chest); if (c.isEmpty()) return chest; NanoStore s = NanoStore.of(c); if (c.has(Reg.NANO_STORE.get())) for (int i = 0; i < 4; i++) if (!s.stash(i).isEmpty()) p.getInventory().placeItemBackInInventory(s.stash(i)); chest.remove(Reg.CASE.get()); return chest; }

    // ------------------------------------------------------------------ suporte de armadura
    /** Agachado com a maleta na mao, a armadura se monta no suporte. De mao vazia, um clique traz a maleta de volta, inteira. */
    @SubscribeEvent static void stand(PlayerInteractEvent.EntityInteractSpecific e) {
        Player pl = e.getEntity(); if (!(e.getTarget() instanceof net.minecraft.world.entity.decoration.ArmorStand a) || a.isMarker() || pl.isSpectator()) return; ItemStack held = pl.getItemInHand(e.getHand());
        boolean put = held.is(Reg.SUITCASE.get()) && pl.isSecondaryUseActive(), take = !put && held.isEmpty() && e.getHand() == InteractionHand.MAIN_HAND && worn(a) && !NanoServer.worn(pl); if (!put && !take) return;
        e.setCanceled(true); e.setCancellationResult(InteractionResult.sidedSuccess(pl.level().isClientSide)); if (!(pl instanceof ServerPlayer p) || Suit.state(p).has(SuitState.DOCKED)) return;
        if (put) {
            NanoStore s = NanoStore.of(held); for (int i = 0; i < 4; i++) if (!s.peek(i).isEmpty() && !a.getItemBySlot(Suit.SLOTS[i]).isEmpty()) { SuitServer.tell(p, "stand_full"); return; }
            ItemStack shell = held.copyWithCount(1); empty(List.of()).put(shell); for (int i = 0; i < 4; i++) { ItemStack q = s.piece(i); if (q.isEmpty()) continue; if (i == 1) q.set(Reg.CASE.get(), ItemContainerContents.fromItems(List.of(shell))); a.setItemSlot(Suit.SLOTS[i], q); }
            p.setItemInHand(e.getHand(), ItemStack.EMPTY); a.setShowArms(true);
        } else {
            ItemStack c = kept(a.getItemBySlot(EquipmentSlot.CHEST)); if (!c.is(Reg.SUITCASE.get())) c = new ItemStack(Reg.SUITCASE.get()); NanoStore s = empty(List.of());
            for (int i = 0; i < 4; i++) { EquipmentSlot q = Suit.SLOTS[i]; if (Suit.at(a, q) != SuitType.MK25) continue; ItemStack mine = a.getItemBySlot(q).copy(); mine.remove(Reg.CASE.get()); s = s.with(i, mine, ItemStack.EMPTY); a.setItemSlot(q, ItemStack.EMPTY); }
            s.put(c); p.setItemInHand(InteractionHand.MAIN_HAND, c);
        }
        Net.fx(a, put ? 6 : 7, a.position(), new Vec3(AIR, a.getYRot(), 0)); a.level().playSound(null, a, Reg.HATCH.get(), net.minecraft.sounds.SoundSource.PLAYERS, .7f, put ? 1.8f : 1.5f); a.level().playSound(null, a, Reg.SERVO_SOUND.get(), net.minecraft.sounds.SoundSource.PLAYERS, .7f, 1.4f); say(p, put ? "stand" : "taken");
    }

    // ------------------------------------------------------------------ energia
    /** Poe carga nas pecas, sem o limite por tick; devolve quanto coube. */
    private static int fill(ItemStack q, int n) { if (!(q.getItem() instanceof ExoArmorItem a)) return 0; int have = ExoArmorItem.energy(q), k = Math.min(n, a.capacity(q) - have); if (k > 0) q.set(Reg.ENERGY.get(), have + k); return Math.max(0, k); }
    /** Uma Celula Ionica vira carga de emergencia, repartida entre as pecas. */
    public static boolean feed(ItemStack c) {
        NanoStore s = NanoStore.of(c); int left = ExoConfig.get(ExoConfig.CASE_CELL), all = left; for (int pass = 0; pass < 2; pass++) for (int i = 0; i < 4 && left > 0; i++) { ItemStack q = s.piece(i); int k = fill(q, pass == 0 ? Math.min(left, all / 4) : left); if (k > 0) { left -= k; s = s.with(i, q, s.stash(i)); } }
        if (left == all) return false; s.put(c); return true;
    }
    /** Celula na mao: carrega a armadura vestida ou a maleta da mochila. */
    @SubscribeEvent static void cell(PlayerInteractEvent.RightClickItem e) {
        if (!e.getItemStack().is(Reg.ION_CELL.get())) return; Player pl = e.getEntity(); boolean on = worn(pl); if (!on && !pl.getInventory().hasAnyMatching(s -> s.is(Reg.SUITCASE.get()))) return;
        e.setCanceled(true); e.setCancellationResult(InteractionResult.sidedSuccess(pl.level().isClientSide)); if (!(pl instanceof ServerPlayer p)) return; boolean ok = false;
        if (on) { int left = ExoConfig.get(ExoConfig.CASE_CELL), all = left; for (int pass = 0; pass < 2; pass++) for (EquipmentSlot q : Suit.SLOTS) if (Suit.at(p, q) == SuitType.MK25 && left > 0) left -= fill(p.getItemBySlot(q), pass == 0 ? Math.min(left, all / 4) : left); ok = left < all; }
        else for (Held h : cases(p)) { ItemStack c = h.stack.copy(); if (feed(c)) { h.set.accept(c); ok = true; break; } }
        if (!ok) { SuitServer.tell(p, "case_full"); return; } e.getItemStack().consume(1, p); play(p, Reg.SHIELD_UP.get(), .5f, 1.6f); say(p, "cell");
    }

    // ------------------------------------------------------------------ resgate
    /** O Jervis abre a maleta em volta do jogador. Falso se ela nao pode ajudar agora. */
    static boolean rescue(ServerPlayer p) {
        Held h = usable(p, true); long now = p.server.overworld().getGameTime(); if (h == null || h.stack.getOrDefault(Reg.READY_AT.get(), 0L) > now) return false;
        h.stack.set(Reg.READY_AT.get(), now + ExoConfig.get(ExoConfig.RESCUE_WAIT)); if (deploy(p, RESCUE)) return true; h.stack.remove(Reg.READY_AT.get()); return false;
    }
    /** Um golpe que mataria encontra a armadura ja fechada. Ela e fragil: absorver isso custa um quarto do casco. */
    @SubscribeEvent(priority = EventPriority.LOWEST) static void save(LivingDamageEvent.Pre e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.isCreative() || Suit.wearing(p) || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || e.getNewDamage() < p.getHealth() + p.getAbsorptionAmount()) return;
        if (!JervisAlerts.saves(p) || !rescue(p)) return; e.setNewDamage(0); p.invulnerableTime = 40; p.resetFallDistance(); p.clearFire(); if (p.getHealth() < 6) p.setHealth(6);
        for (EquipmentSlot q : Suit.SLOTS) { ItemStack s = p.getItemBySlot(q); s.setDamageValue(Math.min(s.getMaxDamage() - 1, s.getDamageValue() + s.getMaxDamage() / 4)); }
        p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 40, .35, .6, .35, .3); JervisAlerts.say(p, 2, "help.case"); Awards.give(p, "lifesaver");
    }
    private CaseServer() {}
}
