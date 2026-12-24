package dev.exoarmors.devtest;

import static dev.exoarmors.devtest.DevNano.*;
import static dev.exoarmors.devtest.DevTest.*;

import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.compat.EnderConduit;
import dev.exoarmors.data.SuitState;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.client.CameraType;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

/** Provas da atualizacao discreta: TaCZ (52), condutos do Ender IO (53) e XNet (54). */
final class DevFive {
    static ResourceLocation tz(String s) { return ResourceLocation.fromNamespaceAndPath("tacz", s); }
    // ------------------------------------------------------------------ 52: balas de verdade, disparadas por um zumbi armado
    private static final class Guns {
        static Zombie z; static final Map<String, Float> bare = new HashMap<>();
        static ItemStack gun(ServerPlayer p, String id, String mod) {
            var b = com.tacz.guns.api.item.builder.GunItemBuilder.create().setId(tz(id)).setCount(1).setAmmoCount(5).setAmmoInBarrel(true).setFireMode(com.tacz.guns.api.item.gun.FireMode.SEMI);
            if (mod != null) b.putAttachment(com.tacz.guns.api.item.attachment.AttachmentType.EXTENDED_MAG, tz(mod)); return b.forceBuild(p.registryAccess());
        }
        /** O foguete abre uma cratera: o chao volta antes de cada tiro. */
        static void floor(ServerPlayer p) { for (BlockPos b : BlockPos.betweenClosed(-6, -63, -18, 7, -61, -3)) p.serverLevel().setBlock(b, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2); }
        /** want: 0 = para tudo, 1 = so diminui. */
        static void shot(SuitType t, String id, String mod, int want) {
            String n = id + (mod == null ? "" : "+" + mod.substring(9));
            server(1, p -> { floor(p); clean(p); if (t != null) wear(p, t); p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); look(p, .5, -60, -8.5, 180, 0); p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); p.setHealth(1000); p.invulnerableTime = 0; p.getFoodData().setFoodLevel(10);
                z = mob(p, EntityType.ZOMBIE, .5, -60, -11.7); z.setNoAi(true); z.setYRot(0); z.setYHeadRot(0); ItemStack g = gun(p, id, mod); z.setItemInHand(InteractionHand.MAIN_HAND, g); com.tacz.guns.api.entity.IGunOperator.fromLivingEntity(z).draw(z::getMainHandItem); });
            server(34, p -> { p.setHealth(1000); p.invulnerableTime = 0; var r = com.tacz.guns.api.entity.IGunOperator.fromLivingEntity(z).shoot(() -> 14f, () -> 0f); if (r != com.tacz.guns.api.entity.ShootResult.SUCCESS) check(n + " nao atirou: " + r, false); });
            server(4, p -> { float d = 1000 - p.getHealth(); boolean ping = Suit.state(p).pinged > p.tickCount - 8 && Suit.state(p).pinged > 0; z.discard(); if (t == null) { bare.put(n, d); check("sem armadura, " + n + ": " + d, d > 0); }
                else check(t.id + " x " + n + ": " + d + " de " + bare.get(n) + (ping ? ", ricochete" : ""), want == 0 ? d == 0 && ping : d > 0 && d < bare.get(n) * .75f); p.clearFire(); });
        }
        static void all(boolean heavy) {
            start(); at(1, () -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            server(1, p -> { for (Object[] f : new Object[][]{{"tacz:9mm", 500}, {"tacz:45acp", 560}, {"tacz:556x45", 1750}, {"tacz:762x39", 2050}, {"tacz:545x39", 1400}, {"tacz:308", 3500}, {"tacz:45_70", 4200}, {"tacz:338", 6800}, {"tacz:50bmg", 8900}, {"tacz:rpg_rocket", 60000}, {"tacz:40mm", 8500}, {"tacz:57x28", 850}, {"tacz:792x57", 3900}, {"tacz:30_06", 3900}, {"daffas_arsenal:acp45", 560}, {"lradd:545x39", 1400}, {"x:9x39mm", 700}, {"x:792x33", 1900}}) check(f[0] + " = " + Ballistics.force(ResourceLocation.parse((String) f[0]), 7), Ballistics.force(ResourceLocation.parse((String) f[0]), 7) == (int) f[1]);
                var ids = com.tacz.guns.api.TimelessAPI.getAllCommonAmmoIndex(); check("municoes do TaCZ: " + ids.size(), ids.size() >= 25 && ids.stream().allMatch(e -> Ballistics.force(e.getKey(), 1) != 500 || e.getKey().getPath().equals("9mm"))); });
            for (String g : heavy ? List.of("scar_h", "springfield1873", "ai_awp", "m95", "rpg7") : List.of("glock_17", "m4a1", "ak47", "scar_h", "m95", "m870")) shot(null, g, null, 0); if (heavy) { shot(null, "m95", "ammo_mod_fmj", 0); shot(null, "glock_17", "ammo_mod_he", 0); }
            if (!heavy) { shot(SuitType.MK1, "glock_17", null, 0); shot(SuitType.MK1, "m4a1", null, 1); shot(SuitType.MK1, "m95", null, 1); shot(SuitType.MK1, "m870", null, 1);
            shot(SuitType.MK2, "m4a1", null, 0); shot(SuitType.MK2, "ak47", null, 1); shot(SuitType.MK2, "scar_h", null, 1); return; }
            shot(SuitType.MK3, "scar_h", null, 0); shot(SuitType.MK3, "springfield1873", null, 0); shot(SuitType.MK3, "ai_awp", null, 1); shot(SuitType.MK3, "m95", null, 1); shot(SuitType.MK3, "rpg7", null, 1);
            shot(SuitType.MK4, "ai_awp", null, 0); shot(SuitType.MK4, "m95", null, 0); shot(SuitType.MK4, "glock_17", "ammo_mod_he", 0); shot(SuitType.MK4, "m95", "ammo_mod_fmj", 1); shot(SuitType.MK4, "rpg7", null, 1);
            // sem energia nao ha blindagem; escudo erguido segura no lugar dela
            server(1, p -> { floor(p); clean(p); look(p, .5, -60, -8.5, 180, 0); wear(p, SuitType.MK3); drained(p, 0); z = mob(p, EntityType.ZOMBIE, .5, -60, -11.7); z.setNoAi(true); z.setItemInHand(InteractionHand.MAIN_HAND, gun(p, "scar_h", null)); com.tacz.guns.api.entity.IGunOperator.fromLivingEntity(z).draw(z::getMainHandItem); }); server(34, p -> { p.setHealth(1000); com.tacz.guns.api.entity.IGunOperator.fromLivingEntity(z).shoot(() -> 14f, () -> 0f); }); server(4, p -> { check("MK3 sem energia: fura, " + (1000 - p.getHealth()), p.getHealth() < 1000); wear(p, SuitType.MK3); SuitServer.input(p, Net.Key.SHIELD, true); });
            server(20, p -> { check("escudo erguido", Suit.state(p).has(SuitState.SHIELD)); p.setHealth(1000); Suit.state(p).pinged = 0; Suit.state(p).blows.clear(); com.tacz.guns.api.entity.IGunOperator.fromLivingEntity(z).shoot(() -> 14f, () -> 0f); }); server(4, p -> { check("o escudo segurou o tiro", p.getHealth() == 1000 && !Suit.state(p).blows.isEmpty() && Suit.state(p).pinged == 0); z.discard(); clean(p); p.setItemInHand(InteractionHand.MAIN_HAND, gun(p, "ak47", null)); wear(p, SuitType.MK4); look(p, .5, -60, -8.5, 180, 0); });
            shot_(30, "a0_mk4_ak"); at(1, () -> mc.options.setCameraType(CameraType.FIRST_PERSON)); shot_(10, "a1_primeira_pessoa"); server(1, p -> { p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20); if (Suit.state(p).has(SuitState.SHIELD)) SuitServer.input(p, Net.Key.SHIELD, true); });
            at(5, () -> { check("teclas divididas com a arma: R V H C", List.of(dev.exoarmors.client.ClientEvents.USE, dev.exoarmors.client.ClientEvents.MENU, dev.exoarmors.client.ClientEvents.CALL, dev.exoarmors.client.ClientEvents.CONFIG).stream().allMatch(k -> dev.exoarmors.client.ClientEvents.busy(k)) && !dev.exoarmors.client.ClientEvents.busy(dev.exoarmors.client.ClientEvents.JERVIS)); net.minecraft.client.KeyMapping.click(dev.exoarmors.client.ClientEvents.MENU.getKey()); }); at(5, () -> check("com a arma, V nao abre o menu da armadura", mc.screen == null)); server(1, p -> p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY)); at(6, () -> net.minecraft.client.KeyMapping.click(dev.exoarmors.client.ClientEvents.MENU.getKey())); at(5, () -> { check("de mao vazia, abre", mc.screen instanceof dev.exoarmors.client.screen.RadialScreen); mc.setScreen(null); });
        }
        private static void shot_(int gap, String n) { DevTest.shot(gap, n); }
    }
    static void guns(boolean heavy) { Guns.all(heavy); }

    // ------------------------------------------------------------------ cenario comum: bancada e doca longe das outras provas
    private static final BlockPos B = new BlockPos(30, -60, 30), K = new BlockPos(36, -60, 30);
    private static void put(ServerPlayer p, BlockPos b, String id) { Block k = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)); if (k.defaultBlockState().isAir()) { check(id + " existe", false); return; } p.serverLevel().setBlockAndUpdate(b, k.defaultBlockState()); k.setPlacedBy(p.serverLevel(), b, p.serverLevel().getBlockState(b), p, new ItemStack(k)); }
    private static void scene() { start(); server(3, p -> { look(p, 33.5, -57.5, 25.5, 0, 35); p.setGameMode(net.minecraft.world.level.GameType.CREATIVE); p.getAbilities().flying = true; p.onUpdateAbilities(); for (BlockPos q : BlockPos.betweenClosed(24, -60, 24, 50, -55, 40)) if (!p.level().getBlockState(q).isAir()) p.serverLevel().setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2); }); server(5, p -> { put(p, B, "exoarmors:exo_bench"); put(p, K, "exoarmors:suit_dock"); be(p).energy.set(0); kd(p).energy.set(0); }); }
    private static BenchBlockEntity be(ServerPlayer p) { return (BenchBlockEntity) p.level().getBlockEntity(B); }
    private static DockBlockEntity kd(ServerPlayer p) { return (DockBlockEntity) p.level().getBlockEntity(K); }

    // ------------------------------------------------------------------ 53: exoconduto
    private static final class Pipes {
        static Holder<com.enderio.enderio.api.conduits.Conduit<?, ?>> kind(ServerPlayer p, String id) { return p.registryAccess().registryOrThrow(com.enderio.enderio.api.EnderIORegistries.Keys.CONDUIT).getHolder(ResourceLocation.parse(id)).orElseThrow(); }
        static void lay(ServerPlayer p, BlockPos at, String id) { ItemStack s = com.enderio.enderio.api.conduits.ConduitApi.INSTANCE.getConduitItem(kind(p, id), 4); p.setItemInHand(InteractionHand.MAIN_HAND, s); boolean has = !p.level().getBlockState(at).isAir(); BlockPos on = has ? at : at.below(); s.useOn(new UseOnContext(p.level(), p, InteractionHand.MAIN_HAND, s, new BlockHitResult(Vec3.atCenterOf(on).add(0, has ? 0 : .5, 0), Direction.UP, on, false))); p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); }
        static com.enderio.enderio.api.conduits.bundle.ConduitBundle pipe(ServerPlayer p, BlockPos b) { return p.level().getBlockEntity(b) instanceof com.enderio.enderio.api.conduits.bundle.ConduitBundle c ? c : null; }
        static void side(ServerPlayer p, BlockPos b, Direction d, boolean in, boolean out) { pipe(p, b).setConnectionConfig(kind(p, "exoarmors:exo"), d, new EnderConduit.Side(in, out, com.enderio.enderio.api.io.RedstoneControl.ALWAYS_ACTIVE, DyeColor.RED)); }
        static void all() {
            scene(); server(5, p -> { check("conduto no registro", p.registryAccess().registryOrThrow(com.enderio.enderio.api.EnderIORegistries.Keys.CONDUIT).containsKey(ExoArmors.id("exo"))); var r = p.server.getRecipeManager().byKey(ExoArmors.id("compat/enderio_conduit")); check("receita", r.isPresent() && !r.get().value().getResultItem(p.registryAccess()).isEmpty()); check("nome: " + com.enderio.enderio.api.conduits.ConduitApi.INSTANCE.getConduitItem(kind(p, "exoarmors:exo")).getHoverName().getString(), true); });
            server(45, p -> { check("sem conduto a doca nao tem bancada", !kd(p).linked); for (int x = 31; x <= 34; x++) lay(p, new BlockPos(x, -60, 30), "exoarmors:exo"); check("conduto colocado", pipe(p, B.east()) != null); be(p).energy.set(200_000); });
            server(50, p -> { check("doca ligada a bancada pelo conduto", kd(p).linked); check("energia da bancada foi para a doca: " + kd(p).energy.getEnergyStored(), kd(p).energy.getEnergyStored() > 20_000); });
            shot(2, "a0_conduto");
            // gerador encostado empurra; feixe com outros condutos
            server(1, p -> { for (int x = 31; x <= 34; x++) for (String c : List.of("enderio:energy", "enderio:item")) pipe(p, new BlockPos(x, -60, 30)).addConduit(kind(p, c), Direction.UP, p); check("tres condutos no mesmo bloco: " + pipe(p, B.east()).getConduits().size(), pipe(p, B.east()).getConduits().size() == 3); }); server(45, p -> check("continua ligada com outros condutos no feixe", kd(p).linked)); shot(2, "a1_feixe");
            server(1, p -> { for (int x = 31; x <= 34; x++) for (String c : List.of("enderio:energy", "enderio:item")) pipe(p, new BlockPos(x, -60, 30)).removeConduit(kind(p, c), i -> {}); be(p).energy.set(0); kd(p).energy.set(0); put(p, new BlockPos(32, -60, 31), "exoarmors:steam_generator"); ((GeneratorBlockEntity) p.level().getBlockEntity(new BlockPos(32, -60, 31))).energy.set(10_000); });
            server(30, p -> check("gerador ao lado alimenta a rede: " + (be(p).energy.getEnergyStored() + kd(p).energy.getEnergyStored()), be(p).energy.getEnergyStored() + kd(p).energy.getEnergyStored() > 5_000));
            // Cabo Exo emendado no conduto
            server(1, p -> { put(p, new BlockPos(33, -60, 29), "exoarmors:exo_cable"); put(p, new BlockPos(33, -60, 28), "exoarmors:exo_cable"); put(p, new BlockPos(33, -60, 27), "exoarmors:suit_rack"); be(p).energy.set(300_000); });
            server(50, p -> { BlockState s = p.level().getBlockState(new BlockPos(33, -60, 29)); check("cabo encosta no conduto", s.getValue(net.minecraft.world.level.block.PipeBlock.SOUTH)); RackBlockEntity r = rack(p, new BlockPos(33, -60, 27)); check("Doca MK1 alimentada: conduto, cabo, doca: " + (r == null ? "sem doca" : r.energy.getEnergyStored()), r != null && r.energy.getEnergyStored() > 1_000); }); at(1, () -> check("no cliente o cabo tambem encosta", mc.level.getBlockState(new BlockPos(33, -60, 29)).getValue(net.minecraft.world.level.block.PipeBlock.SOUTH))); shot(2, "a2_cabo");
            // baterias do Ender IO: uma so extrai, outra so recebe a sobra
            BlockPos full = new BlockPos(31, -59, 30), rest = new BlockPos(34, -59, 30);
            server(1, p -> { put(p, full, "enderio:basic_capacitor_bank"); put(p, rest, "enderio:basic_capacitor_bank"); fill(p, full, 1_000_000); be(p).energy.set(0); kd(p).energy.set(0); }); server(3, p -> { check("bateria encostou no conduto", pipe(p, full.below()).getConnectionStatus(kind(p, "exoarmors:exo"), Direction.UP).isEndpoint()); check("carga inicial: " + energy(p, full), energy(p, full) > 0); side(p, rest.below(), Direction.UP, true, false); }); int[] was = {0};
            server(60, p -> { was[0] = energy(p, full); check("extrai da bateria para as maquinas: bancada " + be(p).energy.getEnergyStored() + ", doca " + kd(p).energy.getEnergyStored(), be(p).energy.getEnergyStored() > 0 && kd(p).energy.getEnergyStored() > 0); be(p).energy.set(be(p).energy.getMaxEnergyStored()); kd(p).energy.set(kd(p).energy.getMaxEnergyStored()); rack(p, new BlockPos(33, -60, 27)).energy.set(9_999_999); fill(p, full, 1_000_000); });
            server(30, p -> { check("cheias as maquinas, a sobra vai para o lado que so insere: " + energy(p, rest), energy(p, rest) > 0); side(p, full.below(), Direction.UP, false, true); side(p, B.east(), Direction.WEST, false, false); }); server(50, p -> { check("lado da bancada desligado: a doca perde a bancada", !kd(p).linked); pipe(p, B.east()).tryConnectTo(kind(p, "exoarmors:exo"), Direction.WEST, true); }); server(45, p -> check("religado", kd(p).linked));
            // tela, com a mira de verdade
            server(1, p -> { p.level().setBlockAndUpdate(full, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()); p.level().setBlockAndUpdate(rest, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()); p.level().setBlockAndUpdate(new BlockPos(32, -60, 31), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()); p.getAbilities().flying = false; p.onUpdateAbilities(); look(p, 34.9, -60, 28.6, 0, 40); });
            at(8, () -> { double dx = 34.93 - mc.player.getX(), dy = -59.5 - mc.player.getEyeY(), dz = 30.5 - mc.player.getZ(); mc.player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz))); mc.player.setXRot((float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))); }); shot(3, "a3_mira"); at(1, () -> { mc.options.keyUse.setDown(true); net.minecraft.client.KeyMapping.click(mc.options.keyUse.getKey()); }); at(1, () -> mc.options.keyUse.setDown(false)); at(8, () -> check("tela do conduto: " + (mc.screen == null ? "nenhuma" : mc.screen.getClass().getSimpleName()), mc.screen != null && mc.screen.getClass().getSimpleName().contains("Conduit"))); shot(2, "a4_tela"); at(1, () -> { if (mc.screen != null) mc.player.closeContainer(); });
            server(2, p -> { p.getInventory().setItem(0, com.enderio.enderio.api.conduits.ConduitApi.INSTANCE.getConduitItem(kind(p, "exoarmors:exo"), 8)); p.getInventory().selected = 0; for (int x = 31; x <= 34; x++) p.level().destroyBlock(new BlockPos(x, -60, 30), false); }); shot(8, "a5_item"); server(45, p -> check("quebrado: a doca perde a bancada", !kd(p).linked));
        }
        static net.neoforged.neoforge.energy.IEnergyStorage cap(ServerPlayer p, BlockPos b) { for (Direction d : Direction.values()) { var e = p.level().getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, b, d); if (e != null) return e; } return null; }
        static int energy(ServerPlayer p, BlockPos b) { var e = cap(p, b); return e == null ? -1 : e.getEnergyStored(); }
        static void fill(ServerPlayer p, BlockPos b, int n) { var e = cap(p, b); if (e == null) { check("bateria tem energia", false); return; } for (int i = 0; i < 400 && n > 0; i++) { int k = e.receiveEnergy(n, false); if (k <= 0) break; n -= k; } }
    }
    static void pipes() { Pipes.all(); }

    // ------------------------------------------------------------------ 54: XNet
    private static final class Nets {
        static int seen, seen2; static final BlockPos C1 = new BlockPos(34, -60, 30), CB = new BlockPos(31, -60, 30), SRC = new BlockPos(32, -60, 34), CTRL = new BlockPos(33, -60, 34);
        static Object call(Object o, String n, Object... a) { try { for (var m : o.getClass().getDeclaredMethods()) if (m.getName().equals(n) && m.getParameterCount() == a.length) { m.setAccessible(true); return m.invoke(o, a); } } catch (ReflectiveOperationException e) { ExoArmors.LOG.error("[DEVTEST] FAIL " + n, e); } return null; }
        static mcjty.xnet.modules.controller.blocks.TileEntityController ctrl(ServerPlayer p) { return (mcjty.xnet.modules.controller.blocks.TileEntityController) p.level().getBlockEntity(CTRL); }
        static void link(ServerPlayer p, int ch, BlockPos connector, Direction to, String mode) {
            var info = (mcjty.xnet.client.ConnectorInfo) call(ctrl(p), "createConnector", ch, new mcjty.rftoolsbase.api.xnet.keys.SidedPos(connector.relative(to), to.getOpposite()));
            var s = info.getConnectorSettings(); try { var f = s.getClass().getDeclaredField(ch == 0 ? "energyMode" : "itemMode"); f.setAccessible(true); f.set(s, mcjty.xnet.apiimpl.enums.InsExtMode.valueOf(mode)); } catch (ReflectiveOperationException e) { check("modo do conector", false); }
        }
        static void all() {
            scene(); server(45, p -> {
                check("borda da doca tem block entity", p.level().getBlockEntity(new BlockPos(35, -60, 30)) instanceof PartBlockEntity); BlockPos half = BenchBlock.other(p.level().getBlockState(B), B); check("metade da bancada tem block entity", p.level().getBlockEntity(half) instanceof PartBlockEntity);
                put(p, C1, "xnet:connector"); put(p, new BlockPos(33, -60, 30), "xnet:netcable"); put(p, new BlockPos(32, -60, 30), "xnet:netcable"); put(p, CB, "xnet:connector"); for (int z = 31; z <= 33; z++) put(p, new BlockPos(32, -60, z), "xnet:netcable"); put(p, SRC, "xnet:connector"); put(p, new BlockPos(31, -60, 34), "exoarmors:steam_generator"); });
            server(10, p -> { var d = mcjty.xnet.modules.cables.blocks.ConnectorBlock.class; check("conector ve a borda da doca", mcjty.xnet.modules.cables.blocks.ConnectorBlock.isConnectable(p.level(), C1, Direction.EAST)); check("conector ve a bancada", mcjty.xnet.modules.cables.blocks.ConnectorBlock.isConnectable(p.level(), CB, Direction.WEST)); check("conector ve o gerador", mcjty.xnet.modules.cables.blocks.ConnectorBlock.isConnectable(p.level(), SRC, Direction.WEST)); });
            // acoplador sem controlador: nao ha rede
            server(1, p -> { LinkData.get(p.serverLevel()).set(p.serverLevel(), C1, true); LinkData.get(p.serverLevel()).set(p.serverLevel(), CB, true); check("cabos do XNet aceitam acoplador", p.level().getBlockState(C1).is(ExoNet.LINKABLE) && p.level().getBlockState(new BlockPos(33, -60, 30)).is(ExoNet.LINKABLE)); }); server(50, p -> check("sem controlador nao liga", !kd(p).linked));
            server(1, p -> { put(p, CTRL, "xnet:controller"); }); server(20, p -> { check("controlador na rede: " + ctrl(p).getNetworkId(), ctrl(p).getNetworkId() != null); }); server(50, p -> { check("acopladores ligam a doca a bancada pelo XNet", kd(p).linked); be(p).energy.set(200_000); kd(p).energy.set(0); }); server(20, p -> check("e a energia da bancada passa: " + kd(p).energy.getEnergyStored(), kd(p).energy.getEnergyStored() > 10_000)); shot(2, "a0_acoplador");
            server(1, p -> { LinkData.get(p.serverLevel()).set(p.serverLevel(), C1, false); LinkData.get(p.serverLevel()).set(p.serverLevel(), CB, false); }); server(45, p -> check("sem acoplador, solta", !kd(p).linked));
            // canal de energia do XNet: gerador -> doca e bancada
            server(1, p -> { be(p).energy.set(0); kd(p).energy.set(0); call(ctrl(p), "createChannel", 0, "xnet.energy"); ctrl(p).getChannels().get(0).setEnabled(true); link(p, 0, SRC, Direction.WEST, "EXT"); link(p, 0, C1, Direction.EAST, "INS"); link(p, 0, CB, Direction.WEST, "INS"); put(p, SRC.south(), "minecraft:chest"); ((net.minecraft.world.level.block.entity.ChestBlockEntity) p.level().getBlockEntity(SRC.south())).setItem(0, new ItemStack(Items.IRON_INGOT, 32)); call(ctrl(p), "createChannel", 1, "xnet.item"); ctrl(p).getChannels().get(1).setEnabled(true); link(p, 1, SRC, Direction.SOUTH, "EXT"); link(p, 1, CB, Direction.WEST, "INS"); call(ctrl(p), "markAsDirty"); });
            for (int i = 0; i < 16; i++) server(5, p -> { for (ExoEnergy e : List.of(kd(p).energy, be(p).energy)) if (e.getEnergyStored() > 10_000 && e.getEnergyStored() < e.getMaxEnergyStored()) { if (e == be(p).energy) seen2 = e.getEnergyStored(); else seen = e.getEnergyStored(); e.set(e.getMaxEnergyStored()); } ((GeneratorBlockEntity) p.level().getBlockEntity(new BlockPos(31, -60, 34))).energy.set(5_000); var c = p.level().getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, CTRL, Direction.UP); if (c != null) for (int k = 0; k < 20; k++) c.receiveEnergy(10_000, false); });
            server(5, p -> { int iron = 0; for (int k = 0; k < be(p).items.getSlots(); k++) if (be(p).items.getStackInSlot(k).is(Items.IRON_INGOT)) iron += be(p).items.getStackInSlot(k).getCount(); check("canal de itens leva ferro do bau a bancada: " + iron, iron > 0); check("canal de energia chega na borda da doca: " + seen, seen > 0); check("e na bancada: " + seen2, seen2 > 0); }); shot(2, "a1_xnet");
        }
    }
    static void nets() { Nets.all(); }
    private DevFive() {}
}
