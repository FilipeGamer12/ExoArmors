package dev.exoarmors.devtest;

import static dev.exoarmors.devtest.DevTest.*;
import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.data.*;
import dev.exoarmors.item.*;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;

/** Provas do que interessa a quem monta modpacks. */
final class DevPack {
    private static ResourceLocation id(String s) { return ExoArmors.id(s); }
    private static boolean near(double a, double b) { return Math.abs(a - b) < 1e-6; }

    /** Niveis de equilibrio e armaduras desligadas. */
    static void balance() {
        var mk2 = ExoConfig.of(SuitType.MK2); var mk4 = ExoConfig.of(SuitType.MK4);
        server(5, p -> {
            double use = ExoConfig.get(mk2.energyUse), dmg = ExoConfig.get(mk2.primaryDamage), cut = ExoConfig.get(mk4.reduction), lim = ExoConfig.get(ExoConfig.SHIELD_LIMIT), data = ExoConfig.get(ExoConfig.DATA_MULTIPLIER); int hover = ExoConfig.get(mk2.hoverCost), bays = ExoConfig.get(ExoConfig.DOCK_RATE);
            ExoConfig.PRESET.set(ExoConfig.Preset.EASY); check("facil: gasto pela metade, dano +25%, dados em dobro", near(ExoConfig.get(mk2.energyUse), use / 2) && ExoConfig.get(mk2.hoverCost) == hover / 2 && near(ExoConfig.get(mk2.primaryDamage), dmg * 1.25) && near(ExoConfig.get(ExoConfig.DATA_MULTIPLIER), data * 2) && near(ExoConfig.get(mk4.reduction), cut));
            ExoConfig.PRESET.set(ExoConfig.Preset.HARD); check("dificil: gasto em dobro, dano -30%, reducao -20%, escudo pela metade", near(ExoConfig.get(mk2.energyUse), use * 2) && ExoConfig.get(mk2.hoverCost) == hover * 2 && near(ExoConfig.get(mk2.primaryDamage), dmg * .7) && near(ExoConfig.get(mk4.reduction), cut * .8) && near(ExoConfig.get(ExoConfig.SHIELD_LIMIT), lim * .5) && near(ExoConfig.get(ExoConfig.DATA_MULTIPLIER), data * .5));
            check("o que nao e equilibrio fica igual", ExoConfig.get(ExoConfig.DOCK_RATE) == bays); wear(p, SuitType.MK2); long a = Suit.energy(p); Suit.use(p, 100); long hard = a - Suit.energy(p); ExoConfig.PRESET.set(ExoConfig.Preset.EASY); a = Suit.energy(p); Suit.use(p, 100); long easy = a - Suit.energy(p); check("na armadura: 100 FE custam " + hard + " no dificil e " + easy + " no facil", hard == easy * 4 && easy > 0);
            ExoConfig.PRESET.set(ExoConfig.Preset.NORMAL); check("normal: valores do arquivo", near(ExoConfig.get(mk2.energyUse), use) && near(ExoConfig.get(mk4.reduction), cut)); wear(p, null);
        });
        server(5, p -> { // a MK1 desligada
            Research.of(p).unlocked.clear(); int all = AssemblyRecipe.all(p.level()).size(), nodes = Research.tree(p.registryAccess()).size(); ExoConfig.of(SuitType.MK1).enabled.set(false); var tree = Research.tree(p.registryAccess()); var ion = tree.get(id("ion_theory"));
            check("sem a MK1: " + AssemblyRecipe.all(p.level()).size() + " de " + all + " montagens e " + tree.size() + " de " + nodes + " projetos", AssemblyRecipe.all(p.level()).size() == all - 4 && tree.size() == nodes - 1 && !tree.containsKey(id("mk1_frame")));
            check("os filhos ligam no avo: " + tree.get(id("mk1_piston")).parents(), tree.get(id("mk1_piston")).parents().equals(List.of(id("foundations")))); check("dados da MK1 viram dados de campo: " + ion.cost(), ion.cost().size() == 1 && ion.cost().get(0).tier() == 0 && ion.cost().get(0).amount() == 90);
            check("nenhum projeto preso", reach(tree) == tree.size()); wear(p, SuitType.MK1);
        });
        server(30, p -> { check("quem ja vestia a perde do corpo, nao do inventario", !Suit.wearing(p) && Arrays.stream(new int[]{0}).allMatch(i -> p.getInventory().items.stream().filter(s -> Suit.type(s) == SuitType.MK1).count() == 4)); p.getInventory().clearContent(); ExoConfig.of(SuitType.MK1).enabled.set(true); });
        server(5, p -> { // MK2, MK2.5 e MK3 desligadas: a MK4 continua ao alcance
            for (SuitType t : List.of(SuitType.MK2, SuitType.MK25, SuitType.MK3)) ExoConfig.of(t).enabled.set(false); var tree = Research.tree(p.registryAccess()); check("so MK1 e MK4: " + tree.size() + " projetos, todos alcancaveis", reach(tree) == tree.size() && tree.containsKey(id("mk4_frame"))); check("nenhum custo em dados que ninguem junta", tree.values().stream().allMatch(n -> n.cost().stream().allMatch(c -> c.tier() <= 1)));
            check("a receita da MK2 sumiu", AssemblyRecipe.all(p.level()).stream().noneMatch(h -> SuitType.of(h.value().result()) == SuitType.MK2 || h.value().result().is(Reg.SUITCASE.get()))); Research.of(p).unlocked.add(id("ion_theory")); check("projeto retirado conta como feito quando os de antes foram", Research.opened(p.registryAccess(), Research.of(p).unlocked, id("mk2_frame")) && !Research.opened(p.registryAccess(), Set.of(), id("mk2_frame")));
            p.getInventory().clearContent(); p.getInventory().add(SuitcaseItem.charged()); check("a maleta nao abre", !CaseServer.deploy(p, CaseServer.GROUND) && !CaseServer.ready(p)); set(p, DOCK, "exoarmors:suit_dock"); });
        server(5, p -> { var d = dock(p, DOCK); d.energy.set(1_000_000); store(p, DOCK, 0, SuitType.MK2); look(p, DOCK.getX() + .5, DOCK.getY() + .4, DOCK.getZ() + .5, 0, 0); });
        server(5, p -> { dock(p, DOCK).start(p); check("a doca nao veste armadura desligada", dock(p, DOCK).mode == 0 && dock(p, DOCK).pieces(0) == 4); for (SuitType t : SuitType.values()) ExoConfig.of(t).enabled.set(true); dock(p, DOCK).start(p); check("ligada de novo, veste", dock(p, DOCK).mode == DockBlockEntity.DRESS); check("arvore inteira de volta: " + Research.tree(p.registryAccess()).size(), Research.tree(p.registryAccess()).containsKey(id("mk1_frame"))); });
    }
    /** Quantos projetos da para concluir, um depois do outro. */
    private static int reach(Map<ResourceLocation, ResearchNode> tree) { Set<ResourceLocation> done = new HashSet<>(); for (boolean more = true; more; ) { more = false; for (var e : tree.entrySet()) if (!done.contains(e.getKey()) && done.containsAll(e.getValue().parents())) more = done.add(e.getKey()); } return done.size(); }

