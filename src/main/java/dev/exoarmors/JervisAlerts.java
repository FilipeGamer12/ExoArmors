package dev.exoarmors;

import dev.exoarmors.data.*;
import dev.exoarmors.item.*;
import dev.exoarmors.net.Net;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** O que o Jervis fala sem ninguem perguntar, e o que ele faz para manter o jogador vivo. Cada aviso tem a propria chave nas Preferencias. */
@EventBusSubscriber(modid = ExoArmors.ID)
public final class JervisAlerts {
    /** Avisos, um bit cada, na ordem da tela. RESCUE e FLEE sao acoes. */
    public static final int FUEL = 1, COOLANT = 2, HULL = 4, POWER = 8, ORE = 16, ITEM = 32, STRUCTURE = 64, VITALS = 128, TOOL = 256, BAG = 512, WEATHER = 1024, EFFECT = 2048, BOSS = 4096, RESCUE = 8192, FLEE = 16384, ALL = 32767;
    public static final String[] NAMES = {"fuel", "coolant", "hull", "power", "ore", "item", "structure", "vitals", "tool", "bag", "weather", "effect", "boss", "rescue", "flee"};
    public static final TagKey<Block> RARE = TagKey.create(Registries.BLOCK, ExoArmors.id("jervis_rare_ores")); public static final TagKey<Structure> COMMON = TagKey.create(Registries.STRUCTURE, ExoArmors.id("jervis_common_structures"));

    /** O que ja foi dito nesta sessao. */
    private static final class Memory { final Map<String, Integer> said = new HashMap<>(); final Set<BlockPos> ores = new HashSet<>(); final Set<Integer> items = new HashSet<>(); final Set<String> places = new HashSet<>(); final Set<Integer> bosses = new HashSet<>(); boolean rain, thunder; int night = -1; ResourceLocation level; }
    public static final TagKey<Item> TREASURE = TagKey.create(Registries.ITEM, ExoArmors.id("jervis_rare_items"));
    private static final Map<ServerPlayer, Memory> MIND = new WeakHashMap<>();
    /** Fala no maximo uma vez a cada wait ticks; low falso rearma o aviso, para ele voltar a valer na proxima queda. */
    private static boolean once(ServerPlayer p, Memory m, String key, boolean low, int wait) {
        if (!low) { m.said.remove(key); return false; } Integer t = m.said.get(key); if (t != null && p.tickCount - t < wait && t <= p.tickCount) return false; m.said.put(key, p.tickCount); return true;
    }
    private static Component t(String k, Object... a) { return Component.translatable("jervis.exoarmors." + k, a); }
    static void say(ServerPlayer p, int tone, String k, Object... a) { JervisServer.say(p, tone, t(k, a)); }

    static void tick(ServerPlayer p, SuitState s) {
        int on = Research.of(p).jervis.alerts; Memory m = MIND.computeIfAbsent(p, k -> new Memory()); if (!p.level().dimension().location().equals(m.level)) { m.level = p.level().dimension().location(); m.ores.clear(); m.rain = p.level().isRaining(); m.thunder = p.level().isThundering(); }
        if (p.tickCount % 20 == 0) { suit(p, m, on); body(p, m, on); }
        if (p.tickCount % 40 == 10) { sky(p, m, on); around(p, m, on); }
        if (p.tickCount % 100 == 30 && (on & ORE) != 0) ores(p, m);
        if (p.tickCount % 100 == 60 && (on & STRUCTURE) != 0) structures(p, m);
    }
    private static boolean wears(ServerPlayer p) { for (EquipmentSlot s : Suit.SLOTS) if (Suit.at(p, s) != null) return true; return false; }

