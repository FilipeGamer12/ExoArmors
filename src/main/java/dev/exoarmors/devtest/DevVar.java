package dev.exoarmors.devtest;

import static dev.exoarmors.devtest.DevNano.*;
import static dev.exoarmors.devtest.DevTest.*;

import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.client.screen.BenchScreen;
import dev.exoarmors.data.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;

/** 205: a janela de pesquisa em cada escala, com zoom. 206: receitas alternativas de outros mods. */
final class DevVar {
    private static final BlockPos B = new BlockPos(30, -60, 26);
    private static BenchBlockEntity be(ServerPlayer p) { return (BenchBlockEntity) p.level().getBlockEntity(B); }
    private static BenchScreen s() { return mc.screen instanceof BenchScreen b ? b : null; }
    private static void scale(int k) { mc.options.guiScale().set(k); mc.resizeDisplay(); }
    private static double[] mid() { return new double[]{s().getGuiLeft() + s().getXSize() - 6 - s().tree()[0] / 2., s().getGuiTop() + 20 + s().tree()[1] / 2.}; }
    private static double zx, zy;
    static void screens() {
        start(); server(3, DevSix::wipe); server(3, p -> { p.setGameMode(GameType.CREATIVE); DevSix.put(p, B, "exoarmors:exo_bench"); be(p).energy.set(200_000); look(p, 30.5, -60, 23.5, 0, 20); }); at(2, () -> { mc.getWindow().setWindowed(1900, 1000); scale(2); org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().getWindow(), 4, 4); });
        server(12, p -> p.openMenu(be(p), B)); at(8, () -> s().show(0, null)); shot(14, "a_escala2");
        at(1, () -> check("escala 2: maior e na mesma proporcao " + Arrays.toString(s().tree()) + " janela " + s().getXSize() + "x" + s().getYSize(), s().getXSize() == 551 && s().getYSize() == 328 && s().getGuiLeft() >= 0));
        at(1, () -> { double[] m = mid(); zx = m[0] + 90; zy = m[1] + 10; for (int i = 0; i < 2; i++) s().mouseScrolled(zx, zy, 0, 1); }); shot(16, "b_perto"); at(1, () -> check("zoom maximo exato: " + s().zoom(), s().zoom() == 2)); at(1, () -> { double[] m = mid(); int x = s().tree()[2]; s().mouseDragged(m[0], m[1], 0, 60, 0); check("arrasta no zoom: " + x + " -> " + s().tree()[2], s().tree()[2] == x - 30 || s().tree()[2] == x - 29 || s().tree()[2] == x - 31); });
        at(1, () -> { double[] m = mid(); for (int i = 0; i < 9; i++) s().mouseScrolled(m[0], m[1], 0, -1); }); shot(16, "c_longe"); at(1, () -> { check("zoom minimo: " + s().zoom(), s().zoom() == .5); double[] m = mid(); for (int i = 0; i < 1; i++) s().mouseScrolled(m[0], m[1], 0, 1); });
        at(14, () -> { double[] m = mid(); int[] t = s().tree(); var n = Research.tree(mc.level.registryAccess()).get(ExoArmors.id("swarm_theory")); check("volta a 100%: " + s().zoom(), s().zoom() == 1); s().mouseClicked(m[0] + n.x() * 40 + 11 - t[2], m[1] + n.y() * 26 + 11 - t[3], 0); }); shot(5, "d_selecionada");
        at(1, () -> s().show(1, ExoArmors.id("assembly/ion_cell"))); shot(8, "e_montagem"); at(1, () -> { check("montagem no mesmo tamanho", s().getXSize() == 551 && s().getYSize() == 328); s().show(2, null); }); shot(6, "f_estoque"); server(1, p -> { be(p).items.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 5)); p.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 3)); }); at(4, () -> { var l = mc.player.containerMenu.slots.get(0); check("espaco desenhado e clicavel no mesmo lugar: " + l.x + "," + l.y, l.x == 125 && l.y == 38); }); shot(1, "f_estoque"); at(1, () -> { s().show(0, null); s().guide(1); }); shot(6, "g_guia"); at(1, () -> { s().guide(-1); s().search("mk4"); }); shot(6, "h_busca"); at(1, () -> s().search(""));
        at(1, () -> { s().show(1, ExoArmors.id("assembly/mk1_boots")); check("montagem na escala 2: " + s().grid(), s().grid().contains("rola 0,") && s().grid().contains("icone 24")); }); server(1, p -> { for (String k : List.of("ion_cell", "mk1_boots", "servo_motor")) be(p).craft(p, ExoArmors.id("assembly/" + k), 1); }); shot(9, "m_montagem2"); at(1, () -> scale(3)); shot(8, "m_montagem3"); at(1, () -> { check("montagem na escala 3: " + s().grid(), s().grid().contains("rola 0,")); scale(4); }); shot(8, "m_montagem4"); at(1, () -> { ExoArmors.LOG.info("[DEVTEST] escala 4: {}", s().grid()); scale(3); s().show(0, null); }); shot(8, "i_escala3"); at(1, () -> { check("escala 3 cabe: " + s().getXSize() + " de " + s().width, s().getXSize() <= s().width && s().getGuiTop() >= 0); double[] m = mid(); s().mouseScrolled(m[0], m[1], 0, -1); }); shot(14, "j_escala3_longe"); at(1, () -> scale(4)); shot(8, "k_escala4"); at(1, () -> check("escala 4 cabe: " + s().getXSize() + "x" + s().getYSize() + " de " + s().width + "x" + s().height + " zoom " + s().zoom(), s().getXSize() <= s().width && s().getGuiTop() >= 0));
        server(1, p -> { Research.of(p).unlocked.clear(); dev.exoarmors.net.Net.syncData(p); p.closeContainer(); }); at(2, () -> scale(2)); server(2, p -> p.openMenu(be(p), B)); shot(10, "l_primeira_visita");
    }

    // ------------------------------------------------------------------ 207: estoque com as armaduras das docas
    private static void tap(String n) { s().mouseClicked(s().getGuiLeft() + s().spot(n)[0], s().getGuiTop() + s().spot(n)[1], 0); }
    private static void corner() { org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().getWindow(), 4, 4); mc.getToasts().clear(); }
    static void storage() {
        BlockPos D = B.east(4), K = B.west(4); start(); at(1, () -> { mc.getWindow().setWindowed(1900, 1000); scale(2); corner(); }); server(3, DevSix::wipe); server(3, p -> { clean(p); p.setGameMode(GameType.SURVIVAL); DevSix.put(p, B, "exoarmors:exo_bench"); be(p).energy.set(200_000); look(p, 30.5, -60, 23.5, 0, 20); }); server(3, p -> p.openMenu(be(p), B)); at(30, () -> { s().show(2, null); corner(); }); shot(8, "a_sem_doca");
        at(1, () -> check("sem doca: " + s().hangar(), s().hangar().equals("true 0 0"))); server(1, p -> { p.closeContainer(); DevSix.put(p, D, "exoarmors:suit_dock"); DevSix.put(p, K, "exoarmors:suit_rack"); for (int x = -3; x <= 3; x++) { BlockPos q = B.offset(x, 0, 1); if (p.level().getBlockState(q).isAir()) p.level().setBlock(q, Reg.CABLE.get().defaultBlockState(), 3); } p.level().setBlock(K.south(), Reg.CABLE.get().defaultBlockState(), 3); for (int x = -4; x <= 3; x++) p.level().neighborChanged(B.offset(x, 0, 1), net.minecraft.world.level.block.Blocks.AIR, B);
            var d = dock(p, D); int i = 0; for (var t : new ArmorItem.Type[]{ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS}) { ItemStack a = full(SuitType.MK2, t); a.set(Reg.ENERGY.get(), 30_000); a.setDamageValue(a.getMaxDamage() / 4); d.items.setStackInSlot(i, a); if (t != ArmorItem.Type.HELMET) d.items.setStackInSlot(4 + i, full(SuitType.MK3, t)); ((RackBlockEntity) p.level().getBlockEntity(K)).items.setStackInSlot(i++, full(SuitType.MK1, t)); } });
        server(50, p -> { var v = be(p).suits(p); check("servidor lista: " + v.docks() + " docas, " + v.list().stream().map(q -> q.dock().getString() + " " + q.bay() + " " + q.pieces().stream().filter(k -> !k.isEmpty()).count()).toList(), v.docks() == 2 && v.list().size() == 3); p.openMenu(be(p), B); for (int k = 0; k < 5; k++) p.getInventory().add(new ItemStack(Items.IRON_INGOT, 60)); be(p).items.setStackInSlot(0, new ItemStack(Items.REDSTONE, 64)); be(p).items.setStackInSlot(20, new ItemStack(Items.GOLD_INGOT, 3)); });
        at(25, () -> { s().show(2, null); corner(); check("tela mostra: " + s().hangar(), s().hangar().equals("true 3 0")); }); shot(6, "b_mk2"); at(1, () -> tap("next")); shot(4, "c_mk3_sem_capacete"); at(1, () -> { check("seta passa: " + s().hangar(), s().hangar().equals("true 3 1")); tap("next"); }); shot(4, "d_mk1"); at(1, () -> tap("next"));
        at(1, () -> { scale(4); }); shot(8, "e_escala4"); at(1, () -> { check("pequena: sem painel ao lado, espacos ativos", s().hangar().startsWith("false") && mc.player.containerMenu.slots.get(0).isActive()); tap("suits"); }); shot(5, "f_escala4_painel"); at(1, () -> { check("botao troca, espacos somem", !mc.player.containerMenu.slots.get(0).isActive()); tap("next"); }); at(3, () -> { check("seta tambem na pequena: " + s().hangar(), s().hangar().equals("false 3 1")); tap("suits"); }); at(3, () -> { check("e volta", mc.player.containerMenu.slots.get(0).isActive()); scale(3); }); shot(8, "g_escala3"); at(1, () -> scale(2));
        server(1, p -> { var o = dock(p, D).owner; try { var f = Owner.class.getDeclaredField("id"); f.setAccessible(true); f.set(o, java.util.UUID.randomUUID()); var k = Owner.class.getDeclaredField("locked"); k.setAccessible(true); k.setBoolean(o, true); check("doca trancada de outro nao aparece: " + be(p).suits(p).list().size(), be(p).suits(p).list().size() == 1); } catch (ReflectiveOperationException e) { check("dono " + e, false); } });
        server(1, p -> { long a = System.nanoTime(); for (int i = 0; i < 500; i++) be(p).suits(p); ExoArmors.LOG.info("[DEVTEST] PERF lista de armaduras: {} us", (System.nanoTime() - a) / 500_000); });
    }

    private static Item item(String id) { return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)); }
    private static Item circ() { return Reg.CIRCUIT.get(); } private static Item logic() { return item("ae2:logic_processor"); } private static Item flu() { return item("ae2:fluix_crystal"); }
    private static int have(ServerPlayer p, Item i) { int n = p.getInventory().countItem(i); for (int k = 0; k < 24; k++) if (be(p).items.getStackInSlot(k).is(i)) n += be(p).items.getStackInSlot(k).getCount(); return n; }
    static void recipes() {
        ResourceLocation ae = ExoArmors.id("compat/ae2_circuit"), std = ExoArmors.id("assembly/control_circuit");
        start(); at(1, () -> { mc.getWindow().setWindowed(1600, 900); scale(2); }); server(3, DevSix::wipe); server(3, p -> { clean(p); p.setGameMode(GameType.SURVIVAL); DevSix.put(p, B, "exoarmors:exo_bench"); be(p).energy.set(200_000); look(p, 30.5, -60, 23.5, 0, 20);
            var g = Variants.groups(p.level()); ExoArmors.LOG.info("[DEVTEST] com escolha: {}", g.stream().filter(l -> l.size() > 1).map(l -> l.stream().map(h -> h.id().getPath()).toList()).toList()); check("circuito tem 4 receitas", g.stream().anyMatch(l -> l.get(0).id().equals(std) && l.size() == 4)); check("a maioria so tem uma", g.stream().filter(l -> l.size() == 1).count() > 70);
            var r = Variants.find(p.level(), ae).value(); check("grade vira lista: " + r.ingredients().stream().map(i -> i.count() + " " + i.ingredient().getItems()[0].getItem()).toList(), r.ingredients().size() == 3 && r.result().getCount() == 3 && r.energy() == 0);
            p.getInventory().add(new ItemStack(logic(), 6)); p.getInventory().add(new ItemStack(flu(), 3)); p.getInventory().add(new ItemStack(Items.REDSTONE, 20)); p.openMenu(be(p), B); });
        at(12, () -> { s().show(1, std); s().choose(false); org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().getWindow(), 4, 4); }); at(6, () -> mc.getToasts().clear()); shot(1, "a_botao"); at(1, () -> check("botao aparece", s().choices())); at(1, () -> s().choose(true)); at(6, () -> mc.getToasts().clear()); shot(1, "b_lista");
        at(1, () -> { int x = s().getGuiLeft() + s().spot("row")[0], y = s().getGuiTop() + s().spot("row")[1] - 10; var l = Variants.groups(mc.level).stream().filter(q -> q.get(0).id().equals(std)).findFirst().get(); int i = 0; while (!l.get(i).id().equals(ae)) i++; s().mouseClicked(x, y + 31 * i + 10, 0); }); at(6, () -> mc.getToasts().clear()); shot(1, "c_escolhida");
        server(1, p -> { check("servidor guardou a escolha: " + Research.of(p).picks, ae.equals(Research.of(p).picks.get(BuiltInRegistries.ITEM.getKey(circ())))); var t = PlayerData.CODEC.encodeStart(NbtOps.INSTANCE, Research.of(p)).getOrThrow(); check("e salva", PlayerData.CODEC.parse(NbtOps.INSTANCE, t).getOrThrow().picks.equals(Research.of(p).picks)); });
        at(1, () -> { int x = s().getGuiLeft() + s().spot("build")[0], y = s().getGuiTop() + s().spot("build")[1]; s().mouseClicked(x, y, 0); }); server(60, p -> { check("montou 3 com a do AE2: " + have(p, circ()) + " circuitos, " + have(p, logic()) + " processadores, " + have(p, flu()) + " fluix, energia " + be(p).energy.getEnergyStored(), have(p, circ()) == 3 && have(p, logic()) == 4 && have(p, flu()) == 2 && be(p).energy.getEnergyStored() == 200_000); });
        // como peca de outra montagem
        server(1, p -> { for (int k = 0; k < 24; k++) be(p).items.setStackInSlot(k, ItemStack.EMPTY); var big = AssemblyRecipe.all(p.level()).stream().filter(h -> h.value().research().map(q -> Research.unlocked(p, q)).orElse(true) && h.value().station() == 0 && h.value().ingredients().stream().anyMatch(i -> i.ingredient().test(new ItemStack(circ())) && i.count() <= 6)).findFirst().get(); ExoArmors.LOG.info("[DEVTEST] peca: {}", big.id());
            for (var i : big.value().ingredients()) if (!i.ingredient().test(new ItemStack(circ()))) p.getInventory().add(i.ingredient().getItems()[0].copyWithCount(i.count())); int l0 = have(p, logic()); be(p).craft(p, big.id(), 1); check("usa a escolhida como peca: processadores " + l0 + " -> " + have(p, logic()) + ", etapas " + be(p).queue(), !be(p).queue().isEmpty() && have(p, logic()) < l0); });
        server(2, p -> { be(p).cancel(p, 0); Variants.pick(p.level(), Research.of(p), std); check("voltar a padrao apaga a escolha", Research.of(p).picks.isEmpty()); dev.exoarmors.net.Net.syncData(p); }); at(6, () -> s().show(1, ExoArmors.id("assembly/reinforced_plate"))); at(4, () -> mc.getToasts().clear()); at(1, () -> check("item de uma receita so nao mostra o botao", !s().choices())); shot(1, "d_sem_botao");
        server(1, p -> { long a = System.nanoTime(); for (int i = 0; i < 200; i++) Variants.plans(p.level(), Research.of(p)); ExoArmors.LOG.info("[DEVTEST] PERF lista de planos: {} us", (System.nanoTime() - a) / 200_000); });
    }
}