    /** O que se ve do mod nas telas do jogo: lista de mods e configuracao. */
    static void screens() {
        String[] toml = {null};
        at(5, () -> { try { toml[0] = java.nio.file.Files.readString(mc.getSingleplayerServer().getWorldPath(new net.minecraft.world.level.storage.LevelResource("serverconfig")).resolve("exoarmors-server.toml")); } catch (Exception e) { try { toml[0] = java.nio.file.Files.readString(mc.gameDirectory.toPath().resolve("config/exoarmors-server.toml")); } catch (Exception x) { toml[0] = ""; } }
            check("arquivo da configuracao em ingles, " + toml[0].length() + " letras", toml[0].contains("Damage added to punches") && toml[0].contains("preset = \"NORMAL\"") && !toml[0].contains("armadura") && !toml[0].contains("Dano "));
            var info = net.neoforged.fml.ModList.get().getModContainerById("exoarmors").get().getModInfo(); check("ficha do mod: " + info.getDescription(), info.getDescription().startsWith("Powered armor") && info.getLogoFile().isPresent() && info.getConfig().getConfigElement("authors").isPresent() && info.getConfig().getConfigElement("displayURL").isPresent());
            try { check("logo dentro do jar", ExoArmors.class.getResource("/" + info.getLogoFile().get()) != null); } catch (Exception e) { check("logo", false); }
            mc.setScreen(new net.neoforged.neoforge.client.gui.ModListScreen(mc.screen)); });
        at(20, () -> { var s = mc.screen; try { for (var f : s.getClass().getDeclaredFields()) { f.setAccessible(true); if (f.get(s) instanceof net.neoforged.neoforge.client.gui.widget.ModListWidget w) for (var e : w.children()) if (e.getInfo().getModId().equals("exoarmors")) { w.setSelected(e); var m = s.getClass().getDeclaredMethod("setSelected", e.getClass()); m.setAccessible(true); m.invoke(s, e); } } } catch (Exception x) { check("tela: " + x, false); } });
        shot(20, "lista_de_mods");
        at(5, () -> mc.setScreen(new net.neoforged.neoforge.client.gui.ConfigurationScreen(net.neoforged.fml.ModList.get().getModContainerById("exoarmors").get(), null))); shot(20, "configuracao");
    }
    /** Receitas no EMI: a categoria da bancada, com e sem o JEI ao lado. */
    static void emi() {
        at(60, () -> { try { Emi.verify(); Emi.open(); } catch (Throwable x) { ExoArmors.LOG.error("[DEVTEST] FAIL emi", x); } }); shot(20, "emi_montagem"); at(5, () -> Emi.uses()); shot(20, "emi_celula"); at(5, () -> Emi.info()); shot(20, "emi_info");
    }
    private static final class Emi {
        static void verify() {
            var m = dev.emi.emi.api.EmiApi.getRecipeManager(); var c = m.getCategories().stream().filter(q -> q.getId().equals(id("assembly"))).toList(); check("uma categoria da bancada no EMI: " + c.size(), c.size() == 1); if (c.isEmpty()) return;
            var l = m.getRecipes(c.get(0)); check(l.size() + " montagens de " + AssemblyRecipe.all(mc.level).size(), l.size() == AssemblyRecipe.all(mc.level).size()); check("nenhuma com ingrediente vazio " + l.stream().filter(r -> r.getInputs().stream().anyMatch(dev.emi.emi.api.stack.EmiIngredient::isEmpty)).map(r -> r.getId().getPath()).toList(), l.stream().allMatch(r -> r.getInputs().stream().noneMatch(dev.emi.emi.api.stack.EmiIngredient::isEmpty)));
            check("paginas de explicacao: " + m.getRecipes(dev.emi.emi.api.recipe.VanillaEmiRecipeCategories.INFO).stream().filter(r -> r.getId() != null && r.getId().getNamespace().equals("exoarmors")).count(), m.getRecipes(dev.emi.emi.api.recipe.VanillaEmiRecipeCategories.INFO).stream().filter(r -> r.getId() != null && r.getId().getNamespace().equals("exoarmors")).count() > 40);
        }
        static void open() { dev.emi.emi.api.EmiApi.displayRecipes(dev.emi.emi.api.stack.EmiStack.of(Reg.SUITS.get(SuitType.MK2).get(ArmorItem.Type.CHESTPLATE).get())); }
        static void uses() { dev.emi.emi.api.EmiApi.displayRecipes(dev.emi.emi.api.stack.EmiStack.of(Reg.ION_CELL.get())); }
        static void info() { dev.emi.emi.api.EmiApi.displayUses(dev.emi.emi.api.stack.EmiStack.of(Reg.SUITCASE.get())); }
    }
    private static net.minecraft.world.entity.monster.Husk foe; private static float life;
    private static void foe(net.minecraft.server.level.ServerPlayer p, double d) {
        if (foe != null) foe.discard(); foe = EntityType.HUSK.create(p.serverLevel()); var at = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(d)); foe.moveTo(at.x, at.y, at.z, p.getYRot() + 180, 0); foe.setNoAi(true); foe.setPersistenceRequired(); foe.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400); foe.setHealth(400); p.serverLevel().addFreshEntity(foe); life = 400;
    }
    private static void hit() { net.minecraft.client.KeyMapping.click(mc.options.keyAttack.getKey()); }
    /** Golpes com a armadura, com ou sem o Better Combat: dano, manopla em primeira pessoa e corpo em terceira. */
    static void combat() {
        boolean bc = net.neoforged.fml.ModList.get().isLoaded("bettercombat"); at(1, () -> ExoArmors.LOG.info("[DEVTEST] PASS better combat presente: " + bc)); float[] bare = {0};
        server(5, p -> { p.serverLevel().setDayTime(6000); p.getInventory().clearContent(); wear(p, null); look(p, 20.5, -60, 20.5, 0, 12); p.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD)); p.getInventory().selected = 0; }); at(3, () -> { mc.player.getInventory().selected = 0; mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); }); server(3, p -> foe(p, 1.8));
        at(30, DevPack::hit); server(25, p -> { bare[0] = life - foe.getHealth(); check("espada sem armadura: " + bare[0], bare[0] > 0); wear(p, SuitType.MK2); foe(p, 1.8); });
        at(40, DevPack::hit); for (int i = 0; i < 6; i++) shot(i == 0 ? 1 : 2, "bc_1a_" + i); server(16, p -> { float d = life - foe.getHealth(); check("espada com a MK2: " + d + ", mais que sem ela", d > bare[0] + 1); foe(p, 1.8); });
        at(5, () -> { mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); }); at(25, DevPack::hit); for (int i = 0; i < 6; i++) shot(i == 0 ? 1 : 2, "bc_3a_" + i);
        server(16, p -> { check("e em terceira pessoa: " + (life - foe.getHealth()), life - foe.getHealth() > bare[0] + 1); p.getInventory().setItem(0, ItemStack.EMPTY); foe(p, 1.8); }); at(5, () -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        at(25, DevPack::hit); for (int i = 0; i < 4; i++) shot(i == 0 ? 1 : 2, "bc_punho_" + i); server(12, p -> { float d = life - foe.getHealth(); check("soco com a MK2: " + d, d > 6); wear(p, SuitType.MK4); foe(p, 1.8); });
        at(30, DevPack::hit); for (int i = 0; i < 3; i++) shot(i == 0 ? 1 : 2, "bc_mk4_" + i); server(12, p -> { float d = life - foe.getHealth(); check("golpe com a MK4, item na mao " + p.getMainHandItem() + ": " + d, d > 20); p.getInventory().clearContent(); wear(p, SuitType.MK3); p.getInventory().setItem(0, new ItemStack(Items.NETHERITE_AXE)); p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.IRON_SWORD)); foe(p, 1.8); });
        at(30, DevPack::hit); for (int i = 0; i < 5; i++) shot(i == 0 ? 1 : 3, "bc_mk3_" + i); server(20, p -> { float d = life - foe.getHealth(); check("machado e espada com a MK3: " + d, d > 12); });
    }
    // ------------------------------------------------------------------ 140: os arquivos de pack-exemplo, com KubeJS e FTB Quests
    private static Object quests() throws Exception { return Class.forName("dev.ftb.mods.ftbquests.quest.ServerQuestFile").getField("INSTANCE").get(null); }
    private static Object done(net.minecraft.server.level.ServerPlayer p, String id) throws Exception { Object f = quests(); Object q = f.getClass().getMethod("get", long.class).invoke(f, Long.parseUnsignedLong(id, 16)); Object d = f.getClass().getMethod("getOrCreateTeamData", net.minecraft.world.entity.Entity.class).invoke(f, p); return q == null ? "sem missao" : q.getClass().getMethod("isCompletedRaw", d.getClass()).invoke(q, d); }
    static void pack() {
        server(10, p -> {
            var all = AssemblyRecipe.all(p.level()); var by = new HashMap<String, AssemblyRecipe>(); for (var h : all) by.put(h.id().toString(), h.value()); AssemblyRecipe core = by.get("exoarmors:assembly/nano_core");
            check("nucleo da MK4 trocado: " + (core == null ? null : core.ingredients().stream().map(i -> i.count() + "x " + Arrays.toString(Arrays.stream(i.ingredient().getItems()).limit(2).map(q -> q.getItem().toString()).toArray())).toList() + " energia " + core.energy() + " estacao " + core.station() + " pesquisa " + core.research()), core != null && core.ingredients().stream().anyMatch(i -> i.ingredient().test(new ItemStack(Items.HEAVY_CORE)) && i.count() == 4) && core.station() == 2 && core.energy() == 1_000_000 && core.research().isPresent());
            check("modulo retirado", !by.containsKey("exoarmors:assembly/module_space_shift")); check("receita nova: " + by.entrySet().stream().filter(e -> e.getValue().result().is(Items.ENDER_PEARL)).map(e -> e.getKey() + " " + e.getValue().result() + " " + e.getValue().time()).toList(), by.values().stream().anyMatch(r -> r.result().is(Items.ENDER_PEARL) && r.result().getCount() == 4 && r.energy() == 20_000 && r.time() == 100 && r.research().isEmpty()));
            long echo = by.values().stream().filter(r -> r.ingredients().stream().anyMatch(i -> i.ingredient().test(new ItemStack(Items.ECHO_SHARD)))).count(), ame = by.values().stream().filter(r -> r.ingredients().stream().anyMatch(i -> i.ingredient().test(new ItemStack(Items.AMETHYST_SHARD)))).count(); check("troca de ingrediente: ainda com eco " + echo + ", com ametista " + ame + ", de " + all.size() + " montagens", ame > 0);
            var node = Research.tree(p.registryAccess()).get(ExoArmors.id("mk4_frame")); check("pesquisa da MK4 trocada: " + node.items().stream().map(i -> i.count() + "x " + i.ingredient().getItems()[0].getItem()).toList() + " dados " + node.cost(), node.items().stream().anyMatch(i -> i.ingredient().test(new ItemStack(Items.DRAGON_EGG))) && node.cost().get(0).amount() == 600);
            try { Object f = quests(), c = f.getClass().getMethod("get", long.class).invoke(f, Long.parseUnsignedLong("0E0A45E11CC9E4F3", 16)); check("capitulo do FTB Quests lido, nome: " + (c == null ? null : c.getClass().getMethod("getRawTitle").invoke(c)), c != null && "ExoArmors".equals(c.getClass().getMethod("getRawTitle").invoke(c))); check("missao MK1 antes: " + done(p, "0E0A626892BCE51D"), Boolean.FALSE.equals(done(p, "0E0A626892BCE51D"))); } catch (Exception x) { ExoArmors.LOG.error("[DEVTEST] FAIL quests", x); } Awards.give(p, "root"); Awards.give(p, "mk1"); Awards.give(p, "rack");
        });
        server(60, p -> { check("premio do KubeJS ao vestir a MK1", p.getInventory().countItem(Items.COOKED_BEEF) == 8); try { check("missao MK1 depois: " + done(p, "0E0A626892BCE51D"), Boolean.TRUE.equals(done(p, "0E0A626892BCE51D"))); } catch (Exception x) { ExoArmors.LOG.error("[DEVTEST] FAIL quests", x); } });
        at(5, () -> { try { Class.forName("dev.ftb.mods.ftbquests.client.ClientQuestFile").getMethod("openGui").invoke(null); } catch (Exception x) { ExoArmors.LOG.error("[DEVTEST] FAIL tela", x); } }); shot(170, "missoes");
    }
    // ------------------------------------------------------------------ 141: configuracao curta, so com o que o pack muda
    static void file() {
        server(10, p -> { check("nivel " + ExoConfig.PRESET.get() + ", MK4 ligada " + SuitType.MK4.enabled() + ", MK3 " + SuitType.MK3.enabled() + ", superficie " + ExoConfig.get(ExoConfig.CALL_SURFACE) + ", Godus " + ExoConfig.get(SuitModule.GODUS.config().enabled) + ", bateria " + ExoConfig.get(SuitModule.BATTERY.config().enabled), ExoConfig.PRESET.get() == ExoConfig.Preset.HARD && !SuitType.MK4.enabled() && SuitType.MK3.enabled() && !ExoConfig.get(ExoConfig.CALL_SURFACE) && !ExoConfig.get(SuitModule.GODUS.config().enabled) && ExoConfig.get(SuitModule.BATTERY.config().enabled));
            try { var l = java.nio.file.Files.readAllLines(net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get().resolve("exoarmors-server.toml")); check("o jogo completou o arquivo: " + l.size() + " linhas, " + l.stream().filter(q -> q.contains("=")).count() + " opcoes", l.size() > 500 && l.stream().anyMatch(q -> q.contains("preset = \"HARD\""))); } catch (Exception x) { ExoArmors.LOG.error("[DEVTEST] FAIL arquivo", x); } });
    }
    private DevPack() {}
}