    // ------------------------------------------------------------------ armadura e reator
    private static void suit(ServerPlayer p, Memory m, int on) {
        if (!wears(p)) return; long e = Suit.energy(p), max = Math.max(1, Suit.capacity(p));
        if ((on & POWER) != 0) { if (once(p, m, "power5", e * 20 < max, 1200)) say(p, 2, "alert.power.critical", 100 * e / max); else if (once(p, m, "power20", e * 5 < max, 6000)) say(p, 2, "alert.power", 100 * e / max); }
        if ((on & HULL) != 0) { int worst = 100; ItemStack w = ItemStack.EMPTY; for (EquipmentSlot q : Suit.SLOTS) { ItemStack i = p.getItemBySlot(q); if (Suit.type(i) == null) continue; int h = 100 - 100 * i.getDamageValue() / Math.max(1, i.getMaxDamage()); if (h < worst) { worst = h; w = i; } } if (once(p, m, "hull10", worst < 10, 1200)) say(p, 2, "alert.hull.critical", w.getHoverName(), worst); else if (once(p, m, "hull30", worst < 30, 6000)) say(p, 2, "alert.hull", w.getHoverName(), worst); }
        ItemStack c = p.getItemBySlot(EquipmentSlot.CHEST); Modules k = Modules.of(c); boolean fis = k.on(SuitModule.FISSION), fus = k.on(SuitModule.FUSION); if (Suit.type(c) != SuitType.MK4 || !fis && !fus) return; Reactor r = Reactor.of(c); float left = ReactorGrid.left(c, fis); var inv = p.getInventory();
        if ((on & FUEL) != 0 && !r.has(Reactor.OFF)) {
            boolean spare = inv.hasAnyMatching(q -> fis ? ReactorGrid.rod(q) : ReactorGrid.fuel(q) && CellItem.water(q) > 100); if (once(p, m, "fuel0", left <= 0, 6000)) say(p, 2, fis ? "alert.fuel.out" : "alert.water.out"); else if (once(p, m, "fuel", left > 0 && left < .15f && !(spare && r.has(Reactor.AUTO)), 6000)) say(p, 2, fis ? "alert.fuel" : "alert.water", Math.max(1, Math.round(left * 100)), minutes(c, fis, left)); }
        if ((on & COOLANT) != 0 && fis) { double u = ReactorGrid.units(ReactorGrid.of(c)); boolean dry = r.out() > 0 && u > 0 && r.coolant() < Reactor.COOLANT * Reactor.size(p) / 6; if (once(p, m, "heat", r.heat() > Reactor.HOT / 3 && r.lock() == 0, 400)) say(p, 2, "alert.heat", 100 * r.heat() / Reactor.HOT); else if (once(p, m, "coolant", dry, 3600)) say(p, 2, "alert.coolant", Math.max(1, (int) (r.coolant() / Math.max(.1, u * .25)) / 20)); }
    }
    private static int minutes(ItemStack c, boolean fis, float left) { return Math.max(1, Math.round(left * (fis ? FuelRodItem.full() : Reactor.WATER * 20) / 1200f)); }

