package dev.exoarmors.devtest;

import static dev.exoarmors.devtest.DevTest.*;

import com.mojang.authlib.GameProfile;
import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.client.SuitAnim;
import dev.exoarmors.client.screen.*;
import dev.exoarmors.data.*;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/** Provas da 0.5.0: tela da doca, acesso, FTB Teams, novo fluxo da doca MK1, camera livre, HUD a vapor e pouso. */
final class DevMore {
    private static final BlockPos DOCK = new BlockPos(6, -60, 4), RACK = new BlockPos(-5, -60, 6); private static final UUID PAL = UUID.fromString("11111111-2222-4333-8444-555555555555");
    private static float a, b; private static double y0;
    private static void unlock(ServerPlayer p) { Research.of(p).unlocked.addAll(p.registryAccess().registryOrThrow(ResearchNode.KEY).keySet()); Net.syncData(p); }
    private static DockBlockEntity cd() { return (DockBlockEntity) mc.level.getBlockEntity(DOCK); }
    private static FakePlayer pal(ServerPlayer p) { return FakePlayerFactory.get(p.serverLevel(), new GameProfile(PAL, "Amigo")); }
    private static void rackAt(ServerPlayer p) { for (int i = 0; i < 3; i++) p.level().setBlockAndUpdate(RACK.above(i), Reg.RACK.get().defaultBlockState().setValue(RackBlock.PART, i)); int i = 0; for (ArmorItem.Type t : new ArmorItem.Type[]{ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS}) rack(p, RACK).items.setStackInSlot(i++, full(SuitType.MK1, t)); rack(p, RACK).energy.set(50_000); }

