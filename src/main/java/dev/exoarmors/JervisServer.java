package dev.exoarmors;

import dev.exoarmors.block.*;
import dev.exoarmors.compat.WirelessNet;
import dev.exoarmors.data.*;
import dev.exoarmors.entity.ExoBolt;
import dev.exoarmors.item.*;
import dev.exoarmors.net.Net;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.*;
import net.neoforged.neoforge.network.PacketDistributor;

/** O Jervis: assistente que mora no capacete a partir da MK3. Tudo que ele descobre ou faz acontece aqui; o cliente so mostra. */
public final class JervisServer {
    public static final int ORE = 0, ENCHANTED = 1, PLACES = 2, MARK = 3, UNMARK = 4, SITE = 5, TOGGLE = 6, BUTLER = 7, SLOT = 8, ITEM = 9, STATUS = 10, THREATS = 11, CLEAR = 12, ALERT = 13;
    /** No capacete como modulo, ou no ouvido pelo Comunicador. */
    public static boolean on(Player p) { return carried(p) && !unlinked(p) && JervisFn.CORE.in(Research.of(p).jervis.link); }
    /** Este servidor de casa sabe fazer isso e alcanca o jogador? */
    public static boolean can(Player p, JervisFn f) { return on(p) && f.in(Research.of(p).jervis.link); }
    /** Confere quem atende o jogador e avisa quando o sinal cai ou volta. */
    public static void link(ServerPlayer p) {
        Jervis j = Research.of(p).jervis; int now = !module(p) && CommunicatorItem.worn(p) ? comm(p) : ServerData.reach(p, null); /* sem nada vestido, ja deixa pronto para responder na hora */ if (now == j.link) return; boolean had = JervisFn.CORE.in(j.link), has = JervisFn.CORE.in(now); j.link = now; Net.syncData(p);
        if (had != has && carried(p) && p.tickCount > 100) p.displayClientMessage(t(has ? "link.on" : "link.off").copy().withColor(has ? 0xFFD27A : 0xFF6B5A), true);
    }
    public static boolean carried(Player p) { return module(p) || CommunicatorItem.worn(p); }
    private static boolean module(Player p) { return Modules.active(p, SuitModule.JERVIS) > 0; }
    /** O Comunicador so fala com o servidor a que foi vinculado. */
    private static int comm(ServerPlayer p) { GlobalPos g = dev.exoarmors.block.Moved.now(p.server, CommunicatorItem.link(p)); return g == null && ExoConfig.get(ExoConfig.JERVIS_SERVER) ? 0 : ServerData.reach(p, g); }
    /** Falta vincular o Comunicador? */
    public static boolean unlinked(Player p) { return ExoConfig.get(ExoConfig.JERVIS_SERVER) && !module(p) && CommunicatorItem.worn(p) && CommunicatorItem.link(p) == null; }
    private static Component t(String k, Object... a) { return Component.translatable("jervis.exoarmors." + k, a); }
    static void say(ServerPlayer p, int tone, Component... l) { if (Research.of(p).jervis.has(Jervis.VOICE)) PacketDistributor.sendToPlayer(p, new Net.JervisSay(List.of(l), tone)); }
    private static void report(ServerPlayer p, List<Component> l) { PacketDistributor.sendToPlayer(p, new Net.JervisSay(l, 1)); }

    private static final Map<ServerPlayer, Item> TRACKING = new WeakHashMap<>();
    private static final Map<ServerPlayer, Map<Integer, Integer>> WARNED = new WeakHashMap<>();

