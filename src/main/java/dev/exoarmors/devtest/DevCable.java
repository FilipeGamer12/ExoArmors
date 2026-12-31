package dev.exoarmors.devtest;

import static dev.exoarmors.devtest.DevNano.*;
import static dev.exoarmors.devtest.DevSix.*;
import static dev.exoarmors.devtest.DevTest.*;

import dev.exoarmors.*;
import dev.exoarmors.block.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.energy.*;

/** 190 e 191: Cabos Exo com maquinas de mentira. Ferro consome, ouro e uma bateria, diamante so produz. */
@EventBusSubscriber(modid = ExoArmors.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
final class DevCable {
    static final class Cell implements IEnergyStorage {
        long got, gave; int have, cap; final boolean in, out; int calls;
        Cell(int have, int cap, boolean in, boolean out) { this.have = have; this.cap = cap; this.in = in; this.out = out; }
        public int receiveEnergy(int n, boolean sim) { calls++; if (!in) return 0; int k = Math.max(0, Math.min(n, cap - have)); if (!sim) { have += k; got += k; } return k; }
        public int extractEnergy(int n, boolean sim) { if (!out) return 0; int k = Math.min(n, have); if (!sim) { have -= k; gave += k; } return k; }
        public int getEnergyStored() { return have; } public int getMaxEnergyStored() { return cap; } public boolean canExtract() { return out; } public boolean canReceive() { return in; }
    }
    static final Map<BlockPos, Cell> CELLS = new HashMap<>();
    @SubscribeEvent static void caps(RegisterCapabilitiesEvent e) { if (PART.startsWith("19") || PART.startsWith("20")) e.registerBlock(Capabilities.EnergyStorage.BLOCK, (l, p, s, b, d) -> CELLS.get(p), Blocks.IRON_BLOCK, Blocks.GOLD_BLOCK, Blocks.DIAMOND_BLOCK, Blocks.BARREL); }
    static Cell cell(ServerPlayer p, BlockPos b, Block k, int have, int cap) { Cell c = new Cell(have, cap, k != Blocks.DIAMOND_BLOCK, k != Blocks.IRON_BLOCK); CELLS.put(b.immutable(), c); p.level().setBlock(b, k.defaultBlockState(), 3); return c; }
    static IEnergyStorage port(ServerPlayer p, BlockPos b, Direction d) { return p.serverLevel().getCapability(Capabilities.EnergyStorage.BLOCK, b, d); }
    static int give(ServerPlayer p, BlockPos b, Direction d, int n) { var e = port(p, b, d); return e == null ? 0 : e.receiveEnergy(n, false); }
    static BlockPos at3(int x, int y, int z) { return new BlockPos(x, y, z); }

    // ------------------------------------------------------------------ 190: peso
    private static final int W = 40, H = 40; static final BlockPos O = new BlockPos(20, -60, 40); private static final List<BlockPos> SRC = new ArrayList<>(); private static long spent, ticks, worst, moved; private static boolean feeding, poke; private static long grid, gridT, gridMax; private static BlockPos spot; private static final BlockPos FAR = new BlockPos(80, -58, 20);
    /** Serpentina de cabos com fontes de um lado e consumidores do outro. */
    static void maze(ServerPlayer p) {
        for (int z = 0; z < H; z++) for (int x = 0; x < W; x++) if (z % 2 == 0 || x == (z % 4 == 1 ? W - 1 : 0)) p.level().setBlock(O.offset(x, 0, z), Reg.CABLE.get().defaultBlockState(), 2);
        for (int i = 0; i < 20; i++) { BlockPos s = O.offset(-1, 0, i * 2); p.level().setBlock(s, Blocks.DIAMOND_BLOCK.defaultBlockState(), 3); CELLS.put(s, new Cell(0, 1, false, true)); SRC.add(s); cell(p, O.offset(W, 0, i * 2), Blocks.IRON_BLOCK, 0, Integer.MAX_VALUE); }
        for (int z = 0; z < H; z++) for (int x = 0; x < W; x++) { BlockPos b = O.offset(x, 0, z); if (p.level().getBlockState(b).getBlock() instanceof CableBlock) p.level().neighborChanged(b, Blocks.AIR, b); }
        for (int i = 0; i < 20; i++) { BlockPos c = O.offset(W - 1, 0, i * 2); while (CableBlock.mode(p.level(), c, Direction.EAST) != CableBlock.PUSH) CableBlock.cycle(p.level(), c, Direction.EAST); }
    }
    private static void measure(String n) {
        server(20, p -> { spent = ticks = worst = moved = grid = gridMax = 0; feeding = true; }); server(100, p -> { feeding = false; ExoArmors.LOG.info("[DEVTEST] PERF {}: fontes {} us por tick, pior {} us; repartir {} us, pior {} us; servidor {} ms por tick; {} FE por tick", n, spent / 1000 / Math.max(1, ticks), worst / 1000, grid / 1000 / Math.max(1, ticks), gridMax / 1000, String.format(Locale.ROOT, "%.2f", p.server.getAverageTickTimeNanos() / 1e6), moved / Math.max(1, ticks)); });
    }
    static void weight() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) -> { if (!feeding) return; ServerPlayer p = sp(); if (poke) { boolean on = p.level().getBlockState(spot).isAir(); p.level().setBlock(spot, on ? Reg.CABLE.get().defaultBlockState() : Blocks.AIR.defaultBlockState(), 3); } long t = System.nanoTime(); for (BlockPos s : SRC) moved += give(p, s.east(), Direction.WEST, 10_000); t = System.nanoTime() - t; spent += t; worst = Math.max(worst, t); ticks++; });
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, (net.neoforged.neoforge.event.tick.LevelTickEvent.Post e) -> { if (e.getLevel() instanceof ServerLevel) gridT = System.nanoTime(); });
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, (net.neoforged.neoforge.event.tick.LevelTickEvent.Post e) -> { if (feeding && e.getLevel() instanceof ServerLevel) { long t = System.nanoTime() - gridT; grid += t; gridMax = Math.max(gridMax, t); } });
        start(); server(3, DevSix::wipe); server(3, p -> { clean(p); p.setGameMode(GameType.CREATIVE); look(p, 40, -40, 30, 0, 50); }); at(20, () -> { mc.options.enableVsync().set(false); });
        server(10, p -> ExoArmors.LOG.info("[DEVTEST] PERF sem cabos: servidor {} ms por tick", String.format(Locale.ROOT, "%.2f", p.server.getAverageTickTimeNanos() / 1e6)));
        server(3, DevCable::maze); server(60, p -> ExoArmors.LOG.info("[DEVTEST] PERF 820 cabos parados: servidor {} ms por tick", String.format(Locale.ROOT, "%.2f", p.server.getAverageTickTimeNanos() / 1e6)));
        measure("820 cabos, 20 fontes e 20 maquinas"); at(1, () -> { spot = FAR; poke = true; }); measure("o mesmo, mexendo num cabo solto longe dali"); at(1, () -> spot = O.above()); measure("o mesmo, mexendo num cabo da propria rede"); at(1, () -> poke = false); shot(3, "serpentina"); server(1, p -> check("medicao completa", moved > 0));
    }

    // ------------------------------------------------------------------ 191: regras
    private static final BlockPos A = new BlockPos(24, -60, 24), Z = new BlockPos(600, -60, 24); private static long n0, n1; private static BlockPos hold; private static int rate;
    static void line(ServerPlayer p, BlockPos a, int n) { for (int i = 0; i < n; i++) p.level().setBlock(a.east(i), Reg.CABLE.get().defaultBlockState(), 3); for (int i = 0; i < n; i++) p.level().neighborChanged(a.east(i), Blocks.AIR, a.east(i)); }
    private static void reset(ServerPlayer p) { wipe(p); CELLS.clear(); hold = null; }
    private static long saved(ServerPlayer p, BlockPos a, int n) { long t = 0; for (int i = 0; i < n; i++) if (p.level().getBlockEntity(a.east(i)) instanceof CableBlockEntity c) t += c.saveWithoutMetadata(p.registryAccess()).getLong("fe"); return t; }
    static void rules() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Pre e) -> { if (hold != null) n0 += give(sp(), hold, Direction.WEST, rate); });
        start(); server(3, DevSix::wipe); server(3, p -> { clean(p); p.setGameMode(GameType.CREATIVE); look(p, 28.5, -58, 19, 0, 25); });
        // ---- entrega sozinho e por igual
        server(3, p -> { line(p, A, 9); for (int i = 0; i < 3; i++) cell(p, A.offset(3 + i * 2, 0, 1), Blocks.IRON_BLOCK, 0, 10_000_000); cell(p, A.offset(8, 0, 1), Blocks.IRON_BLOCK, 0, 700); cell(p, A.west(), Blocks.DIAMOND_BLOCK, 0, 1); n0 = 0; rate = 900; hold = A; }); shot(30, "a_cabos_vivos");
        server(10, p -> { hold = null; }); server(3, p -> { long[] g = new long[4]; for (int i = 0; i < 4; i++) g[i] = CELLS.get(A.offset(i == 3 ? 8 : 3 + i * 2, 0, 1)).got; long t = Arrays.stream(g).sum(); check("sem chave, entrega sozinho e por igual: " + Arrays.toString(g) + " de " + n0, g[3] == 700 && g[0] > 1000 && Math.abs(g[0] - g[2]) <= 40 && Math.abs(g[0] - g[1]) <= 40); check("nada some: " + (t + ExoGrid.held(p.serverLevel(), A)) + " de " + n0, t + ExoGrid.held(p.serverLevel(), A) == n0); });
        // ---- bateria que manda energia nao a recebe de volta; a passiva recebe
        server(1, p -> { reset(p); }); server(3, p -> { line(p, A, 5); cell(p, A.west(), Blocks.GOLD_BLOCK, 0, 10_000_000); cell(p, A.offset(4, 0, 1), Blocks.GOLD_BLOCK, 0, 10_000_000); n0 = 0; hold = A; rate = 500; }); server(30, p -> { check("a fonte nao recebe de volta: " + CELLS.get(A.west()).got, CELLS.get(A.west()).got <= 1000); check("a bateria parada carrega: " + CELLS.get(A.offset(4, 0, 1)).got + " de " + n0, CELLS.get(A.offset(4, 0, 1)).got >= n0 - 2000); });
        // ---- puxar e entregar pela chave
        server(1, p -> { reset(p); }); server(3, p -> { line(p, A, 5); cell(p, A.west(), Blocks.GOLD_BLOCK, 5_000_000, 5_000_000); cell(p, A.offset(4, 0, 1), Blocks.IRON_BLOCK, 0, 100_000_000); }); server(10, p -> { check("no automatico nao tira de bateria", CELLS.get(A.west()).gave == 0); check("a chave poe para puxar", CableBlock.cycle(p.level(), A, Direction.WEST) == CableBlock.PULL); }); server(20, p -> { Cell b = CELLS.get(A.west()); check("puxa 100 kFE/t: " + b.gave, b.gave >= 1_500_000 && b.gave <= 2_100_000 && b.got == 0); check("e chega: " + CELLS.get(A.offset(4, 0, 1)).got, CELLS.get(A.offset(4, 0, 1)).got >= b.gave - 200_000); });
        // ---- dois geradores somam, e o limite e por ligacao
        server(1, p -> { reset(p); }); server(3, p -> { line(p, A, 5); for (int i = 0; i < 3; i++) cell(p, A.offset(i, 0, -1), Blocks.DIAMOND_BLOCK, 0, 1); for (int i = 0; i < 3; i++) cell(p, A.offset(i, 0, 1), Blocks.IRON_BLOCK, 0, Integer.MAX_VALUE); }); server(3, p -> { int t = 0; for (int i = 0; i < 3; i++) t += give(p, A.east(i), Direction.NORTH, 400_000); int more = give(p, A, Direction.NORTH, 400_000); check("tres fontes no mesmo tick: " + t + " e depois " + more, t == 300_000 && more == 0); }); server(3, p -> { long t = 0; for (int i = 0; i < 3; i++) t += CELLS.get(A.offset(i, 0, 1)).got; check("tudo entregue em um tick ou dois: " + t, t == 300_000); });
        // ---- partir e juntar a rede
        server(1, p -> { reset(p); }); server(3, p -> { line(p, A, 11); }); server(3, p -> { for (int i = 0; i < 1; i++) give(p, A, Direction.WEST, 99_000); n1 = ExoGrid.held(p.serverLevel(), A); check("guarda: " + n1 + " em " + ExoGrid.size(p.serverLevel(), A), n1 == 99_000 && ExoGrid.size(p.serverLevel(), A) == 11); check("salvo com os cabos: " + saved(p, A, 11), saved(p, A, 11) == n1); p.level().removeBlock(A.east(5), false); });
        server(3, p -> { long a = ExoGrid.held(p.serverLevel(), A), b = ExoGrid.held(p.serverLevel(), A.east(8)); check("partida em duas: " + a + " e " + b, ExoGrid.size(p.serverLevel(), A) == 5 && ExoGrid.size(p.serverLevel(), A.east(8)) == 5 && a == b && a + b == 90_000); line(p, A.east(5), 1); }); server(3, p -> check("juntas de novo: " + ExoGrid.held(p.serverLevel(), A), ExoGrid.size(p.serverLevel(), A) == 11 && ExoGrid.held(p.serverLevel(), A.east(10)) == 90_000));
        server(1, p -> { CableBlock.cycle(p.level(), A.east(3), Direction.EAST); }); server(3, p -> { check("a chave separa: " + ExoGrid.size(p.serverLevel(), A), ExoGrid.size(p.serverLevel(), A) == 4); CableBlock.cycle(p.level(), A.east(4), Direction.WEST); }); server(3, p -> check("e religa: " + ExoGrid.size(p.serverLevel(), A) + " com " + ExoGrid.held(p.serverLevel(), A), ExoGrid.size(p.serverLevel(), A) == 11 && ExoGrid.held(p.serverLevel(), A) == 90_000));
        // ---- maquina que ganha tomada depois de pronta
        server(1, p -> { p.level().setBlock(A.offset(9, 0, 1), Blocks.BARREL.defaultBlockState(), 3); }); server(3, p -> { check("sem tomada, sem braco", !p.level().getBlockState(A.east(9)).getValue(PipeBlock.SOUTH)); CELLS.put(A.offset(9, 0, 1), new Cell(0, 10_000_000, true, false)); }); server(50, p -> check("ganhou tomada: o cabo a encontra e entrega " + CELLS.get(A.offset(9, 0, 1)).got, p.level().getBlockState(A.east(9)).getValue(PipeBlock.SOUTH) && CELLS.get(A.offset(9, 0, 1)).got == 90_000));
        // ---- maquinas do mod: bancada e docas por igual
        server(1, p -> { reset(p); }); server(3, p -> { line(p, A, 9); put(p, A.offset(2, 0, 1), "exoarmors:exo_bench"); put(p, A.offset(8, 0, 2), "exoarmors:suit_dock"); cell(p, A.offset(5, 0, 1), Blocks.IRON_BLOCK, 0, 10_000_000); }); server(5, p -> { n0 = 0; hold = A; rate = 3_000; }); server(20, p -> { hold = null; int b = ((BenchBlockEntity) p.level().getBlockEntity(A.offset(2, 0, 1))).energy.getEnergyStored(), d = ((DockBlockEntity) p.level().getBlockEntity(A.offset(8, 0, 2))).energy.getEnergyStored(); long i = CELLS.get(A.offset(5, 0, 1)).got; check("bancada " + b + ", doca " + d + ", outra " + i, b + d >= i * 1.9 && i > 10_000 && Math.abs(b + d + i - n0) <= 3_000); });
        at(4, () -> mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(A.east(4).getCenter(), Direction.UP, A.east(4), false))); shot(5, "b_leitura");
        // ---- descarregar e carregar os chunks
        server(1, p -> { look(p, 600, -58, 20, 0, 20); }); server(10, p -> { line(p, Z, 40); }); server(3, p -> { give(p, Z, Direction.WEST, 77_777); n1 = ExoGrid.held(p.serverLevel(), Z); look(p, -2000, -58, 20, 0, 20); }); server(60, p -> { check("longe, descarregou", !p.level().isLoaded(Z)); look(p, 600, -58, 20, 0, 20); }); server(30, p -> check("de volta com " + ExoGrid.held(p.serverLevel(), Z) + " de " + n1 + " em " + ExoGrid.size(p.serverLevel(), Z), ExoGrid.size(p.serverLevel(), Z) == 40 && Math.abs(ExoGrid.held(p.serverLevel(), Z) - n1) <= 4));
    }

    // ------------------------------------------------------------------ 192: junto do Mekanism
    /** Pelo item, como um jogador: so assim o Mekanism abre as tomadas. */
    private static void lay(ServerPlayer p, BlockPos b, String id) { var q = new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(id))); p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, q); q.useOn(new net.minecraft.world.item.context.UseOnContext(p, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(b.below().getCenter().add(0, .5, 0), Direction.UP, b.below(), false))); check(id + " colocado", !p.level().getBlockState(b).isAir()); }
    static void mekanism() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Pre e) -> { if (hold != null) n0 += give(sp(), hold, Direction.WEST, rate); });
        start(); server(3, DevSix::wipe); server(3, p -> { clean(p); p.setGameMode(GameType.CREATIVE); look(p, 30.5, -57, 18, 0, 30); });
        server(3, p -> { line(p, A, 5); for (int i = 5; i < 9; i++) lay(p, A.east(i), "mekanism:ultimate_universal_cable"); line(p, A.east(9), 5); lay(p, A.offset(2, 0, -1), "mekanism:enrichment_chamber"); lay(p, A.offset(11, 0, -1), "mekanism:crusher"); lay(p, A.offset(3, 0, -1), "mekanism:basic_energy_cube"); cell(p, A.west(), Blocks.DIAMOND_BLOCK, 0, 1); cell(p, A.offset(13, 0, 1), Blocks.IRON_BLOCK, 0, Integer.MAX_VALUE); });
        server(10, p -> { for (int i = 0; i < 14; i++) if (i < 5 || i > 8) p.level().neighborChanged(A.east(i), Blocks.AIR, A.east(i)); n0 = 0; hold = A; rate = 5_000; }); shot(60, "a_mek");
        server(1, p -> { for (int x : new int[]{2, 3, 11}) { StringBuilder b = new StringBuilder(); for (Direction d : Direction.values()) { var e = port(p, A.offset(x, 0, -1), d); b.append(d).append(e == null ? " nada; " : " " + e.getEnergyStored() + (e.canReceive() ? " recebe" : "") + (e.canExtract() ? " entrega" : "") + "; "); } ExoArmors.LOG.info("[DEVTEST] {} {}: {}", x, p.level().getBlockState(A.offset(x, 0, -1)), b); } });
        server(1, p -> { hold = null; int a = port(p, A.offset(2, 0, -1), Direction.SOUTH).getEnergyStored(), b = port(p, A.offset(11, 0, -1), Direction.SOUTH).getEnergyStored(); var k = port(p, A.offset(3, 0, -1), Direction.SOUTH); check("cubo de energia carrega: " + k.getEnergyStored(), k.getEnergyStored() > 1000); long c = CELLS.get(A.offset(13, 0, 1)).got; check("maquina do Mekanism abastecida sem chave: " + a, a > 1000); check("e a do outro lado do cabo do Mekanism: " + b, b > 1000); check("a ponta final recebe " + c + " de " + n0, c > n0 / 4);
            for (Direction d : Direction.values()) { var e = port(p, A.offset(3, 0, -1), d); ExoArmors.LOG.info("[DEVTEST] cubo {}: {}", d, e == null ? "sem tomada" : e.getEnergyStored() + " recebe " + e.canReceive() + " entrega " + e.canExtract()); } });
        server(40, p -> { check("rede propria de um lado " + ExoGrid.held(p.serverLevel(), A) + " e do outro " + ExoGrid.held(p.serverLevel(), A.east(9)), true); });
    }
}