    static void docks() {
        // ---- a tela acompanha o jogador
        server(5, p -> { unlock(p); set(p, BENCH.east(2), "air"); dock(p, DOCK).energy.set(900_000); store(p, DOCK, 0, SuitType.MK2); dock(p, DOCK).owner.set(p); look(p, 4.5, -60, .2, -35, 25); });
        at(50, () -> a = cd().turn); shot(1, "a0_tela_esq"); server(1, p -> look(p, 8.6, -60, 2.2, 40, 30)); at(50, () -> { b = cd().turn; check("tela gira entre um lado e outro: " + a + " -> " + b, Math.abs(Mth.wrapDegrees(a - b)) > 25); }); shot(1, "a1_tela_dir");
        server(1, p -> look(p, 5.2, -60, 7.4, 180, 25)); at(60, () -> check("e olha para tras: " + cd().turn, Math.abs(Mth.wrapDegrees(cd().turn - b)) > 60)); shot(1, "a2_tela_tras");
        server(1, p -> look(p, 6.5, -60, -2, 0, 15)); at(70, () -> check("longe, volta para a frente: " + cd().turn, Math.abs(cd().turn - DockBlockEntity.FRONT) < 2));
        server(1, p -> { Owner o = dock(p, DOCK).owner; o.id = PAL; o.name = "Amigo"; o.locked = true; dock(p, DOCK).sync(); look(p, 8.6, -60, 2.2, 40, 30); }); at(60, () -> check("doca privada de outro ignora quem nao tem acesso: " + cd().turn, Math.abs(cd().turn - DockBlockEntity.FRONT) < 2));
        server(1, p -> { Owner o = dock(p, DOCK).owner; o.trusted.put(p.getUUID(), "Dev"); dock(p, DOCK).sync(); }); at(60, () -> check("com acesso ela acompanha: " + cd().turn, Math.abs(cd().turn - DockBlockEntity.FRONT) > 10));
        // ---- lista de acesso
        server(1, p -> {
            Owner o = dock(p, DOCK).owner; FakePlayer f = pal(p); f.setPos(8.5, -59.5, 2.5); check("liberado usa, mas nao manda", o.allows(p) && !o.rules(p) && p.level().getBlockState(DOCK).getDestroyProgress(p, p.level(), DOCK) == 0);
            ModuleServer.access(p, new Net.Access(DOCK, Net.Access.PRIVATE, "")); ModuleServer.access(p, new Net.Access(DOCK, Net.Access.REMOVE, p.getUUID().toString())); check("liberado nao muda o acesso", o.locked && o.trusted.size() == 1);
            o.trusted.clear(); o.set(p); o.locked = true; check("sem estar na lista nao usa", !o.allows(f)); p.server.getProfileCache().add(new GameProfile(PAL, "Amigo"));
            ModuleServer.access(p, new Net.Access(DOCK, Net.Access.ADD, "nome invalido!")); check("nome invalido recusado", o.trusted.isEmpty()); ModuleServer.access(p, new Net.Access(DOCK, Net.Access.ADD, "Amigo"));
        });
        server(20, p -> {
            Owner o = dock(p, DOCK).owner; FakePlayer f = pal(p); check("liberar pelo nome: " + o.trusted, "Amigo".equals(o.trusted.get(PAL)) && o.allows(f)); int s = dock(p, DOCK).selected; SuitServer.dock(f, dock(p, DOCK), new Net.DockAction(Net.DockAction.SELECT, 1)); check("amigo mexe na doca", dock(p, DOCK).selected == 1); dock(p, DOCK).select(s);
            var tag = dock(p, DOCK).saveWithoutMetadata(p.registryAccess()); DockBlockEntity q = new DockBlockEntity(DOCK, dock(p, DOCK).getBlockState()); q.loadWithComponents(tag, p.registryAccess()); check("lista sobrevive a salvar", q.owner.trusted.containsKey(PAL) && q.owner.locked);
            o.trusted.put(UUID.randomUUID(), "Construtora_77"); dock(p, DOCK).sync(); look(p, 6.5, -60, 1.5, 0, 20); dock(p, DOCK).openScreen(p);
        });
        at(15, () -> { if (mc.screen instanceof DockScreen d) d.tab(0); }); shot(6, "b0_doca_tela"); at(1, () -> mc.setScreen(new AccessScreen(DOCK, mc.screen))); shot(8, "b1_acesso"); at(1, () -> mc.screen.onClose()); at(3, () -> check("fechar o acesso volta para a doca", mc.screen instanceof DockScreen));
        server(2, p -> { p.closeContainer(); ModuleServer.access(p, new Net.Access(DOCK, Net.Access.REMOVE, PAL.toString())); check("retirar da lista", !dock(p, DOCK).owner.allows(pal(p))); });
        // ---- MK2: camera livre ao vestir
        server(5, p -> { look(p, 6.5, -59.6875, 4.5, 0, 0); dock(p, DOCK).start(p); check("doca MK2 comecou", dock(p, DOCK).mode == DockBlockEntity.DRESS); });
        shot(50, "c0_mk2_camera"); at(1, () -> { a = mc.player.getYRot(); mc.player.turn(600, 0); b = mc.player.getYRot(); }); at(12, () -> check("camera ficou onde o mouse deixou: " + a + " -> " + mc.player.getYRot() + "; corpo " + mc.player.yBodyRot, Math.abs(mc.player.getYRot() - b) < 4 && Math.abs(b - a) > 60 && Math.abs(Mth.wrapDegrees(mc.player.yBodyRot - SuitFacing())) < 3)); shot(1, "c1_mk2_girada");
        at(1, () -> mc.player.turn(700, 120)); shot(20, "c2_mk2_girada"); server(80, p -> { check("MK2 vestida", Suit.full(p) && !Suit.state(p).has(SuitState.DOCKED)); wear(p, null); }); at(2, () -> check("camera voltou", mc.options.getCameraType() == CameraType.FIRST_PERSON));
        // ---- doca MK1
        server(5, p -> { rackAt(p); look(p, -4.5, -60, 3.2, 0, 8); }); server(10, p -> { p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); rack(p, RACK).use(p); check("clique abre", rack(p, RACK).mode == RackBlockEntity.OPENED && !Suit.state(p).has(SuitState.DOCKED)); });
        for (int i = 0; i < 4; i++) shot(7, "d0_abre_" + i); server(12, p -> check("fica aberta esperando", rack(p, RACK).mode == RackBlockEntity.OPENED && !Suit.wearing(p)));
        at(1, () -> mc.options.keyUp.setDown(true)); at(16, () -> mc.options.keyUp.setDown(false)); server(1, p -> check("subir na base comeca a fechar", rack(p, RACK).mode == RackBlockEntity.DRESS && Suit.state(p).has(SuitState.DOCKED)));
        for (int i = 0; i < 6; i++) { shot(6, "d1_fecha_" + i); if (i == 2) at(1, () -> mc.player.turn(-260, 0)); }
        server(16, p -> check("vestida, parado na base", Suit.full(p) && Suit.core(p) == SuitType.MK1 && rack(p, RACK).over(p) && rack(p, RACK).mode == 0 && !Suit.state(p).has(SuitState.DOCKED))); shot(3, "d2_hud_boot"); shot(50, "d3_hud_mk1");
        at(1, () -> mc.options.keyShift.setDown(true)); at(5, () -> mc.options.keyShift.setDown(false)); server(1, p -> check("agachar na base guarda", rack(p, RACK).mode == RackBlockEntity.UNDRESS));
        for (int i = 0; i < 8; i++) shot(9, "d4_sai_" + i); server(20, p -> check("guardada e jogador fora da base: " + p.position(), Suit.core(p) == null && rack(p, RACK).mode == 0 && !rack(p, RACK).over(p) && !rack(p, RACK).items.getStackInSlot(1).isEmpty()));
        server(5, p -> { rack(p, RACK).use(p); }); server(425, p -> check("sem ninguem subir, fecha sozinha: modo " + rack(p, RACK).mode, rack(p, RACK).mode == RackBlockEntity.CLOSING || rack(p, RACK).mode == 0));
        server(30, p -> { wear(p, SuitType.MK1); for (int i = 0; i < 4; i++) rack(p, RACK).items.setStackInSlot(i, ItemStack.EMPTY); look(p, -4.5, -60, 3.2, 0, 8); rack(p, RACK).use(p); check("clicar de longe vestido so avisa", rack(p, RACK).mode == 0); look(p, -4.5, -59.875, 6.2, 0, 0); });
        server(4, p -> check("ao subir, guarda", rack(p, RACK).mode == RackBlockEntity.UNDRESS)); server(100, p -> { check("pecas de volta", !rack(p, RACK).items.getStackInSlot(0).isEmpty()); rack(p, RACK).owner.set(p); rack(p, RACK).items.setStackInSlot(1, rack(p, RACK).items.getStackInSlot(1).copy()); look(p, -4.5, -60, 3.5, 0, 0); for (SuitModule m : new SuitModule[]{SuitModule.BATTERY, SuitModule.SOLAR, SuitModule.REACTIVE}) p.getInventory().add(new ItemStack(Reg.MODULE.get(m).get(), 2)); ModuleServer.action(p, new Net.ModuleAction(0, Optional.of(RACK), 1, SuitModule.BATTERY)); });
        // ---- interface da MK1
        at(8, () -> mc.setScreen(new ModuleScreen(RACK))); shot(8, "e0_doca_mk1"); at(1, () -> mc.setScreen(new AccessScreen(RACK, mc.screen))); shot(8, "e1_acesso_mk1"); at(1, () -> mc.setScreen(null));
        server(1, p -> { wear(p, SuitType.MK1); for (ArmorItem.Type t : new ArmorItem.Type[]{ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS}) { ItemStack s = p.getItemBySlot(t.getSlot()); s.setDamageValue((int) (s.getMaxDamage() * (t == ArmorItem.Type.CHESTPLATE ? .65 : .9))); } look(p, .5, -60, -6.5, 180, 0); });
        shot(12, "e2_boot"); shot(20, "e2b_boot"); shot(40, "e3_hud"); at(1, () -> net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(org.lwjgl.glfw.GLFW.GLFW_KEY_V))); at(8, () -> { if (mc.screen instanceof RadialScreen r) r.point(1); }); shot(10, "e4_radial"); at(1, () -> mc.setScreen(null));
        server(1, p -> { for (var s : Suit.SLOTS) p.getItemBySlot(s).set(Reg.ENERGY.get(), 900); }); shot(40, "e5_aviso");
    }
    private static float SuitFacing() { return mc.level.getBlockState(DOCK).getValue(MachineBlock.FACING).toYRot(); }

    // ------------------------------------------------------------------ pouso
    private static void dive(SuitType t, String n, boolean boost, float camYaw) {
        server(5, p -> { p.getAbilities().invulnerable = true; wear(p, t); look(p, .5, -34, -8.5, 180, 0); }); server(3, p -> SuitServer.input(p, Net.Key.FLIGHT, true)); at(6, () -> { mc.player.getAbilities().flying = true; mc.player.onUpdateAbilities(); mc.player.setXRot(boost ? 86 : 0); });
        at(2, () -> { cam = camYaw; if (boost) { mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(true); } else mc.options.keyShift.setDown(true); });
        at(1, () -> watch(n, 0, boost));
        at(130, () -> { check(n + ": animacao de pouso disparou", hits); hits = false; mc.setCameraEntity(mc.player); });
        server(1, p -> check(n + ": voo desligou, sem dano e no chao", !Suit.state(p).has(SuitState.FLIGHT) && p.getHealth() == p.getMaxHealth() && p.onGround()));
    }
    private static boolean hits; private static float cam;
    /** Espera o impacto e fotografa a partir dele. */
    private static void watch(String n, int k, boolean boost) {
        if (SuitAnim.of(mc.player).landAge < 0 && !hits) { if (k < 110) mc.tell(() -> later(1, () -> watch(n, k + 1, boost))); return; }
        if (!hits) { hits = true; mc.options.keyUp.setDown(false); mc.options.keySprint.setDown(false); mc.options.keyShift.setDown(false); mc.player.setXRot(4); if (cam < 900) { mc.player.xxa = mc.player.zza = 0; side(mc.player.position().add(0, .75, 0).add(Vec3.directionFromRotation(0, cam).scale(-2.7)), cam); } }
        for (int i : new int[]{1, 4, 9, 16, 22, 28, 36}) later(i, () -> net.minecraft.client.Screenshot.grab(mc.gameDirectory, n + String.format("_%02d", i) + ".png", mc.getMainRenderTarget(), c -> {}));
    }
    private static void later(int ticks, Runnable r) { long go = mc.level.getGameTime() + ticks; class W implements Runnable { public void run() { if (mc.level.getGameTime() >= go) r.run(); else new Thread(() -> { try { Thread.sleep(8); } catch (InterruptedException e) { } mc.tell(this); }).start(); } } mc.tell(new W()); }
    static void landing() {
        server(5, DevMore::unlock);
        at(1, () -> mc.options.hideGui = true); dive(SuitType.MK2, "f0_mk2", true, 125); dive(SuitType.MK3, "f1_mk3", true, 90); dive(SuitType.MK2, "f1b_frente", true, 35); dive(SuitType.MK2, "f2_suave", false, 0); dive(SuitType.MK2, "f3_primeira", true, 999);
        // descer pouquinho nao dispara
        server(5, p -> { wear(p, SuitType.MK2); look(p, .5, -60, -8.5, 180, 0); }); server(3, p -> SuitServer.input(p, Net.Key.FLIGHT, true)); at(28, () -> mc.options.keyShift.setDown(true)); at(30, () -> { mc.options.keyShift.setDown(false); check("descida curta pousa normal", SuitAnim.of(mc.player).landAge < 0); }); server(1, p -> check("e o voo desliga", !Suit.state(p).has(SuitState.FLIGHT)));
    }

    // ------------------------------------------------------------------ acoplador encostado em cada maquina, por cada lado
    private static void wire(ServerPlayer p, int x, int y, int z, int dx, int dy, int dz) { for (int i = 0; i < 3; i++) set(p, new BlockPos(x + dx * i, y + dy * i, z + dz * i), "refinedstorage:cable"); LinkData.get(p.serverLevel()).set(p.serverLevel(), new BlockPos(x, y, z), true); }
    static void couplers() {
        server(5, p -> { set(p, BENCH, "air"); set(p, BENCH.west(), "air"); set(p, BENCH.east(2), "air"); set(p, DOCK, "air"); });
        server(5, p -> {
            BlockPos r = new BlockPos(0, -60, 0), k = new BlockPos(6, -60, 0), d = new BlockPos(13, -60, 0);
            for (int i = 0; i < 3; i++) p.level().setBlockAndUpdate(r.above(i), Reg.RACK.get().defaultBlockState().setValue(RackBlock.PART, i)); // de frente para o norte
            wire(p, -1, -60, 0, -1, 0, 0); wire(p, 0, -60, 1, 0, 0, 1); wire(p, 1, -59, 0, 1, 0, 0);
            set(p, k, "exoarmors:exo_bench"); wire(p, 5, -60, 0, -1, 0, 0); wire(p, 6, -60, 1, 0, 0, 1); wire(p, 7, -60, 0, 1, 0, 0); wire(p, 6, -60, -1, 0, 0, -1);
            set(p, d, "exoarmors:suit_dock"); wire(p, 11, -60, 0, 0, 1, 0); wire(p, 13, -60, 2, 0, 0, 1); wire(p, 13, -60, -2, 0, 0, -1); set(p, new BlockPos(9, -60, 5), "exoarmors:exo_cable"); wire(p, 10, -60, 5, 1, 0, 0); wire(p, 3, -60, 6, 1, 0, 0);
        });
        server(20, p -> look(p, -2.6, -59, -2.2, -45, 38)); shot(12, "h0_rack_lado"); server(1, p -> look(p, 2.8, -59, 2.8, 135, 30)); shot(12, "h1_rack_tras"); server(1, p -> look(p, 3.8, -59, -2.4, -45, 40)); shot(12, "h2_banc_frente"); server(1, p -> look(p, 8.8, -59, 3.4, 135, 35)); shot(12, "h3_banc_tras");
        server(1, p -> look(p, 10.6, -59, -3.6, -30, 35)); shot(12, "h4_doca"); server(1, p -> look(p, 10.8, -59, 3.2, -120, 38)); shot(12, "h5_doca2"); server(1, p -> look(p, 9.6, -60, 7.4, 180, 35)); shot(12, "h6_cabo"); server(1, p -> look(p, 3.6, -60, 8.2, 180, 40)); shot(12, "h7_solto"); at(1, () -> check("vitrine dos acopladores", true));
    }

    // ------------------------------------------------------------------ FTB Teams
    static void teams() {
        server(5, p -> { check("FTB Teams carregado", dev.exoarmors.compat.FtbTeams.LOADED); Ftb.party(p); Owner o = dock(p, DOCK).owner; o.set(p); o.locked = true; check("time nao entra sozinho", !o.allows(pal(p))); look(p, 6.5, -60, 1.5, 0, 20); ModuleServer.access(p, new Net.Access(DOCK, Net.Access.TEAM, "")); check("membro do time entra", o.team == Owner.MEMBERS && o.allows(pal(p)));
            Ftb.rank(p, "ALLY"); check("aliado nao entra em 'meu time'", !o.allows(pal(p))); ModuleServer.access(p, new Net.Access(DOCK, Net.Access.TEAM, "")); check("aliado entra em 'time e aliados'", o.allows(pal(p))); });
        server(50, p -> { check("lista manual continua valendo junto", dock(p, DOCK).owner.trusted.isEmpty()); dock(p, DOCK).owner.trusted.put(UUID.randomUUID(), "Vizinho"); dock(p, DOCK).sync(); }); at(5, () -> { FakeCheck(); mc.setScreen(new AccessScreen(DOCK, null)); }); shot(8, "g0_ftb"); at(1, () -> mc.setScreen(null));
        server(1, p -> { ModuleServer.access(p, new Net.Access(DOCK, Net.Access.TEAM, "")); check("desligar o time fecha de novo", dock(p, DOCK).owner.team == 0 && !dock(p, DOCK).owner.allows(pal(p))); });
    }
    private static void FakeCheck() { check("cliente sabe quem do time entra", cd().owner.allows(new net.minecraft.client.player.RemotePlayer(mc.level, new GameProfile(PAL, "Amigo")))); }
    private static final class Ftb {
        static dev.ftb.mods.ftbteams.api.Team team;
        static void party(ServerPlayer p) { try { team = dev.ftb.mods.ftbteams.api.FTBTeamsAPI.api().getManager().createPartyTeam(p, "Oficina", "", dev.ftb.mods.ftblibrary.icon.Color4I.WHITE); rank(p, "MEMBER"); } catch (Exception e) { throw new RuntimeException(e); } }
        static void rank(ServerPlayer p, String r) { try { for (Class<?> c = team.getClass(); c != null; c = c.getSuperclass()) for (var m : c.getDeclaredMethods()) if (m.getName().equals("addMember") && m.getParameterCount() == 2) { m.setAccessible(true); m.invoke(team, PAL, dev.ftb.mods.ftbteams.api.TeamRank.valueOf(r)); return; } throw new IllegalStateException("addMember"); } catch (ReflectiveOperationException e) { throw new RuntimeException(e); } }
    }
}
