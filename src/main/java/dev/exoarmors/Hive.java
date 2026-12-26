package dev.exoarmors;

import dev.exoarmors.compat.*;
import dev.exoarmors.data.*;
import dev.exoarmors.entity.BeeEntity;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.level.BlockEvent;

/** MK3.6 Operaria: quatro abelhas levam blocos da mochila, ou da rede AE2/Refined Storage, ate o lugar marcado. O cliente escolhe o lugar; aqui se confere e se constroi. */
public final class Hive {
    public static final int BUILD = 0, REPLACE = 1, COPY = 2, CUT = 3, PASTE = 4, UNDO = 5, STOP = 6, BEES = 4;
    public static boolean worn(LivingEntity p) { return Suit.core(p) == SuitType.MK36; }
    /** Um bloco a colocar e quantos itens ele pede. */
    public record Cell(BlockPos pos, BlockState state, int tries) {}
    private static final class Job { ServerLevel level; final ArrayDeque<Cell> open = new ArrayDeque<>(); int total, placed, denied; final Map<Item, Integer> lacking = new LinkedHashMap<>(); boolean undo, cut, clear; int idle; }
    /** Trecho copiado, com a origem no canto menor. */
    public record Print(Vec3i size, Map<BlockPos, BlockState> cells) {}
    private static final Map<UUID, Job> JOBS = new HashMap<>(); private static final Map<UUID, Print> PRINTS = new HashMap<>(); private record Laid(BlockPos pos, Block block) {}
    private static final Map<UUID, List<Laid>> LAST = new HashMap<>(); private static final Map<UUID, ServerLevel> WHERE = new HashMap<>();
    public static boolean busy(ServerPlayer p) { return JOBS.containsKey(p.getUUID()); }
    public static int max() { return ExoConfig.get(ExoConfig.BUILD_MAX); } public static int reach() { return ExoConfig.get(ExoConfig.BUILD_REACH); }

