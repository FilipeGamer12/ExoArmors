package dev.exoarmors.devtest;

import static dev.exoarmors.devtest.DevTest.*;
import dev.exoarmors.*;
import dev.exoarmors.client.screen.BenchScreen;
import dev.exoarmors.compat.CuriosBridge;
import dev.exoarmors.data.*;
import dev.exoarmors.item.DataCollectorItem;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** 160: o Coletor de Dados, com o Curios. 161: quais armaduras de outros mods contam como metal. */
final class DevField {
    private static final BlockPos ORE = new BlockPos(2, -60, 3);
    private static int[] d(ServerPlayer p) { return Research.of(p).data; }
    private static void ore(ServerPlayer p) { p.level().setBlockAndUpdate(ORE, Blocks.IRON_ORE.defaultBlockState()); p.gameMode.destroyBlock(ORE); }
    private static void kill(ServerPlayer p) { var z = EntityType.ZOMBIE.create(p.serverLevel()); z.setPos(2, -60, 4); p.serverLevel().addFreshEntity(z); z.hurt(p.damageSources().playerAttack(p), 1000); }
    private static void craft(ServerPlayer p, Item i) { net.neoforged.neoforge.event.EventHooks.firePlayerCraftingEvent(p, new ItemStack(i), p.getInventory()); }
    private static void bare(ServerPlayer p) { p.getInventory().clearContent(); wear(p, null); CuriosBridge.each(p, s -> s.is(Reg.DATA_COLLECTOR.get()), (s, q) -> q.accept(ItemStack.EMPTY)); Arrays.fill(d(p), 0); }
    private static ItemStack it() { return new ItemStack(Reg.DATA_COLLECTOR.get()); }
    /** Minerio, abate e fabricacao: devolve o que rendeu. */
    private static int all(ServerPlayer p, Item craft) { int a = d(p)[0]; ore(p); kill(p); craft(p, craft); return d(p)[0] - a; }
    private static void curio(ServerPlayer p, String slot, ItemStack s) { top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).get().setEquippedCurio(slot, 0, s); }

    static void run() {
        DevNano.start(); server(5, p -> {
            p.setGameMode(GameType.SURVIVAL); p.getAbilities().invulnerable = true; look(p, .5, -60, 1.5, 0, 20); bare(p);
            check("sem nada: 0", all(p, Items.STICK) == 0); p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS)); check("so armadura de metal: 0", all(p, Items.STICK) == 0);
            bare(p); p.getInventory().setItem(3, it()); check("so o coletor: 0", all(p, Items.STICK) == 0); p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE)); p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET)); check("coletor com couro e diamante: 0", all(p, Items.STICK) == 0);
            p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS)); int n = all(p, Items.STICK); check("barra e botas de ferro: minerio 2, abate 4, fabricacao 1 = " + n, n == 7); check("a fabricacao negada antes nao foi gasta; repetida agora, nao rende", all(p, Items.STICK) == 6);
            p.getInventory().setItem(3, ItemStack.EMPTY); p.getInventory().setItem(20, it()); check("no fundo da mochila nao vale", all(p, Items.LEVER) == 0); p.getInventory().setItem(20, ItemStack.EMPTY); p.setItemInHand(InteractionHand.OFF_HAND, it()); check("na outra mao vale", all(p, Items.LEVER) == 7);
            p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            for (String s : List.of("belt", "charm")) { curio(p, s, it()); check("Curios, espaco " + s, DataCollectorItem.carried(p) && all(p, Items.LEVER) == 6); curio(p, s, ItemStack.EMPTY); } check("tirado do Curios, para", all(p, Items.CHEST) == 0);
            check("tags do Curios", List.of("belt", "charm").stream().allMatch(s -> it().is(net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("curios", s)))));
            // sem armadura exo, com tudo o mais a favor, so entra Mecatronica
            for (String where : List.of("barra", "Curios")) { bare(p); if (where.equals("barra")) p.getInventory().setItem(0, it()); else curio(p, "belt", it()); p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)); p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE)); p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS)); p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
                for (int i = 0; i < 12; i++) { ore(p); p.level().setBlockAndUpdate(ORE, Blocks.STONE.defaultBlockState()); p.gameMode.destroyBlock(ORE); } kill(p); var w = EntityType.IRON_GOLEM.create(p.serverLevel()); w.setPos(2, -60, 4); p.serverLevel().addFreshEntity(w); w.hurt(p.damageSources().playerAttack(p), 1000); craft(p, where.equals("barra") ? Items.LADDER : Items.BUCKET);
                check("sem armadura exo, coletor em " + where + ": " + Arrays.toString(d(p)), d(p)[0] == 24 + 4 + 40 + 1 && d(p)[1] + d(p)[2] + d(p)[3] == 0); }
            // ritmo das armaduras
            for (boolean with : new boolean[]{false, true}) for (SuitType t : List.of(SuitType.MK1, SuitType.MK2, SuitType.MK3, SuitType.MK4)) { bare(p); wear(p, t); if (with) p.getInventory().setItem(0, it()); for (int i = 0; i < 50; i++) Research.add(p, t.tier, 1, "mine"); int k = Math.min(3, t.tier), want = with ? 60 : 50; check(t.key + (with ? " com" : " sem") + " o coletor: 50 pontos viram " + d(p)[k], d(p)[k] == want); }
            bare(p); wear(p, SuitType.MK1); p.getInventory().setItem(0, it()); for (int i = 0; i < 5; i++) kill(p); check("cinco abates com a MK1: 20 viram " + d(p)[1], d(p)[1] == 24 && d(p)[0] == 0); craft(p, Items.FURNACE); check("com a MK1, a fabricacao inedita ainda rende Mecatronica, sem bonus: " + d(p)[0], d(p)[0] == 1);
            // niveis e configuracao
            bare(p); ExoConfig.PRESET.set(ExoConfig.Preset.HARD); for (int i = 0; i < 50; i++) Research.add(p, 1, 1, "mine"); check("dificil: 50 pontos de 1 viram " + d(p)[1], d(p)[1] == 25); ExoConfig.PRESET.set(ExoConfig.Preset.NORMAL);
            bare(p); ExoConfig.COLLECTOR_REQUIRED.set(false); check("exigencia desligada: como antes", all(p, Items.BARREL) == 7); ExoConfig.COLLECTOR_REQUIRED.set(true);
            check("metal: ferro, ouro, malha, netherite e exo", List.of(Items.IRON_HELMET, Items.GOLDEN_BOOTS, Items.CHAINMAIL_LEGGINGS, Items.NETHERITE_CHESTPLATE).stream().allMatch(i -> DataCollectorItem.metal(new ItemStack(i))) && DataCollectorItem.metal(full(SuitType.MK1, ArmorItem.Type.BOOTS)));
            check("nao metal: couro, diamante, tartaruga, elitro, abobora, Comunicador", List.of(Items.LEATHER_BOOTS, Items.DIAMOND_BOOTS, Items.TURTLE_HELMET, Items.ELYTRA, Items.CARVED_PUMPKIN, Reg.COMMUNICATOR.get()).stream().noneMatch(i -> DataCollectorItem.metal(new ItemStack(i))));
            Item N = Items.IRON_NUGGET, C = Items.COPPER_INGOT; var in = CraftingInput.of(3, 3, List.of(new ItemStack(N), new ItemStack(Items.GLASS_PANE), new ItemStack(N), new ItemStack(C), new ItemStack(Items.REDSTONE), new ItemStack(C), new ItemStack(N), new ItemStack(Items.IRON_INGOT), new ItemStack(N)));
            var r = p.level().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, in, p.level()); check("receita na mesa de trabalho", r.isPresent() && r.get().value().assemble(in, p.level().registryAccess()).is(Reg.DATA_COLLECTOR.get()));
            // cenas
            bare(p); p.getInventory().setItem(0, it()); p.getInventory().selected = 0; p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0)); Net.syncData(p);
        });
        server(1, p -> { p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)); Research.of(p).unlocked.add(ExoArmors.id("mk2_optics")); Arrays.fill(d(p), 0); });
        at(4, () -> net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Net.Scan(-1, BENCH))); server(6, p -> { check("escanear sem capacete exo nao rende nada: " + Arrays.toString(d(p)), Arrays.stream(d(p)).sum() == 0); wear(p, SuitType.MK2); });
        at(4, () -> net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Net.Scan(-1, BENCH))); server(6, p -> { check("o mesmo pedido com a MK2 rende Automacao: " + Arrays.toString(d(p)), d(p)[2] > 0 && d(p)[0] == 0); Research.of(p).unlocked.clear(); bare(p); p.getInventory().setItem(0, it()); Net.syncData(p); });
        at(10, () -> { mc.getToasts().clear(); check("sem armadura, o aviso pede metal: " + DataCollectorItem.status(mc.player).getString(), DataCollectorItem.status(mc.player).getContents().toString().contains("data_collector.armor")); }); at(1, () -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND)); shot(8, "a0_mao");
        server(1, p -> { p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE)); p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS)); p.setItemInHand(InteractionHand.OFF_HAND, it()); }); at(8, () -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND)); server(1, p -> ore(p)); at(6, () -> mc.getToasts().clear()); shot(2, "a1_mao_dupla");
        at(1, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT)); shot(10, "a2_frente"); at(1, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK)); shot(5, "a3_costas"); at(1, () -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        at(1, () -> mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player) { @Override public void render(net.minecraft.client.gui.GuiGraphics g, int x, int y, float t) { super.render(g, leftPos + 16, topPos + 150, t); } })); at(8, () -> mc.getToasts().clear()); shot(2, "b0_dica"); at(1, () -> mc.setScreen(null));
        server(1, p -> { bare(p); Net.syncData(p); p.openMenu(bench(p), BENCH); }); at(11, () -> mc.getToasts().clear()); shot(1, "c0_primeira_visita"); server(1, p -> { p.getInventory().setItem(0, it()); d(p)[0] = 40; d(p)[1] = 7; Net.syncData(p); });
        at(3, () -> { if (mc.screen instanceof BenchScreen s) s.mouseClicked((s.width - 380) / 2.0 + 40, (s.height - 226) / 2.0 + 152, 0); }); at(3, () -> { var w = mc.getWindow(); double k = w.getGuiScale(); org.lwjgl.glfw.GLFW.glfwSetCursorPos(w.getWindow(), ((mc.screen.width - 380) / 2.0 + 40) * k, ((mc.screen.height - 226) / 2.0 + 96) * k); }); shot(6, "c1_dica_dados");
        for (int i = 0; i < 2; i++) { int k = i; at(3, () -> { if (mc.screen instanceof BenchScreen s) { s.guide(k == 0 ? "start" : "data"); } else check("bancada", false); }); shot(4, "c1_guia_" + i); }
    }

    static void metals() {
        DevNano.start(); server(5, p -> {
            Map<String, List<String>> yes = new TreeMap<>(), no = new TreeMap<>();
            for (Item i : BuiltInRegistries.ITEM) if (i instanceof ArmorItem a && !(i instanceof dev.exoarmors.item.ExoArmorItem) && a.getEquipmentSlot().isArmor() && a.getEquipmentSlot() != EquipmentSlot.BODY) { var id = BuiltInRegistries.ITEM.getKey(i); (DataCollectorItem.metal(new ItemStack(i)) ? yes : no).computeIfAbsent(id.getNamespace(), k -> new ArrayList<>()).add(id.getPath()); }
            yes.forEach((k, v) -> ExoArmors.LOG.info("[DEVTEST] PASS metal {}: {}", k, v)); no.forEach((k, v) -> ExoArmors.LOG.info("[DEVTEST] PASS nao metal {}: {}", k, v));
            check("papelao nao e metal, MekaSuit e", no.getOrDefault("create", List.of()).size() == 4 && yes.getOrDefault("mekanism", List.of()).containsAll(List.of("mekasuit_helmet", "mekasuit_boots")) && yes.getOrDefault("create", List.of()).size() == 6);
            for (Item i : BuiltInRegistries.ITEM) { var q = Equipable.get(new ItemStack(i)); if (q != null && q.getEquipmentSlot().isArmor() && !(i instanceof ArmorItem) && !BuiltInRegistries.ITEM.getKey(i).getNamespace().equals("minecraft")) ExoArmors.LOG.info("[DEVTEST] PASS veste mas nao e armadura: {}", BuiltInRegistries.ITEM.getKey(i)); }
            check("sem o Curios, a barra funciona", Research.of(p) != null && !DataCollectorItem.carried(p)); p.getInventory().setItem(8, it()); check("ultimo espaco da barra", DataCollectorItem.carried(p));
        });
    }
    private DevField() {}
}