    public static void act(ServerPlayer p, int action, String arg, int n) {
        Jervis j = Research.of(p).jervis; boolean live = on(p);
        if (action == TOGGLE) { int f = n & 0xFF; if (Integer.bitCount(f) == 1) { j.flip(f); if (f == Jervis.GUARD && !can(p, JervisFn.GUARD)) { j.flip(f); say(p, 2, t("fn.locked", JervisFn.GUARD.title())); return; } if (f == Jervis.GUARD) say(p, 1, t(!j.has(f) ? "guard.off" : Suit.core(p) == null ? "guard.unarmed" : "guard.on")); Net.syncData(p); } return; }
        if (action == ALERT) { if (Integer.bitCount(n) == 1 && (n & JervisAlerts.ALL) != 0) { j.alerts ^= n; Net.syncData(p); } return; }
        if (action == SLOT) { if (n >= 0 && n < 36) { j.slots ^= 1L << n; Net.syncData(p); } return; }
        if (action == ITEM) { ResourceLocation id = ResourceLocation.tryParse(arg); Item i = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id); if (i != Items.AIR && !j.items.remove(i) && j.items.size() < Jervis.ITEMS) j.items.add(i); Net.syncData(p); return; }
        if (action == CLEAR) { j.items.clear(); Net.syncData(p); return; }
        if (action == UNMARK) { if (n >= 0 && n < j.marks.size()) { j.marks.remove(n); Net.syncData(p); } return; }
        if (!live) return;
        JervisFn need = switch (action) { case ORE -> JervisFn.ORE; case ENCHANTED -> JervisFn.ENCHANT; case PLACES, MARK -> JervisFn.NAV; case BUTLER -> JervisFn.BUTLER; case THREATS -> JervisFn.THREATS; default -> JervisFn.CORE; };
        if (!can(p, need)) { say(p, 2, t("fn.locked", need.title())); return; }
        switch (action) {
            case ORE -> { ResourceLocation id = ResourceLocation.tryParse(arg); Item i = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id); if (n == 0 || !(i instanceof BlockItem)) { TRACKING.remove(p); PacketDistributor.sendToPlayer(p, new Net.Blips(0, 0, List.of())); say(p, 0, t("ore.stop")); } else { TRACKING.put(p, i); ores(p, true); } }
            case ENCHANTED -> enchanted(p);
            case PLACES -> places(p, n);
            case MARK -> { if (j.marks.size() >= Jervis.MARKS) { say(p, 2, t("mark.full")); return; } String s = arg.strip(); if (s.length() > 24) s = s.substring(0, 24); if (s.isEmpty()) s = "#" + (j.marks.size() + 1); j.marks.add(new Jervis.Mark(s, GlobalPos.of(p.level().dimension(), p.blockPosition()), Math.clamp(n & 0xFF, 0, Jervis.ICONS - 1), n >>> 8 & 0xFFFFFF)); Net.syncData(p); say(p, 1, t("mark.done", s)); }
            case SITE -> site(p);
            case BUTLER -> butler(p, false);
            case STATUS -> status(p);
            case THREATS -> threats(p);
            default -> {}
        }
    }

    // ------------------------------------------------------------------ tick
    static void tick(ServerPlayer p, SuitState s) {
        if (p.tickCount % 20 == 0) link(p);
        if (p.tickCount % 5 != 0) return; if (p.fallDistance > 12) JervisAlerts.falling(p); if (!on(p)) { TRACKING.remove(p); return; }
        JervisAlerts.tick(p, s); Jervis j = Research.of(p).jervis; if (p.tickCount % 20 == 0) Suit.drain(p, ExoConfig.get(SuitModule.JERVIS.config().cost) * 20);
        if (p.tickCount % 40 == 0 && TRACKING.containsKey(p) && can(p, JervisFn.ORE)) ores(p, false);
        if (j.has(Jervis.EMERGENCY) && can(p, JervisFn.EMERGENCY)) emergency(p, s);
        if (p.tickCount % 10 == 0 && j.has(Jervis.THREATS) && can(p, JervisFn.THREATS)) watch(p);
        if (j.has(Jervis.GUARD) && can(p, JervisFn.GUARD)) { if (s.guard > 0) s.guard -= 5; else guard(p, s); }
        if (j.has(Jervis.AUTO) && can(p, JervisFn.BUTLER) && p.tickCount % 200 == 0) butler(p, true);
    }

    // ------------------------------------------------------------------ rastreador de minerios
    private static final TagKey<Block> ORES = net.neoforged.neoforge.common.Tags.Blocks.ORES;
    /** O mesmo minerio em qualquer pedra: ferro comum, de ardosia ou de outro mod. */
    public static Predicate<BlockState> same(Block b) {
        List<TagKey<Block>> tags = b.builtInRegistryHolder().tags().filter(k -> k.location().getNamespace().equals("c") && k.location().getPath().startsWith("ores/")).toList();
        return s -> { if (s.is(b)) return true; for (var k : tags) if (s.is(k)) return true; return false; };
    }
    private static int sensors(ServerPlayer p, int r) { return can(p, JervisFn.SENSORS) ? Math.min(128, r * 3 / 2) : r; }
    private static void ores(ServerPlayer p, boolean first) {
        Item i = TRACKING.get(p); Block b = ((BlockItem) i).getBlock(); int r = sensors(p, ExoConfig.get(ExoConfig.ORE_RANGE)); Predicate<BlockState> is = same(b); ServerLevel l = p.serverLevel(); BlockPos c = p.blockPosition(); List<BlockPos> found = new ArrayList<>();
        for (int cx = c.getX() - r >> 4; cx <= c.getX() + r >> 4; cx++) for (int cz = c.getZ() - r >> 4; cz <= c.getZ() + r >> 4; cz++) {
            LevelChunk k = l.getChunkSource().getChunkNow(cx, cz); if (k == null) continue; LevelChunkSection[] ss = k.getSections();
            for (int q = 0; q < ss.length; q++) {
                int y0 = SectionPos.sectionToBlockCoord(k.getSectionYFromSectionIndex(q)); if (y0 > c.getY() + r || y0 + 15 < c.getY() - r || ss[q].hasOnlyAir() || !ss[q].maybeHas(is)) continue;
                for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) if (is.test(ss[q].getBlockState(x, y, z))) { BlockPos at = new BlockPos((cx << 4) + x, y0 + y, (cz << 4) + z); if (at.distSqr(c) <= r * r) found.add(at); }
            }
        }
        found.sort(Comparator.comparingDouble(q -> q.distSqr(c))); ItemStack icon = new ItemStack(i); int col = tint(b);
        PacketDistributor.sendToPlayer(p, new Net.Blips(0, 60, found.stream().limit(40).map(q -> new Net.Blip(q, icon, col)).toList()));
        if (!first) return; if (found.isEmpty()) say(p, 0, t("ore.none", icon.getHoverName(), r)); else { BlockPos q = found.get(0); say(p, 1, t("ore.found", found.size(), icon.getHoverName(), (int) Math.sqrt(q.distSqr(c)), t("dir." + dir(p, q.getCenter())))); Awards.give(p, "jervis"); }
    }
    private static final Map<String, Integer> TINT = Map.ofEntries(Map.entry("diamond", 0x5DECF5), Map.entry("iron", 0xE8B89A), Map.entry("gold", 0xFFE24B), Map.entry("copper", 0xF08A5C), Map.entry("redstone", 0xFF4040), Map.entry("lapis", 0x5A8CFF), Map.entry("emerald", 0x41F384), Map.entry("coal", 0xB4BCC4), Map.entry("netherite_scrap", 0xD08A5A), Map.entry("quartz", 0xF4EFE8), Map.entry("uranium", 0x9BE84A), Map.entry("osmium", 0xA8D0E8), Map.entry("tin", 0xD8E4EC), Map.entry("lead", 0xA89AD8), Map.entry("fluorite", 0xC8F0F0), Map.entry("zinc", 0xC8E0B0), Map.entry("silver", 0xDCE8F4), Map.entry("nickel", 0xE4DCA8), Map.entry("aluminum", 0xE0D8D0));
    /** Cor dos marcadores pela familia do minerio; as desconhecidas ganham uma cor propria e estavel. */
    static int tint(Block b) {
        for (var k : b.builtInRegistryHolder().tags().toList()) if (k.location().getPath().startsWith("ores/") && TINT.containsKey(k.location().getPath().substring(5))) return TINT.get(k.location().getPath().substring(5));
        return Mth.hsvToRgb((BuiltInRegistries.BLOCK.getKey(b).hashCode() & 0xFF) / 255f, .55f, 1) & 0xFFFFFF;
    }
    /** Direcao em relacao ao olhar: front, right, back, left, up ou down. */
    static Component way(Player p, Vec3 v) { return t("dir." + dir(p, v)); }
    private static String dir(Player p, Vec3 v) {
        Vec3 d = v.subtract(p.getEyePosition()); if (Math.abs(d.y) > d.horizontalDistance() * 1.5) return d.y > 0 ? "up" : "down";
        float a = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-d.x, d.z)) - p.getYRot()); return Math.abs(a) < 45 ? "front" : Math.abs(a) > 135 ? "back" : a > 0 ? "right" : "left";
    }

    // ------------------------------------------------------------------ radar de encantamentos
    /** 0 nada, 1 equipamento encantado, 2 livro, 3 maca dourada encantada. */
    private static int magic(ItemStack s, int deep) {
        if (s.isEmpty()) return 0; if (s.is(Items.ENCHANTED_GOLDEN_APPLE)) return 3; if (s.is(Items.ENCHANTED_BOOK)) return 2; if (s.isEnchanted()) return 1;
        int best = 0; if (deep > 0) { var c = s.get(DataComponents.CONTAINER); if (c != null) for (ItemStack q : c.nonEmptyItems()) best = Math.max(best, magic(q, deep - 1)); var b = s.get(DataComponents.BUNDLE_CONTENTS); if (b != null) for (ItemStack q : b.items()) best = Math.max(best, magic(q, deep - 1)); }
        return best;
    }
    private static final int[] COLORS = {0x8A94A0, 0x5AD8FF, 0xC07CFF, 0xFFD23C};
    private static void enchanted(ServerPlayer p) {
        if (!ExoConfig.get(ExoConfig.SEE_CONTAINERS)) { say(p, 2, t("enchant.forbidden")); return; }
        ServerLevel l = p.serverLevel(); int r = sensors(p, ExoConfig.get(ExoConfig.CHEST_RANGE)); List<Net.Blip> out = new ArrayList<>(); int[] n = new int[4]; int looked = 0;
        for (BlockEntity be : blocks(p, r)) {
            if (be instanceof DockBlockEntity || be instanceof RackBlockEntity || be instanceof BenchBlockEntity || be instanceof ServerBlockEntity) continue; List<ItemStack> in = new ArrayList<>(); boolean sealed = false;
            if (be instanceof net.minecraft.world.RandomizableContainer q && q.getLootTable() != null) { looked++; if (q.getLootTableSeed() == 0) sealed = true; else in = loot(l, q.getLootTable(), q.getLootTableSeed(), be.getBlockPos().getCenter()); }
            else { IItemHandler h = handler(l, be); if (h == null) continue; looked++; for (int i = 0; i < Math.min(512, h.getSlots()); i++) in.add(h.getStackInSlot(i)); }
            mark(out, n, in, dev.exoarmors.compat.Ships.aboard(l, be.getBlockPos()) ? BlockPos.containing(dev.exoarmors.compat.Ships.real(l, be.getBlockPos())) : be.getBlockPos(), sealed ? new ItemStack(be.getBlockState().getBlock()) : null);
        }
        for (Entity e : l.getEntities(p, new AABB(p.blockPosition()).inflate(r), e -> e instanceof ContainerEntity || e instanceof ItemFrame || e instanceof ItemEntity)) {
            if (e instanceof ItemFrame f) mark(out, n, List.of(f.getItem()), e.blockPosition(), null); else if (e instanceof ItemEntity i) mark(out, n, List.of(i.getItem()), e.blockPosition(), null);
            else if (e instanceof ContainerEntity c) { looked++; List<ItemStack> in = new ArrayList<>(); boolean sealed = c.getLootTable() != null && c.getLootTableSeed() == 0; if (c.getLootTable() == null) in.addAll(c.getItemStacks()); else if (!sealed) in = loot(l, c.getLootTable(), c.getLootTableSeed(), e.position()); mark(out, n, in, e.blockPosition(), sealed ? new ItemStack(Items.CHEST_MINECART) : null); }
        }
        PacketDistributor.sendToPlayer(p, new Net.Blips(1, 900, out.stream().limit(64).toList())); List<Component> say = new ArrayList<>();
        if (n[1] + n[2] + n[3] == 0) say.add(t("enchant.none", looked)); else { say.add(t("enchant.found", n[1] + n[2] + n[3], looked)); if (n[3] > 0) say.add(t("enchant.apple", n[3])); if (n[2] > 0) say.add(t("enchant.book", n[2])); if (n[1] > 0) say.add(t("enchant.gear", n[1])); Awards.give(p, "jervis"); }
        if (n[0] > 0) say.add(t("enchant.sealed", n[0])); say(p, n[1] + n[2] + n[3] > 0 ? 1 : 0, say.toArray(Component[]::new));
    }
    private static void mark(List<Net.Blip> out, int[] n, List<ItemStack> in, BlockPos at, ItemStack sealed) {
        int best = 0; ItemStack show = ItemStack.EMPTY; for (ItemStack s : in) { int k = magic(s, 2); if (k > best) { best = k; show = s; } }
        if (best > 0) { n[best]++; out.add(new Net.Blip(at, new ItemStack(show.getItem()), COLORS[best])); } else if (sealed != null) { n[0]++; out.add(new Net.Blip(at, sealed, COLORS[0])); }
    }
    /** Bau de estrutura que ninguem abriu: com a semente gravada da para saber o conteudo sem gerar nada. */
    private static List<ItemStack> loot(ServerLevel l, ResourceKey<LootTable> k, long seed, Vec3 at) { return l.getServer().reloadableRegistries().getLootTable(k).getRandomItems(new LootParams.Builder(l).withParameter(LootContextParams.ORIGIN, at).create(LootContextParamSets.CHEST), seed); }
    /** Em volta do jogador e, a bordo de um navio, tambem os blocos dele. */
    private static List<BlockEntity> blocks(ServerPlayer p, int r) { BlockPos a = p.blockPosition(), b = dev.exoarmors.compat.Ships.block(p); List<BlockEntity> o = blocks(p.serverLevel(), a, r); if (!a.equals(b)) o.addAll(0, blocks(p.serverLevel(), b, r)); return o; }
    private static List<BlockEntity> blocks(ServerLevel l, BlockPos c, int r) {
        List<BlockEntity> o = new ArrayList<>(); for (int cx = c.getX() - r >> 4; cx <= c.getX() + r >> 4; cx++) for (int cz = c.getZ() - r >> 4; cz <= c.getZ() + r >> 4; cz++) { LevelChunk k = l.getChunkSource().getChunkNow(cx, cz); if (k != null) for (BlockEntity b : k.getBlockEntities().values()) if (b.getBlockPos().distSqr(c) <= r * r) o.add(b); }
        o.sort(Comparator.comparingDouble(b -> b.getBlockPos().distSqr(c))); return o;
    }
    private static IItemHandler handler(ServerLevel l, BlockEntity b) { IItemHandler h = l.getCapability(Capabilities.ItemHandler.BLOCK, b.getBlockPos(), b.getBlockState(), b, null); return h != null ? h : l.getCapability(Capabilities.ItemHandler.BLOCK, b.getBlockPos(), b.getBlockState(), b, Direction.UP); }

    // ------------------------------------------------------------------ lugares
    /** Doca, cama e ponto de salto podem estar num navio: vai junto onde ele esta agora. Nulo se ele estiver longe demais. */
    private static Net.Place place(ServerPlayer p, int kind, String n, GlobalPos g) { ServerLevel l = p.server.getLevel(g.dimension()); return dev.exoarmors.compat.Ships.away(l, g.pos()) ? null : new Net.Place(kind, n, g, 0, 0xFFD27A, dev.exoarmors.compat.Ships.aboard(l, g.pos()) ? BlockPos.containing(dev.exoarmors.compat.Ships.real(l, g.pos())) : g.pos()); }
    private static void places(ServerPlayer p, int fly) {
        SuitServer.prune(p); List<Net.Place> l = new ArrayList<>(); PlayerData d = Research.of(p); int i = 0; for (GlobalPos g : d.docks) { i++; if (dev.exoarmors.block.Moved.why(p.server, g) != null) continue; String n = p.server.getLevel(g.dimension()).getBlockEntity(g.pos()) instanceof DockBlockEntity k ? k.name : ""; l.add(place(p, 0, n.isEmpty() ? String.valueOf(i) : n, g)); }
        if (p.getRespawnPosition() != null) l.add(place(p, 1, "", GlobalPos.of(p.getRespawnDimension(), p.getRespawnPosition()))); p.getLastDeathLocation().ifPresent(g -> l.add(new Net.Place(2, "", g)));
        GlobalPos s = p.getItemBySlot(EquipmentSlot.CHEST).get(Reg.SHIFT_POINT.get()); if (s != null) l.add(place(p, 3, "", s)); l.removeIf(q -> q == null); for (Jervis.Mark m : d.jervis.marks) l.add(new Net.Place(4, m.name(), m.pos(), m.icon(), m.color()));
        PacketDistributor.sendToPlayer(p, new Net.Places(fly == 1, l));
    }

    // ------------------------------------------------------------------ relatorios
    private static Component time(int ticks) { int s = Math.max(1, ticks / 20); return s < 90 ? t("time.s", s) : t("time.min", Math.round(s / 60f)); }
    private static void site(ServerPlayer p) {
        ServerLevel l = p.serverLevel(); BlockPos b = p.blockPosition(); List<Component> o = new ArrayList<>();
        o.add(t("site.biome", l.getBiome(b).unwrapKey().map(k -> (Component) Component.translatable(k.location().toLanguageKey("biome"))).orElse(Component.literal("?")), b.getX(), b.getY(), b.getZ()));
        int bl = l.getBrightness(LightLayer.BLOCK, b); o.add(t(bl == 0 ? "site.light.bad" : "site.light", bl, l.getMaxLocalRawBrightness(b)));
        if (l.dimensionType().hasSkyLight() && !l.dimensionType().hasFixedTime()) {
            long d = l.getDayTime() % 24000; o.add(t("site.time", String.format("%02d:%02d", (d / 1000 + 6) % 24, d % 1000 * 60 / 1000), time((int) (d < 13000 ? 13000 - d : 24000 - d)), t(d < 13000 ? "site.night" : "site.dawn"), t("moon." + l.getMoonPhase())));
            if (l.getServer().overworld().getLevelData() instanceof ServerLevelData w) { boolean rain = w.isRaining(); int left = !rain && w.getClearWeatherTime() > 0 ? w.getClearWeatherTime() : w.getRainTime(); o.add(l.getGameRules().getBoolean(GameRules.RULE_WEATHER_CYCLE) ? t(rain ? w.isThundering() ? "site.storm" : "site.rain" : "site.clear", time(left)) : t(rain ? "site.rain.fixed" : "site.clear.fixed")); }
            if (WorldgenRandom.seedSlimeChunk(b.getX() >> 4, b.getZ() >> 4, l.getSeed(), 987234911L).nextInt(10) == 0) o.add(t("site.slime"));
        }
        Set<String> seen = new LinkedHashSet<>(); var reg = l.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (var s : l.structureManager().getAllStructuresAt(b).keySet()) if (l.structureManager().getStructureAt(b, s).isValid()) { ResourceLocation k = reg.getKey(s); if (k != null) seen.add(pretty(k)); }
        o.add(seen.isEmpty() ? t("site.wild") : t("site.structure", String.join(", ", seen))); report(p, o);
    }
    static String pretty(ResourceLocation k) { String s = k.getPath().replace('/', ' ').replace('_', ' '); return Character.toUpperCase(s.charAt(0)) + s.substring(1); }
    private static void status(ServerPlayer p) {
        List<Component> o = new ArrayList<>(); long e = Suit.energy(p), max = Math.max(1, Suit.capacity(p)); if (!Suit.wearing(p)) o.add(t("status.none")); else o.add(t("status.energy", 100 * e / max, String.format("%,d", e)));
        int worst = 100, mods = 0; for (EquipmentSlot s : Suit.SLOTS) { ItemStack i = p.getItemBySlot(s); if (Suit.type(i) == null) continue; worst = Math.min(worst, 100 - 100 * i.getDamageValue() / Math.max(1, i.getMaxDamage())); mods += Modules.of(i).levels().size(); } if (Suit.wearing(p)) o.add(t("status.hull", worst, mods));
        ItemStack c = p.getItemBySlot(EquipmentSlot.CHEST); Modules m = Modules.of(c); Reactor r = Reactor.of(c); int k = Reactor.size(p);
        if (m.on(SuitModule.FISSION)) o.add(r.lock() > 0 ? t("status.scram", time(r.lock())) : t("status.fission", Math.round(100 * ReactorGrid.left(c, true)), 100 * r.coolant() / (Reactor.COOLANT * k), 100 * r.heat() / Reactor.HOT)); else if (m.on(SuitModule.FUSION)) o.add(t("status.fusion", Math.round(100 * ReactorGrid.left(c, false))));
        o.add(t("status.vitals", Math.round(p.getHealth()), Math.round(p.getMaxHealth()), p.getFoodData().getFoodLevel()));
        o.add(t(Suit.wearing(p) && e < max / 5 ? "status.bad.energy" : worst < 30 ? "status.bad.hull" : p.getHealth() < p.getMaxHealth() * .4f ? "status.bad.health" : m.on(SuitModule.FISSION) && r.coolant() == 0 ? "status.bad.coolant" : "status.good")); report(p, o);
    }

    // ------------------------------------------------------------------ ameacas
    private static List<Mob> hunting(ServerPlayer p, double r) { return p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(r), m -> m.isAlive() && m.getTarget() == p); }
    private static double hits(Mob m) { return m.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE) ? m.getAttributeValue(Attributes.ATTACK_DAMAGE) : 0; }
    private static void threats(ServerPlayer p) {
        List<Mob> l = p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(32), m -> m.isAlive() && (m instanceof Enemy || m.getTarget() == p)); l.sort(Comparator.comparingDouble(m -> m.distanceToSqr(p))); List<Component> o = new ArrayList<>();
        if (l.isEmpty()) o.add(t("threat.none")); else { long on = l.stream().filter(m -> m.getTarget() == p).count(); o.add(t("threat.count", l.size(), on)); for (Mob m : l.stream().limit(4).toList()) o.add(t(hits(m) > 0 ? "threat.row" : "threat.row.ranged", m.getDisplayName(), (int) m.distanceTo(p), t("dir." + dir(p, m.position())), Math.round(m.getHealth()), Math.round(hits(m)))); }
        report(p, o);
    }
    private static void watch(ServerPlayer p) {
        Map<Integer, Integer> w = WARNED.computeIfAbsent(p, k -> new HashMap<>()); w.values().removeIf(v -> p.tickCount - v > 300 || v > p.tickCount);
        for (Mob m : hunting(p, 20)) {
            if (w.containsKey(m.getId())) continue; String d = dir(p, m.getEyePosition()); boolean boom = m instanceof Creeper && m.distanceTo(p) < 8; if (!boom && !d.equals("back") && !(d.equals("up") && !(m instanceof Phantom))) continue;
            w.put(m.getId(), p.tickCount); say(p, 2, t("watch", m.getDisplayName(), t("dir." + d), (int) m.distanceTo(p))); return;
        }
    }
    private static boolean ally(ServerPlayer p, LivingEntity e) { return e == p || e.isAlliedTo(p) || e instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID()) || e instanceof net.minecraft.world.entity.npc.AbstractVillager || e instanceof Player q && !p.canHarmPlayer(q); }
    private static void guard(ServerPlayer p, SuitState s) {
        if (s.has(SuitState.CLOAK) || s.has(SuitState.DOCKED)) return; LivingEntity by = p.getLastHurtByMob(); LivingEntity t = by != null && by.isAlive() && p.tickCount - p.getLastHurtByMobTimestamp() < 100 && by.distanceTo(p) < 28 && !ally(p, by) ? by : null;
        if (t == null) t = hunting(p, 24).stream().filter(m -> !ally(p, m) && p.hasLineOfSight(m)).min(Comparator.comparingDouble(m -> m.distanceToSqr(p))).orElse(null);
        if (t == null || !Suit.drain(p, ExoConfig.get(ExoConfig.GUARD_COST))) return;
        for (int i = -1; i <= 1; i += 2) { Vec3 side = Vec3.directionFromRotation(0, p.yBodyRot + 90).scale(.5 * i); p.level().addFreshEntity(new ExoBolt(p, ExoBolt.DRONE, ExoConfig.get(ExoConfig.GUARD_DAMAGE).floatValue(), p.position().add(side).add(0, 1.7, 0), side.scale(.6).add(0, .35, 0)).brief().aim(t)); }
        s.guard = 30; SuitServer.sound(p, Reg.LASER_PLASMA.get(), .4f, 1.5f);
    }
    private static void emergency(ServerPlayer p, SuitState s) {
        if (p.isOnFire() && p.tickCount % 20 == 0 && Suit.drain(p, 2_000)) { p.clearFire(); say(p, 0, t("help.fire")); }
        boolean hurt = p.tickCount - p.getLastHurtByMobTimestamp() < 60 && p.getLastHurtByMob() != null;
        if (hurt && p.getHealth() < p.getMaxHealth() * .5f && !s.has(SuitState.SHIELD) && !s.has(SuitState.BROKEN) && SuitServer.canShield(p)) { s.set(SuitState.SHIELD, true); Net.syncState(p); SuitServer.sound(p, Reg.SHIELD_UP.get(), .8f, 1); say(p, 2, t("help.shield")); }
        if (p.fallDistance > 14 && !p.getAbilities().flying && !p.isFallFlying() && Suit.canFly(p)) { HitResult h = p.level().clip(new ClipContext(p.position(), p.position().add(0, -9, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p)); if (h.getType() != HitResult.Type.MISS && Suit.drain(p, 1_000)) { SuitServer.push(p, new Vec3(p.getDeltaMovement().x, -.3, p.getDeltaMovement().z)); p.resetFallDistance(); say(p, 0, t("help.fall")); } }
    }

    // ------------------------------------------------------------------ mordomo
    private static void butler(ServerPlayer p, boolean quiet) {
        if (p.containerMenu != p.inventoryMenu) return; Jervis j = Research.of(p).jervis; WirelessNet net = WirelessNet.of(p); ServerLevel l = p.serverLevel(); var inv = p.getInventory(); int toNet = 0, toBox = 0, refilled = 0; Set<BlockPos> used = new HashSet<>();
        List<Box> boxes = new ArrayList<>(); for (BlockEntity b : blocks(p, ExoConfig.get(ExoConfig.BUTLER_RANGE))) { if (b instanceof DockBlockEntity || b instanceof BenchBlockEntity || b instanceof RackBlockEntity || b instanceof net.minecraft.world.RandomizableContainer q && q.getLootTable() != null || !l.mayInteract(p, b.getBlockPos()) || b instanceof net.minecraft.world.level.block.entity.BaseContainerBlockEntity c && !c.canOpen(p)) continue; IItemHandler h = handler(l, b); if (h != null && h.getSlots() >= 9) boxes.add(new Box(b.getBlockPos(), h)); }
        if (j.has(Jervis.REFILL)) for (int i = 0; i < 9; i++) { // primeiro completa as pilhas da barra; depois guarda o que sobrar
            ItemStack s = inv.getItem(i); if (s.isEmpty() || !s.isStackable() || !s.getComponentsPatch().isEmpty()) continue; int need = s.getMaxStackSize() - s.getCount(), had = need;
            for (int k = 9; k < 36 && need > 0; k++) { if (!j.slot(k)) continue; ItemStack q = inv.getItem(k); if (ItemStack.isSameItemSameComponents(q, s)) { int n = Math.min(need, q.getCount()); q.shrink(n); need -= n; } }
            if (need > 0 && net != null) need -= net.extract(s.getItem(), need);
            for (Box b : boxes) { if (need <= 0) break; int spare = b.count(s) - 1; for (int k = 0; k < b.items.getSlots() && need > 0 && spare > 0; k++) if (ItemStack.isSameItemSameComponents(b.items.getStackInSlot(k), s)) { int n = b.items.extractItem(k, Math.min(need, spare), false).getCount(); need -= n; spare -= n; } }
            if (need < had) { s.grow(had - need); refilled += had - need; }
        }
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getItem(i); if (!j.slot(i) || !j.may(s) || s.is(Reg.NANO_CORE.get()) || s.is(Reg.NANO_TOOL.get()) || s.is(Reg.SUITCASE.get()) || s.getItem() instanceof CellItem || s.is(Reg.FUEL_ROD.get())) continue;
            int n = s.getCount(); if (net != null) { s = net.insert(s); toNet += n - s.getCount(); n = s.getCount(); }
            for (Box b : boxes) { if (s.isEmpty()) break; if (!b.has(s)) continue; s = ItemHandlerHelper.insertItemStacked(b.items, s, false); if (s.getCount() < n) used.add(b.at); toBox += n - s.getCount(); n = s.getCount(); }
            inv.setItem(i, s);
        }
        if (toNet + toBox + refilled == 0) { if (!quiet) say(p, 0, t(net == null && boxes.isEmpty() ? "butler.nowhere" : "butler.nothing")); return; }
        List<Component> o = new ArrayList<>(); if (toNet > 0) o.add(t("butler.net", toNet, net.name())); if (toBox > 0) o.add(used.size() == 1 ? t("butler.box.one", toBox) : t("butler.box", toBox, used.size())); if (refilled > 0) o.add(t("butler.refill", refilled)); if (!quiet) { say(p, 1, o.toArray(Component[]::new)); Awards.give(p, "butler"); }
    }
    private record Box(BlockPos at, IItemHandler items) {
        /** Fica sempre um no bau: e ele que diz ao mordomo onde o item mora. */
        int count(ItemStack s) { int n = 0; for (int i = 0; i < items.getSlots(); i++) if (ItemStack.isSameItemSameComponents(items.getStackInSlot(i), s)) n += items.getStackInSlot(i).getCount(); return n; }
        boolean has(ItemStack s) { for (int i = 0; i < items.getSlots(); i++) if (items.getStackInSlot(i).is(s.getItem())) return true; return false; } }
    private JervisServer() {}
}