    // ------------------------------------------------------------------ regras que valem nos dois lados
    /** Item que paga este bloco, ou nulo se as abelhas nao o colocam. So conta quem vira exatamente este bloco: caldeirao com lava ou vaso com flor nao saem de graca. */
    public static Item material(BlockState s) { if (s.is(Blocks.LIGHT)) return null; Item i = s.getBlock().asItem(); if (!(i instanceof BlockItem b) || b.getBlock() != s.getBlock() && !(b instanceof StandingAndWallBlockItem)) return null; return s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) || s.hasProperty(BlockStateProperties.BED_PART) ? null : i; }
    public static int amount(BlockState s) { if (s.hasProperty(BlockStateProperties.SLAB_TYPE) && s.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE) return 2; for (IntegerProperty q : COUNTS) if (s.hasProperty(q)) return s.getValue(q); return 1; }
    private static final List<IntegerProperty> COUNTS = List.of(BlockStateProperties.CANDLES, BlockStateProperties.PICKLES, BlockStateProperties.EGGS, BlockStateProperties.FLOWER_AMOUNT, BlockStateProperties.LAYERS);
    /** O que o bloco ganhou depois de posto volta ao inicio: idade da planta, agua, carga, pistao aberto. */
    private static final Set<String> SHAPE = Set.of("facing", "axis", "half", "shape", "type", "face", "hinge", "attachment", "rotation", "orientation", "horizontal_facing", "vertical_direction", "candles", "pickles", "eggs", "flower_amount", "layers", "hanging", "north", "south", "east", "west", "up", "down", "delay", "mode", "inverted", "note", "open", "in_wall", "part_facing");
    @SuppressWarnings({"unchecked", "rawtypes"}) public static BlockState clean(BlockState s) { BlockState d = s.getBlock().defaultBlockState(); for (Property q : s.getProperties()) if (SHAPE.contains(q.getName())) d = d.setValue(q, s.getValue(q)); return d.hasProperty(BlockStateProperties.WATERLOGGED) ? d.setValue(BlockStateProperties.WATERLOGGED, false) : d; }
    /** As posicoes entre os dois cantos, na ordem de construir: de baixo para cima. */
    public static List<BlockPos> span(BlockPos a, BlockPos b) { List<BlockPos> l = new ArrayList<>(); for (BlockPos q : BlockPos.betweenClosed(a, b)) { l.add(q.immutable()); if (l.size() > 4096) break; } l.sort(Comparator.comparingInt((BlockPos q) -> q.getY()).thenComparingDouble(q -> q.distSqr(a))); return l; }
    public static long volume(BlockPos a, BlockPos b) { return (Math.abs((long) a.getX() - b.getX()) + 1) * (Math.abs((long) a.getY() - b.getY()) + 1) * (Math.abs((long) a.getZ() - b.getZ()) + 1); }
    /** Gira o trecho copiado em quartos de volta, em torno da origem. */
    public static Print turn(Print p, int turns) {
        Rotation r = Rotation.values()[turns & 3]; if (r == Rotation.NONE) return p; Map<BlockPos, BlockState> m = new LinkedHashMap<>(); int sx = p.size.getX(), sz = p.size.getZ();
        p.cells.forEach((q, s) -> m.put(switch (r) { case CLOCKWISE_90 -> new BlockPos(sz - 1 - q.getZ(), q.getY(), q.getX()); case CLOCKWISE_180 -> new BlockPos(sx - 1 - q.getX(), q.getY(), sz - 1 - q.getZ()); default -> new BlockPos(q.getZ(), q.getY(), sx - 1 - q.getX()); }, s.rotate(r)));
        return new Print(r == Rotation.CLOCKWISE_180 ? p.size : new Vec3i(sz, p.size.getY(), sx), m);
    }
    /** Le do mundo o trecho entre os dois cantos; o ar e o que as abelhas nao colocam ficam de fora. */
    public static Print read(Level l, BlockPos a, BlockPos b) { BlockPos lo = BlockPos.min(a, b), hi = BlockPos.max(a, b); Map<BlockPos, BlockState> m = new LinkedHashMap<>(); for (BlockPos q : span(lo, hi)) { BlockState s = l.getBlockState(q); if (!s.isAir() && material(s) != null) m.put(q.subtract(lo), clean(s)); } return new Print(hi.subtract(lo).offset(1, 1, 1), m); }

    // ------------------------------------------------------------------ pedidos do cliente
    /** clear: quebrar o que estiver no lugar de um bloco da obra. */
    public static void ask(ServerPlayer p, int mode, BlockPos a, BlockPos b, int turns, boolean clear) {
        if (!worn(p) || !p.isAlive() || p.isSpectator() || Suit.state(p).has(SuitState.DOCKED)) return; UUID id = p.getUUID(); if (mode == STOP) { Job j = JOBS.get(id); if (j != null) { j.open.clear(); say(p, "stopped", j.placed, j.total); } return; }
        if (busy(p)) { SuitServer.tell(p, "bees_busy"); return; } if (!p.mayBuild()) { SuitServer.tell(p, "not_here"); return; } if (mode == UNDO) { undo(p); return; }
        double far = reach() + 16; if (!near(p, a, far) || mode != PASTE && !near(p, b, far + 32)) { SuitServer.tell(p, "too_far"); return; } if (mode != PASTE && volume(a, b) > max()) { SuitServer.tell(p, "too_big"); return; } if (!p.serverLevel().isLoaded(a) || mode != PASTE && !p.serverLevel().isLoaded(b)) return;
        if (mode == COPY || mode == CUT) { Print q = read(p.level(), a, b); if (q.cells.isEmpty()) { SuitServer.tell(p, "nothing_there"); return; } if (mode == CUT) q.cells.entrySet().removeIf(e -> { BlockPos k = BlockPos.min(a, b).offset(e.getKey()); return !movable(p, p.serverLevel(), k, p.level().getBlockState(k)); }); if (q.cells.isEmpty()) { SuitServer.tell(p, "nothing_there"); return; } PRINTS.put(id, q); SuitServer.sound(p, Reg.HIVE_COPY.get(), .8f, mode == CUT ? .85f : 1); if (mode == COPY) { say(p, "copied", q.cells.size()); return; } }
        Job j = new Job(); j.level = p.serverLevel(); j.clear = clear;
        if (mode == CUT) { j.cut = true; List<BlockPos> l = span(BlockPos.min(a, b), BlockPos.max(a, b)); Collections.reverse(l); for (BlockPos k : l) { BlockState st = j.level.getBlockState(k); if (movable(p, j.level, k, st)) j.open.add(new Cell(k, st, 0)); } } // de cima para baixo
        else if (mode == PASTE) { Print q = PRINTS.get(id); if (q == null || q.cells.isEmpty()) { SuitServer.tell(p, "nothing_copied"); return; } turn(q, turns).cells.forEach((k, s) -> j.open.add(new Cell(a.offset(k), s, 0))); }
        else { ItemStack st = p.getMainHandItem(); if (!(st.getItem() instanceof BlockItem bi) || !MaterialSource.plain(st.copyWithCount(1)) || material(bi.getBlock().defaultBlockState()) == null) { SuitServer.tell(p, "need_block"); return; }
            var ctx = new net.minecraft.world.item.context.BlockPlaceContext(p, net.minecraft.world.InteractionHand.MAIN_HAND, st, new BlockHitResult(a.getCenter(), Direction.UP, a, false)); BlockState s = bi.getBlock().getStateForPlacement(ctx); if (s == null) s = bi.getBlock().defaultBlockState(); s = clean(s); Block old = p.level().getBlockState(a).getBlock();
            if (mode == REPLACE) { if (p.level().getBlockState(a).isAir()) { SuitServer.tell(p, "nothing_there"); return; } j.clear = true; } for (BlockPos q : span(a, b)) if (mode != REPLACE || p.level().getBlockState(q).is(old) && !s.is(old)) j.open.add(new Cell(q, mode == REPLACE ? keep(s, p.level().getBlockState(q)) : s, 0)); } // troca so os blocos iguais ao primeiro marcado
        start(p, j);
    }
    /** Ao trocar escada por escada ou tronco por tronco, o novo bloco fica virado como o antigo. */
    @SuppressWarnings({"unchecked", "rawtypes"}) private static BlockState keep(BlockState s, BlockState old) { for (Property q : old.getProperties()) if (s.hasProperty(q) && SHAPE.contains(q.getName())) s = s.setValue(q, old.getValue(q)); return s; }
    private static final ItemStack NONE = ItemStack.EMPTY;
    /** Pode sair do lugar pelas abelhas: sem conteudo guardado, ao alcance da ferramenta da armadura, e que um jogador conseguiria recolher inteiro (toque suave). */
    static boolean movable(ServerPlayer p, ServerLevel l, BlockPos q, BlockState s) {
        if (s.isAir() || s.hasBlockEntity() || material(s) == null || s.getDestroySpeed(l, q) < 0 || !SuitServer.reaches(SuitType.MK36, s) || !l.mayInteract(p, q)) return false; if (p.isCreative()) return true;
        ItemStack pick = new ItemStack(Items.NETHERITE_PICKAXE); pick.enchant(l.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH), 1); Item it = material(s); return Block.getDrops(s, l, q, null, p, pick).stream().anyMatch(d -> d.is(it));
    }
    /** Tira do caminho um bloco comum e entrega o que ele renderia; maquinas, baus e o que e duro demais ficam. */
    private static boolean clear(ServerPlayer p, ServerLevel l, BlockPos q, BlockState was) {
        if (was.hasBlockEntity() || was.getDestroySpeed(l, q) < 0 || !SuitServer.reaches(SuitType.MK36, was) || NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(l, q, was, p)).isCanceled()) return false; List<ItemStack> d = p.isCreative() ? List.of() : Block.getDrops(was, l, q, null, p, NONE); l.setBlock(q, was.getFluidState().createLegacyBlock(), 3); dust(l, q, was); d.forEach(i -> give(p, i.copy())); return true;
    }
    /** So as lascas, sem o som de quebrar do jogo. */
    private static void dust(ServerLevel l, BlockPos q, BlockState s) { Vec3 c = Ships.real(l, q).add(0, .5, 0); l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, s), c.x, c.y, c.z, 14, .25, .25, .25, .05); }
    private static void hum(ServerLevel l, BlockPos q, SoundEvent e, float v) { Vec3 c = Ships.real(l, q); l.playSound(null, c.x, c.y, c.z, e, SoundSource.PLAYERS, v, .92f + l.random.nextFloat() * .16f); }
    private static boolean near(ServerPlayer p, BlockPos q, double r) { return Ships.distanceSqr(p.level(), q, p.position()) <= r * r; }
    private static void say(ServerPlayer p, String k, Object... a) { p.displayClientMessage(Component.translatable("message.exoarmors.hive." + k, a).withColor(Paint.light(p)), true); }
    private static void start(ServerPlayer p, Job j) {
        j.total = j.open.size(); if (j.total == 0) { say(p, "nothing"); return; } JOBS.put(p.getUUID(), j); if (!j.undo && !j.cut) { LAST.put(p.getUUID(), new ArrayList<>()); WHERE.put(p.getUUID(), j.level); }
        for (int i = 0; i < BEES; i++) j.level.addFreshEntity(new BeeEntity(p, i)); SuitServer.sound(p, Reg.BEE_OUT.get(), 1, 1); dev.exoarmors.net.Net.fx(p, 2, p.position(), new Vec3(1, 0, 0)); say(p, j.undo ? "undoing" : j.cut ? "cutting" : "working", j.total);
    }
    private static void undo(ServerPlayer p) {
        List<Laid> l = LAST.remove(p.getUUID()); if (l == null || l.isEmpty() || WHERE.get(p.getUUID()) != p.serverLevel()) { SuitServer.tell(p, "nothing_undo"); return; } Job j = new Job(); j.level = p.serverLevel(); j.undo = true;
        for (int i = l.size() - 1; i >= 0; i--) { Laid q = l.get(i); if (j.level.isLoaded(q.pos) && j.level.getBlockState(q.pos).is(q.block)) j.open.add(new Cell(q.pos, j.level.getBlockState(q.pos), 0)); } start(p, j);
    }

    // ------------------------------------------------------------------ trabalho das abelhas
    /** Proximo bloco para uma abelha livre; nulo quando a obra acabou para ela. */
    public static Cell next(ServerPlayer p) { Job j = JOBS.get(p.getUUID()); return j == null || j.level != p.level() ? null : j.open.poll(); }
    /** A abelha chegou: coloca o bloco. Devolve quantos ticks ela fica ocupada. */
    public static int place(ServerPlayer p, Cell c) {
        Job j = JOBS.get(p.getUUID()); if (j == null || j.level != p.level()) return 0; ServerLevel l = j.level; BlockPos q = c.pos; if (j.undo || j.cut) { remove(p, j, c); return 2; } BlockState was = l.getBlockState(q), s = Block.updateFromNeighbourShapes(c.state, l, q); if (s.isAir()) s = c.state;
        if (!l.isLoaded(q) || !l.mayInteract(p, q)) { j.denied++; return 0; } if (was == s) { j.total--; return 0; } boolean full = !was.canBeReplaced(); if (full && !j.clear) { j.denied++; return 0; } // o que ja esta certo nao conta
        if (!s.canSurvive(l, q) || !full && !l.isUnobstructed(s, q, CollisionContext.empty())) { if (c.tries < 40) j.open.add(new Cell(q, c.state, c.tries + 1)); else j.denied++; return c.tries < 1 ? 0 : 6; } // tocha espera a parede; alguem no caminho, espera sair
        Item it = material(s); int n = amount(s); if (it == null) { j.denied++; return 0; } if (!p.isCreative() && Suit.energy(p) < Suit.cost(p, ExoConfig.get(ExoConfig.of(SuitType.MK36).primaryCost))) { j.open.clear(); SuitServer.tell(p, "energy"); return 0; }
        if (!p.isCreative() && !take(p, it, n)) { j.lacking.merge(it, n, Integer::sum); return 0; }
        if (full && !clear(p, l, q, was)) { if (!p.isCreative()) give(p, new ItemStack(it, n)); j.denied++; return 2; }
        BlockSnapshot old = BlockSnapshot.create(l.dimension(), l, q); l.setBlock(q, s, 3); if (EventHooks.onBlockPlace(p, old, Direction.UP)) { old.restore(); if (!p.isCreative()) give(p, new ItemStack(it, n)); j.denied++; return 2; } // area protegida
        Suit.use(p, ExoConfig.get(ExoConfig.of(SuitType.MK36).primaryCost)); s.getBlock().setPlacedBy(l, q, s, p, new ItemStack(it)); hum(l, q, Reg.BEE_DROP.get(), .6f); l.gameEvent(GameEvent.BLOCK_PLACE, q, GameEvent.Context.of(p, s));
        LAST.computeIfAbsent(p.getUUID(), k -> new ArrayList<>()).add(new Laid(q, s.getBlock())); if (++j.placed % 8 == 0) Research.add(p, SuitType.MK36.tier, 1, "build"); if (j.placed == 100) Awards.give(p, "worker"); return 3;
    }
    private static void remove(ServerPlayer p, Job j, Cell c) {
        BlockState s = j.level.getBlockState(c.pos); Item it = material(s); if (s.getBlock() != c.state.getBlock() || it == null || j.cut && !movable(p, j.level, c.pos, s) || NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(j.level, c.pos, s, p)).isCanceled()) { j.denied++; return; }
        int n = amount(s); j.level.removeBlock(c.pos, false); dust(j.level, c.pos, s); hum(j.level, c.pos, Reg.BEE_TAKE.get(), .6f); if (!p.isCreative()) give(p, new ItemStack(it, n)); j.placed++;
    }
    private static void give(ServerPlayer p, ItemStack s) { while (!s.isEmpty()) p.getInventory().placeItemBackInInventory(s.split(s.getMaxStackSize())); }
    /** Da mochila, so pilhas sem dados proprios; depois da rede ligada ao terminal sem fio. Tudo ou nada. */
    private static boolean take(ServerPlayer p, Item it, int n) {
        var inv = p.getInventory(); int have = 0; for (ItemStack s : inv.items) if (s.is(it) && MaterialSource.plain(s)) have += s.getCount(); if (inv.offhand.get(0).is(it) && MaterialSource.plain(inv.offhand.get(0))) have += inv.offhand.get(0).getCount(); int bag = Math.min(have, n), rest = n - bag;
        if (rest > 0) { WirelessNet w = WirelessNet.of(p); int got = w == null ? 0 : w.extract(it, rest); if (got < rest) { if (got > 0) give(p, new ItemStack(it, got)); return false; } }
        for (List<ItemStack> l : List.of(inv.items, inv.offhand)) for (ItemStack s : l) if (bag > 0 && s.is(it) && MaterialSource.plain(s)) { int k = Math.min(bag, s.getCount()); s.shrink(k); bag -= k; } return true;
    }

    static void tick(ServerPlayer p) {
        Job j = JOBS.get(p.getUUID()); if (j == null) return; if (!worn(p) || !p.isAlive() || p.level() != j.level) { JOBS.remove(p.getUUID()); return; } boolean out = BeeEntity.of(p).stream().anyMatch(BeeEntity::working); j.idle = j.open.isEmpty() && !out ? j.idle + 1 : 0; if (!j.open.isEmpty() && !out && ++j.idle > 100) j.open.clear(); if (!j.open.isEmpty() || j.idle < 5) return;
        JOBS.remove(p.getUUID()); if (!j.lacking.isEmpty()) { var e = j.lacking.entrySet().iterator().next(); p.displayClientMessage(Component.translatable("message.exoarmors.hive.lacking", j.placed, j.total, e.getValue(), new ItemStack(e.getKey()).getHoverName()).withColor(0xFFB45A), true); }
        else if (j.denied > 0) say(p, "partial", j.placed, j.total); else say(p, j.undo ? "undone" : j.cut ? "cut" : "done", j.placed); SuitServer.sound(p, Reg.BEE_IN.get(), 1, 1);
    }
    static void forget(ServerPlayer p) { UUID u = p.getUUID(); JOBS.remove(u); PRINTS.remove(u); LAST.remove(u); WHERE.remove(u); }
    private Hive() {}
}