    // ------------------------------------------------------------------ jogador
    private static void body(ServerPlayer p, Memory m, int on) {
        if ((on & VITALS) != 0) { if (once(p, m, "health", p.getHealth() < p.getMaxHealth() * .35f, 600)) say(p, 2, "alert.health", Math.round(p.getHealth()), Math.round(p.getMaxHealth())); if (once(p, m, "food", p.getFoodData().getFoodLevel() <= 6, 3600)) say(p, 0, "alert.food"); if (once(p, m, "air", p.getAirSupply() < p.getMaxAirSupply() / 4, 400)) say(p, 2, "alert.air"); }
        if ((on & TOOL) != 0) { ItemStack h = p.getMainHandItem(); int left = h.isDamageableItem() ? h.getMaxDamage() - h.getDamageValue() : 9999; if (once(p, m, "tool" + h.getItem(), h.isDamageableItem() && left <= Math.max(5, h.getMaxDamage() / 20), 3600)) say(p, 2, "alert.tool", h.getHoverName(), left); }
        if ((on & BAG) != 0 && once(p, m, "bag", p.getInventory().getFreeSlot() < 0, 12000)) say(p, 0, "alert.bag");
        if ((on & EFFECT) != 0) for (MobEffectInstance e : p.getActiveEffects()) if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL && e.getDuration() > 60 && once(p, m, "effect" + e.getDescriptionId(), true, 1200)) { say(p, 2, "alert.effect", e.getEffect().value().getDisplayName(), Math.max(1, e.getDuration() / 20)); break; }
    }
    private static void sky(ServerPlayer p, Memory m, int on) {
        ServerLevel l = p.serverLevel(); if (!l.dimensionType().hasSkyLight() || l.dimensionType().hasFixedTime()) return; boolean rain = l.isRaining(), th = l.isThundering(); int d = (int) (l.getDayTime() % 24000), day = (int) (l.getDayTime() / 24000);
        if ((on & WEATHER) != 0) { if (th && !m.thunder) say(p, 2, "alert.thunder"); else if (rain && !m.rain) say(p, 0, "alert.rain"); if (d >= 11500 && d < 12800 && m.night != day) { m.night = day; say(p, 0, "alert.night"); } } m.rain = rain; m.thunder = th;
    }

    // ------------------------------------------------------------------ arredores
    private static void around(ServerPlayer p, Memory m, int on) {
        if ((on & ITEM) != 0) for (ItemEntity e : p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(16), e -> !p.getUUID().equals(e.getOwner() == null ? null : e.getOwner().getUUID()))) { ItemStack s = e.getItem(); if (s.getRarity().ordinal() < Rarity.RARE.ordinal() && !s.isEnchanted() && !s.is(TREASURE) || !m.items.add(e.getId())) continue; say(p, 1, "alert.item", s.getHoverName(), (int) e.distanceTo(p), JervisServer.way(p, e.position())); break; }
        if ((on & BOSS) != 0) for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(48), e -> e != p && e.isAlive() && (e.getMaxHealth() >= 150 && e instanceof net.minecraft.world.entity.monster.Enemy || e.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)))) if (m.bosses.add(e.getId())) { say(p, 2, "alert.boss", e.getDisplayName(), Math.round(e.getMaxHealth()), (int) e.distanceTo(p), JervisServer.way(p, e.position())); break; }
    }
    private static void ores(ServerPlayer p, Memory m) {
        ServerLevel l = p.serverLevel(); BlockPos c = p.blockPosition(); int r = 12; Predicate<BlockState> is = s -> s.is(RARE); BlockPos best = null; Block kind = null; int n = 0; List<BlockPos> found = new ArrayList<>();
        for (int cx = c.getX() - r >> 4; cx <= c.getX() + r >> 4; cx++) for (int cz = c.getZ() - r >> 4; cz <= c.getZ() + r >> 4; cz++) for (int sy = c.getY() - r >> 4; sy <= c.getY() + r >> 4; sy++) {
            LevelChunk k = l.getChunkSource().getChunkNow(cx, cz); if (k == null || sy < l.getMinSection() || sy >= l.getMaxSection()) continue; LevelChunkSection q = k.getSection(l.getSectionIndexFromSectionY(sy)); if (q.hasOnlyAir() || !q.maybeHas(is)) continue;
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) { BlockState b = q.getBlockState(x, y, z); if (!is.test(b)) continue; BlockPos at = new BlockPos((cx << 4) + x, (sy << 4) + y, (cz << 4) + z); if (at.distSqr(c) <= r * r && !m.ores.contains(at)) { found.add(at); if (best == null || at.distSqr(c) < best.distSqr(c)) { best = at; kind = b.getBlock(); } } }
        }
        if (best == null) return; Integer last = m.said.get("ore"); if (last != null && p.tickCount - last < 600 && last <= p.tickCount) return; m.said.put("ore", p.tickCount); m.ores.addAll(found); Predicate<BlockState> same = JervisServer.same(kind); for (BlockPos q : found) if (same.test(l.getBlockState(q))) n++;
        say(p, 1, "alert.ore", n, kind.getName(), (int) Math.sqrt(best.distSqr(c)), JervisServer.way(p, best.getCenter()));
    }
    private static void structures(ServerPlayer p, Memory m) {
        ServerLevel l = p.serverLevel(); ChunkPos c = p.chunkPosition(); var reg = l.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) { LevelChunk k = l.getChunkSource().getChunkNow(c.x + x, c.z + z); if (k == null) continue;
            for (var e : k.getAllStarts().entrySet()) { StructureStart st = e.getValue(); if (!st.isValid() || reg.wrapAsHolder(e.getKey()).is(COMMON)) continue; ResourceLocation id = reg.getKey(e.getKey()); if (id == null || !m.places.add(id + "@" + k.getPos().toLong())) continue; Vec3 at = st.getBoundingBox().getCenter().getCenter(); say(p, 1, "alert.structure", JervisServer.pretty(id), (int) at.distanceTo(p.position()), JervisServer.way(p, at)); return; } }
    }

    // ------------------------------------------------------------------ salvar a vida
    /** A armadura que o nucleo traz tambem conta: o Jervis pode morar no capacete dela. */
    private static boolean near(ServerPlayer p) { return JervisServer.on(p) || dev.exoarmors.data.JervisFn.CORE.in(Research.of(p).jervis.link) && NanoServer.cores(p).stream().anyMatch(h -> Modules.of(NanoStore.of(h.stack()).peek(0)).on(SuitModule.JERVIS)); }
    /** Veste o que chegar mais rapido: o nucleo na hora, ou a melhor armadura de uma doca. */
    private static boolean equip(ServerPlayer p, SuitState s) {
        if (wears(p) || s.has(SuitState.DOCKED) || p.isCreative() || p.isSpectator()) return false; if (p.tickCount - s.called < 200 && s.called > 0 && s.called <= p.tickCount) return false; s.called = p.tickCount;
        if (NanoServer.cores(p).stream().anyMatch(h -> NanoStore.of(h.stack()).count() > 0 && NanoCoreItem.energy(h.stack(), false) > 0) && NanoServer.deploy(p, true)) { say(p, 2, "help.core"); Awards.give(p, "lifesaver"); return true; }
        if (CaseServer.rescue(p)) { say(p, 2, "help.case"); Awards.give(p, "lifesaver"); return true; } // ela ja esta com o jogador: chega antes das docas
        if (SuitServer.summon(p)) { say(p, 2, "help.summon"); Awards.give(p, "lifesaver"); return true; } String no = SuitServer.blocked(p); if (no != null) say(p, 2, "help." + no); return false;
    }
    /** O Jervis pode agir por conta propria para salvar este jogador? */
    static boolean saves(ServerPlayer p) { return (Research.of(p).jervis.alerts & RESCUE) != 0 && JervisServer.on(p); }
    /** Queda que mataria: a armadura chega antes do chao. */
    static void falling(ServerPlayer p) { if ((Research.of(p).jervis.alerts & RESCUE) == 0 || wears(p) || p.isCreative()) return; HitResult h = p.level().clip(new ClipContext(p.position(), p.position().add(0, -40, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p)); if (h.getType() != HitResult.Type.MISS && near(p) && p.getHealth() <= p.fallDistance + (p.getY() - dev.exoarmors.compat.Ships.hit(p.level(), h).y) - 3) equip(p, Suit.state(p)); }
    @SubscribeEvent static void hurt(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || p.isCreative()) return; int on = Research.of(p).jervis.alerts; if ((on & (RESCUE | FLEE)) == 0 || !near(p)) return; SuitState s = Suit.state(p); float part = p.getHealth() / p.getMaxHealth();
        if ((on & RESCUE) != 0 && (part < .5f || e.getNewDamage() >= p.getHealth())) equip(p, s);
        if ((on & FLEE) != 0 && part < .3f && Suit.canFly(p) && Suit.energy(p) > 20_000 && !s.has(SuitState.DOCKED) && !(p.tickCount - s.fled < 400 && s.fled > 0 && s.fled <= p.tickCount)) { s.fled = p.tickCount; flee(p, s); }
    }
    /** Para a doca ou cama mais proxima; sem nenhuma por perto, para longe do perigo, pelo alto. */
    private static void flee(ServerPlayer p, SuitState s) {
        if (s.has(SuitState.CLOAK)) s.set(SuitState.CLOAK, false); if (!s.has(SuitState.SHIELD) && !s.has(SuitState.DOME) && !s.has(SuitState.BROKEN) && SuitServer.canShield(p)) { s.set(SuitState.SHIELD, true); Net.syncState(p); }
        GlobalPos best = null; double far = 600 * 600; List<GlobalPos> l = new ArrayList<>(Research.of(p).docks); if (p.getRespawnPosition() != null) l.add(GlobalPos.of(p.getRespawnDimension(), p.getRespawnPosition()));
        for (GlobalPos g : l) { if (g.dimension() != p.level().dimension() || dev.exoarmors.compat.Ships.away(p.level(), g.pos())) continue; Vec3 at = dev.exoarmors.compat.Ships.real(p.level(), g.pos()); double d = at.distanceToSqr(p.position()); if (d > 24 * 24 && d < far) { far = d; best = GlobalPos.of(g.dimension(), BlockPos.containing(at)); } }
        if (best == null) { LivingEntity by = p.getLastHurtByMob(); Vec3 away = by == null ? p.getLookAngle().scale(-1) : p.position().subtract(by.position()); away = away.multiply(1, 0, 1); away = away.lengthSqr() < .01 ? new Vec3(1, 0, 0) : away.normalize(); boolean roof = p.level().dimensionType().hasCeiling(); best = GlobalPos.of(p.level().dimension(), BlockPos.containing(p.position().add(away.scale(roof ? 45 : 30)).add(0, roof ? 6 : 38, 0))); }
        say(p, 2, "help.flee"); PacketDistributor.sendToPlayer(p, new Net.Flee(Optional.of(best)));
    }
    private JervisAlerts() {}
}
