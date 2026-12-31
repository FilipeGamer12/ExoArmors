package dev.exoarmors.devtest;

import static dev.exoarmors.devtest.DevTest.*;

import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.client.screen.BenchScreen;
import dev.exoarmors.data.*;
import dev.exoarmors.net.Net;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;

/** 210: demonstracao ao vivo do AE2 e do Refined Storage, narrada no chat; Shift duas vezes passa ao proximo exemplo. 211: a mesma, sozinha, para conferir. */
final class DevShow {
    private static final boolean AUTO = !PART.equals("210"); private static final int FROM = switch (PART) { case "212" -> 3; case "213" -> 5; default -> 0; }, TO = switch (PART) { case "211" -> 3; case "212" -> 5; default -> 7; };
    private static final BlockPos A = new BlockPos(0, -60, 6), R = new BlockPos(24, -60, 6), DOCK2 = new BlockPos(-6, -60, 9);
    private record Step(int gap, BooleanSupplier until, int limit, Runnable run) {}
    private record Scene(String name, Runnable script) {}
    private static final ArrayDeque<Step> LINE = new ArrayDeque<>(); private static final List<Scene> SCENES = new ArrayList<>(); private static int next, wait, since, age; private static boolean ready, booted; private static long tap; private static volatile long num;

    // ------------------------------------------------------------------ ferramentas
    private static void then(int gap, Runnable r) { LINE.add(new Step(gap, null, 0, r)); }
    private static void when(BooleanSupplier c, int limit, Runnable r) { LINE.add(new Step(0, c, limit, r)); }
    private static void srv(Consumer<ServerPlayer> c) { mc.getSingleplayerServer().execute(() -> { try { c.accept(sp()); } catch (Throwable e) { ExoArmors.LOG.error("[DEVTEST] FAIL demonstracao", e); } }); }
    private static void onServer(int gap, Consumer<ServerPlayer> c) { then(gap, () -> srv(c)); }
    /** Fala no chat e da tempo de ler. */
    private static void say(String s) { say(() -> s); LINE.add(new Step(Math.max(50, 24 + (int) (s.length() * 1.15)), null, 0, () -> {})); }
    private static void say(Supplier<String> s) { then(0, () -> { String t = s.get(); ExoArmors.LOG.info("[DEVTEST] fala: {}", t); srv(p -> p.sendSystemMessage(Component.literal("<Claude> ").withColor(0x46D6C4).append(Component.literal(t).withColor(0xFFFFFF)))); }); }
    private static void view(double x, double y, double z, float yaw, float pitch) { onServer(4, p -> { p.getAbilities().mayfly = p.getAbilities().flying = p.getAbilities().invulnerable = true; p.onUpdateAbilities(); look(p, x, y, z, yaw, pitch); }); }
    private static BenchBlockEntity at(ServerPlayer p, BlockPos b) { return (BenchBlockEntity) p.level().getBlockEntity(b); }
    private static BenchScreen s() { return mc.screen instanceof BenchScreen b ? b : null; }
    private static void open(BlockPos b, String recipe) { onServer(2, p -> p.openMenu(at(p, b), b)); then(14, () -> { if (s() != null) { s().show(1, ExoArmors.id("assembly/" + recipe)); org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().getWindow(), (s().getGuiLeft() + s().spot("")[0]) * mc.getWindow().getGuiScale(), (s().getGuiTop() + s().spot("")[1]) * mc.getWindow().getGuiScale()); } }); }
    private static void shut() { then(2, () -> { if (mc.player.containerMenu != mc.player.inventoryMenu) mc.player.closeContainer(); }); }
    /** Leva o ponteiro ate um ponto da janela e clica nele. */
    private static void press(String spot, int dy) { double[] from = new double[2]; for (int i = 0; i <= 12; i++) { int k = i; then(1, () -> { if (s() == null) return; int x = s().spot(spot)[0], y = s().spot(spot)[1] + dy; double g = mc.getWindow().getGuiScale(), tx = (s().getGuiLeft() + x) * g, ty = (s().getGuiTop() + y) * g; if (k == 0) { from[0] = mc.mouseHandler.xpos(); from[1] = mc.mouseHandler.ypos(); } double u = k / 12., e = u * u * (3 - 2 * u); org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().getWindow(), from[0] + (tx - from[0]) * e, from[1] + (ty - from[1]) * e); }); } then(10, () -> { if (s() != null) s().mouseClicked(s().getGuiLeft() + s().spot(spot)[0], s().getGuiTop() + s().spot(spot)[1] + dy, 0); }); }
    private static void build() { press("build", 0); }
    private static void idle(BlockPos b, int limit) { await(p -> at(p, b).queue().isEmpty(), limit); }
    /** Espera algo acontecer no servidor. A resposta de uma espera anterior nao vale para esta. */
    private static void await(Predicate<ServerPlayer> c, int limit) { int[] me = {0}; then(12, () -> me[0] = ++turn); LINE.add(new Step(0, () -> { srv(p -> { if (c.test(p)) seen = me[0]; }); return seen == me[0]; }, limit, () -> {})); } private static int turn; private static volatile int seen;
    private static void photo(String n) { then(1, () -> { if (AUTO) net.minecraft.client.Screenshot.grab(mc.gameDirectory, n + ".png", mc.getMainRenderTarget(), c -> {}); }); }
    private static void test(String n, Predicate<ServerPlayer> ok) { onServer(0, p -> check(n, ok.test(p))); }
    private static Item item(String id) { return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)); }
    private static int out(ServerPlayer p, BlockPos b, Item i) { int n = 0; for (int k = 18; k < 24; k++) if (at(p, b).items.getStackInSlot(k).is(i)) n += at(p, b).items.getStackInSlot(k).getCount(); return n; }
    private static void put(ServerPlayer p, BlockPos b, String id, Direction face) {
        Block k = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)); var s = k.defaultBlockState(); if (k == Blocks.AIR) { check("existe " + id, false); return; }
        if (face != null) for (var q : s.getProperties()) for (var v : q.getPossibleValues()) if (v instanceof net.minecraft.util.StringRepresentable r && r.getSerializedName().equals(face.getSerializedName())) s = with(s, q, v); p.level().setBlockAndUpdate(b, s); k.setPlacedBy(p.level(), b, s, p, new ItemStack(k));
    }
    @SuppressWarnings({"unchecked", "rawtypes"}) private static net.minecraft.world.level.block.state.BlockState with(net.minecraft.world.level.block.state.BlockState s, net.minecraft.world.level.block.state.properties.Property q, Object v) { return (net.minecraft.world.level.block.state.BlockState) s.setValue(q, (Comparable) v); }

    // ------------------------------------------------------------------ motor
    static void run() {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> { if (mc.player != null && mc.getSingleplayerServer() != null) tick(); });
        NeoForge.EVENT_BUS.addListener((InputEvent.Key e) -> { if (e.getAction() != 1 || e.getKey() != 340 && e.getKey() != 344 || mc.screen != null) return; long n = System.nanoTime(); if (n - tap < 450_000_000L) { tap = 0; go(); } else tap = n; });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Render.Post e) -> { if (!(e.getScreen() instanceof BenchScreen)) return; var g = e.getGuiGraphics(); g.pose().pushPose(); g.pose().translate(e.getScreen().width / 2 - 165, 58 - (e.getScreen().height - 40), 600); mc.gui.getChat().render(g, mc.gui.getGuiTicks(), 0, 0, false); g.pose().popPose(); }); // o chat por cima da tela da bancada
        NeoForge.EVENT_BUS.addListener((RenderGuiLayerEvent.Pre e) -> { if (mc.screen instanceof BenchScreen && e.getName().equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CHAT)) e.setCanceled(true); });
        scenes(); next = FROM;
    }
    private static void go() { if (!ready || !LINE.isEmpty()) return; if (next >= SCENES.size()) next = 0; SCENES.get(next++).script.run(); ready = false;
        say(() -> next < SCENES.size() ? "Shift duas vezes para o próximo exemplo (" + (next + 1) + " de " + SCENES.size() + "): " + SCENES.get(next).name + "." : "Esses eram os exemplos! Pode mexer em tudo à vontade: a rede ME tem um terminal e a do RS tem um painel. Shift duas vezes recomeça."); then(1, () -> ready = true); }
    private static void tick() {
        age++; mc.options.pauseOnLostFocus = false; if (age == 30) boot(); if (AUTO && ready && LINE.isEmpty() && age % 20 == 0) { if (next < TO) go(); else { ExoArmors.LOG.info("[DEVTEST] FIM"); mc.stop(); return; } }
        for (int guard = 0; guard < 8 && !LINE.isEmpty(); guard++) { Step s = LINE.peek(); if (s.until != null) { if (!s.until.getAsBoolean() && ++since < s.limit) return; if (since >= s.limit) ExoArmors.LOG.info("[DEVTEST] FAIL passou do limite de espera"); } else if (wait++ < (AUTO ? Math.min(s.gap, 30) : s.gap)) return; LINE.poll(); wait = since = 0; s.run.run(); }
    }
    private static void boot() {
        if (!AUTO) mc.getWindow().setWindowed(1600, 900); mc.options.guiScale().set(2); mc.resizeDisplay(); mc.options.gamma().set(.6); mc.options.chatHeightUnfocused().set(.24);
        srv(p -> { var l = p.serverLevel(); p.server.setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true); l.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, p.server); l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, p.server); l.getGameRules().getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, p.server); l.setDayTime(5000); p.setGameMode(GameType.SURVIVAL);
            Research.of(p).unlocked.addAll(p.registryAccess().registryOrThrow(ResearchNode.KEY).keySet()); Net.syncData(p); for (BlockPos b : BlockPos.betweenClosed(-12, -61, -2, 34, -61, 14)) l.setBlock(b, Blocks.SMOOTH_STONE.defaultBlockState(), 2);
            Ae.build(p); Rs.build(p); for (BlockPos b : List.of(A, R)) at(p, b).energy.set(200_000); });
        view(1.5, -57.6, -.5, 0, 22); onServer(60, p -> { Ae.start(p); Rs.start(p); for (BlockPos b : List.of(A, R)) { p.openMenu(at(p, b), b); p.closeContainer(); } }); then(20, () -> mc.getToasts().clear()); photo("0_inicio");
        say(() -> "Tudo pronto. À sua frente está uma rede do AE2; à esquerda, mais longe, uma do Refined Storage."); then(90, () -> {}); say(() -> "São " + SCENES.size() + " exemplos. Aperte Shift duas vezes para começar: " + SCENES.get(0).name + "."); then(2, () -> ready = true);
    }
    private static void clear(ServerPlayer p, BlockPos b) { for (int i = 0; i < 24; i++) at(p, b).items.setStackInSlot(i, ItemStack.EMPTY); at(p, b).energy.set(200_000); p.getInventory().clearContent(); }

    // ------------------------------------------------------------------ exemplos
    private static void scenes() {
        SCENES.add(new Scene("a bancada usa o estoque da rede ME", () -> {
            onServer(0, p -> { clear(p, A); Ae.stock(p); Research.of(p).picks.clear(); Net.syncData(p); }); view(-.4, -58.6, 2.2, 0, 24);
            say("AE2, exemplo 1. Da esquerda para a direita: terminal, drive, provedor de padrões, a Bancada Exo e a Interface ME encostada nela."); say("Basta a Interface encostar. A bancada passa a enxergar tudo o que está na rede, sem cabo do meu mod e sem mover item nenhum."); onServer(0, p -> num = Ae.count(p, Items.IRON_INGOT)); then(4, () -> {}); say(() -> "Seu inventário está vazio. Na rede há " + num + " ferros."); then(70, () -> {});
            open(A, "reinforced_plate"); say("Olhe os números embaixo da peça: ferro e carvão já aparecem, contados direto da rede."); photo("1_estoque"); build(); idle(A, 400); shut(); test("montou placas com a rede", p -> out(p, A, Reg.REINFORCED_PLATE.get()) >= 2 && Ae.count(p, Items.IRON_INGOT) <= 61);
            onServer(0, p -> num = Ae.count(p, Items.IRON_INGOT)); then(4, () -> {}); say(() -> "Pronto: 2 Placas Reforçadas na saída da bancada, e a rede ficou com " + num + " ferros. Ela tirou só o que usou."); then(70, () -> {}); }));
        SCENES.add(new Scene("escolher uma receita alternativa do AE2", () -> {
            onServer(0, p -> { clear(p, A); Ae.stock(p); }); view(-.4, -58.6, 2.2, 0, 24); say("Exemplo 2: o botão novo. O Circuito Valvulado tem uma receita do mod e outras que usam peças do AE2 e do Refined Storage."); say("Antes, as alternativas só saíam na bancada de trabalho. Agora o botão no canto da prévia abre a lista.");
            open(A, "control_circuit"); say("Repare no botão Receita, no alto à direita."); press("pick", 0); photo("2_lista"); say("Cada linha é uma receita. O traço verde embaixo do ingrediente diz que há o bastante. Vou escolher a do AE2."); press("row", 31); photo("2_escolhida"); build(); idle(A, 400); shut(); test("circuitos pela receita do AE2", p -> out(p, A, Reg.CIRCUIT.get()) == 3);
            say("Saíram 3 circuitos em vez de 1, com processadores e fluix tirados da rede. A escolha fica salva e vale também quando o circuito é peça de outra montagem."); }));
        SCENES.add(new Scene("a bancada encomenda o que falta à rede ME", () -> {
            onServer(0, p -> { clear(p, A); Ae.stock(p); }); view(1.6, -58.2, 1.4, 0, 26); say("Exemplo 3: as Botas MK1 pedem 2 pistões, e não há nenhum na rede."); say("Mas a rede sabe fazer pistões: há um padrão no provedor da esquerda, ao lado do Montador Molecular."); open(A, "mk1_boots"); say("Por isso o botão vira Encomendar. O aviso azul conta o que a rede vai fabricar: os 2 pistões e também as 4 placas, que ela sabe fazer."); photo("3_encomendar"); build(); then(25, () -> {}); photo("3_fila"); shut();
            say("O pedido fica na fila da bancada, esperando. A rede vai usar a própria bancada para as placas e o Montador Molecular, à esquerda, para os pistões."); idle(A, 1500); photo("3_fim"); test("botas prontas", p -> out(p, A, Reg.SUITS.get(SuitType.MK1).get(ArmorItem.Type.BOOTS).get()) == 1); say("Botas prontas! Você fez um pedido só, e as peças vieram da rede, cada uma da sua máquina."); }));
        SCENES.add(new Scene("a rede ME encomenda à bancada", () -> {
            onServer(0, p -> { clear(p, A); Ae.stock(p); Ae.take(p, Reg.REINFORCED_PLATE.get(), 999); }); view(1.2, -58.4, 1.8, 0, 26); say("Exemplo 4, o caminho contrário: um provedor de padrões encostado usa a bancada como máquina do auto craft."); say("Vou pedir 8 Placas Reforçadas pela rede, como você faria no terminal."); onServer(0, p -> Ae.ask(p, 8)); onServer(40, Ae::submit); then(30, () -> {}); photo("4_pedido"); say("O provedor entregou ferro e carvão, e a bancada já está montando. Dá para ver na impressora em cima dela.");
            await(p -> Ae.count(p, Reg.REINFORCED_PLATE.get()) >= 8, 1500); test("8 placas na rede", p -> Ae.count(p, Reg.REINFORCED_PLATE.get()) == 8 && out(p, A, Reg.REINFORCED_PLATE.get()) == 0); say("As 8 placas voltaram para a rede ME, sem funil nem importador. A saída da bancada continua vazia."); }));
        SCENES.add(new Scene("o Acoplador: energia para a doca pelo cabo do AE2", () -> {
            onServer(0, p -> { clear(p, A); Ae.uncouple(p); Ae.dock(p).energy.set(0); for (int i = 0; i < 4; i++) Ae.dock(p).items.getStackInSlot(i).set(Reg.ENERGY.get(), 0); Ae.dock(p).sync(); }); view(-3.2, -57.2, 2.4, 14, 32); say("Exemplo 5: a doca, ali atrás, está encostada só num cabo do AE2, sem Cabo Exo. Por isso ela está desligada."); photo("5_antes");
            say("Vou instalar um Acoplador em cada ponta: um no cabo da doca, outro no cabo atrás da bancada."); onServer(0, p -> DevCompat.couple(p, Ae.ENDS, DevTest::check)); await(p -> Ae.dock(p).linked && Ae.stored(p) > 20_000, 600); photo("5_depois"); test("doca ligada pelo cabo do AE2", p -> Ae.dock(p).linked && Ae.stored(p) > 20_000); onServer(0, p -> num = Ae.stored(p)); then(4, () -> {});
            say(() -> "Ligou! A energia da bancada passa pelo cabo do AE2: a doca e a armadura já receberam " + String.format(Locale.GERMANY, "%,d", num) + " FE."); then(90, () -> {}); say("Funciona do mesmo jeito com cabos do Refined Storage e de outros mods. É útil quando a base já está toda cabeada."); }));
        SCENES.add(new Scene("Refined Storage: estoque e encomenda", () -> {
            onServer(0, p -> { clear(p, R); Rs.stock(p); }); view(24.6, -58.2, 1.4, 0, 26); say("Refined Storage, exemplo 6. Da esquerda para a direita: painel, disco, controlador, Autocrafter e a bancada."); say("Aqui nem precisa de interface: qualquer peça ou cabo do RS encostado já dá acesso à rede."); say("Vou montar as mesmas Botas MK1. De novo faltam os pistões, e o Autocrafter tem o padrão deles.");
            open(R, "mk1_boots"); then(50, () -> {}); photo("6_encomendar"); build(); then(25, () -> {}); shut(); idle(R, 1500); photo("6_fim"); test("botas pelo RS", p -> out(p, R, Reg.SUITS.get(SuitType.MK1).get(ArmorItem.Type.BOOTS).get()) == 1); say("Prontas. O Autocrafter fez os pistões por dentro da rede e mandou a bancada fazer as placas."); }));
        SCENES.add(new Scene("Refined Storage: a rede encomenda à bancada", () -> {
            onServer(0, p -> { clear(p, R); Rs.stock(p); Rs.take(p, Reg.REINFORCED_PLATE.get(), 999); }); view(24.6, -58.4, 1.8, 0, 26); say("Exemplo 7: o Autocrafter está virado para a bancada e tem um padrão de processamento de placas."); say("Vou pedir 8 placas à rede."); onServer(0, p -> check("RS aceitou: ", Rs.ask(p, 8))); then(40, () -> {}); photo("7_pedido"); say("Ele entrega os materiais, a bancada monta...");
            await(p -> Rs.count(p, Reg.REINFORCED_PLATE.get()) >= 8, 1500); test("8 placas no RS", p -> Rs.count(p, Reg.REINFORCED_PLATE.get()) == 8); say("...e as 8 placas já estão de volta no disco do RS."); }));
    }
    private static final List<Supplier<ItemStack>> PLATE = List.of(() -> new ItemStack(Items.IRON_INGOT, 3), () -> new ItemStack(Items.COAL, 1));
    @SuppressWarnings("unchecked") private static RecipeHolder<CraftingRecipe> piston(ServerPlayer p) { return (RecipeHolder<CraftingRecipe>) p.server.getRecipeManager().byKey(ResourceLocation.withDefaultNamespace("piston")).orElseThrow(); }
    private static ItemStack[] grid() { Item w = Items.OAK_PLANKS, c = Items.COBBLESTONE; return Arrays.stream(new Item[]{w, w, w, c, Items.IRON_INGOT, c, c, Items.REDSTONE, c}).map(ItemStack::new).toArray(ItemStack[]::new); }
    /** O que cada rede guarda no comeco de cada exemplo. */
    private static Map<Item, Integer> goods() { Map<Item, Integer> m = new LinkedHashMap<>(); m.put(Items.IRON_INGOT, 64); m.put(Items.COAL, 64); m.put(Items.REDSTONE, 64); m.put(Items.COPPER_INGOT, 32); m.put(Items.OAK_PLANKS, 64); m.put(Items.COBBLESTONE, 64); m.put(Items.GOLD_INGOT, 16); m.put(Reg.SERVO.get(), 8); m.put(Reg.CIRCUIT.get(), 8); m.put(Items.PISTON, 0); return m; }

    // ------------------------------------------------------------------ AE2
    private static final class Ae {
        static final BlockPos[] ENDS = {new BlockPos(-1, -60, 7), new BlockPos(-6, -60, 7)}; private static final BlockPos PUSH = A.east(), DRIVE = A.east(3), MORE = A.east(5);
        private static java.util.concurrent.Future<appeng.api.networking.crafting.ICraftingPlan> plan;
        static void part(ServerPlayer p, BlockPos b, Direction d, String id) { appeng.api.parts.PartHelper.setPart(p.serverLevel(), b, d, p, (appeng.api.parts.IPartItem<?>) item(id)); }
        static void build(ServerPlayer p) {
            put(p, A, "exoarmors:exo_bench", Direction.NORTH); put(p, PUSH, "ae2:pattern_provider", null); put(p, A.east(2), "ae2:creative_energy_cell", null); put(p, DRIVE, "ae2:drive", null); put(p, A.east(4), "ae2:1k_crafting_storage", null); put(p, MORE, "ae2:pattern_provider", null); put(p, A.east(6), "ae2:molecular_assembler", null); put(p, A.west(2), "ae2:interface", null);
            for (int x = -6; x <= 1; x++) part(p, new BlockPos(x, -60, 7), null, "ae2:fluix_glass_cable"); part(p, A.east(4).above(), null, "ae2:fluix_glass_cable"); part(p, A.east(4).above(), Direction.NORTH, "ae2:terminal");
            put(p, DOCK2, "exoarmors:suit_dock", Direction.NORTH); int i = 0; for (var t : new ArmorItem.Type[]{ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS}) dock(p).items.setStackInSlot(i++, full(SuitType.MK2, t)); dock(p).display = true; dock(p).sync();
        }
        static DockBlockEntity dock(ServerPlayer p) { return (DockBlockEntity) p.level().getBlockEntity(DOCK2); }
        static int stored(ServerPlayer p) { int n = dock(p).energy.getEnergyStored(); for (int i = 0; i < 4; i++) n += dock(p).items.getStackInSlot(i).getOrDefault(Reg.ENERGY.get(), 0); return n; }
        static void uncouple(ServerPlayer p) { for (BlockPos b : ENDS) LinkData.get(p.serverLevel()).set(p.serverLevel(), b, false); }
        static void start(ServerPlayer p) {
            p.serverLevel().getCapability(Capabilities.ItemHandler.BLOCK, DRIVE, null).insertItem(0, new ItemStack(item("ae2:item_storage_cell_4k")), false); check("rede ME com " + net(p).size() + " nos", net(p).size() > 8);
            pattern(p, PUSH, appeng.api.crafting.PatternDetailsHelper.encodeProcessingPattern(PLATE.stream().map(s -> appeng.api.stacks.GenericStack.fromItemStack(s.get())).toList(), List.of(appeng.api.stacks.GenericStack.fromItemStack(new ItemStack(Reg.REINFORCED_PLATE.get(), 2))))); pattern(p, MORE, appeng.api.crafting.PatternDetailsHelper.encodeCraftingPattern(piston(p), grid(), new ItemStack(Items.PISTON), false, false)); stock(p);
        }
        private static void pattern(ServerPlayer p, BlockPos b, ItemStack s) { try { Object be = p.level().getBlockEntity(b), logic = be.getClass().getMethod("getLogic").invoke(be), inv = logic.getClass().getMethod("getPatternInv").invoke(logic); inv.getClass().getMethod("setItemDirect", int.class, ItemStack.class).invoke(inv, 0, s); } catch (ReflectiveOperationException x) { check("padrao no provedor " + x, false); } }
        static appeng.api.networking.IGrid net(ServerPlayer p) { return p.serverLevel().getCapability(appeng.api.AECapabilities.IN_WORLD_GRID_NODE_HOST, A.west(2), null).getGridNode(Direction.UP).getGrid(); }
        private static appeng.api.networking.security.IActionSource who(ServerPlayer p) { return appeng.api.networking.security.IActionSource.ofPlayer(p); }
        static int count(ServerPlayer p, Item i) { return (int) net(p).getStorageService().getInventory().getAvailableStacks().get(appeng.api.stacks.AEItemKey.of(i)); }
        static void take(ServerPlayer p, Item i, int n) { net(p).getStorageService().getInventory().extract(appeng.api.stacks.AEItemKey.of(i), n, appeng.api.config.Actionable.MODULATE, who(p)); }
        static void stock(ServerPlayer p) { var m = goods(); m.put(item("ae2:logic_processor"), 16); m.put(item("ae2:fluix_crystal"), 16); m.forEach((i, n) -> { int have = count(p, i); if (have > n) take(p, i, have - n); else if (have < n) net(p).getStorageService().getInventory().insert(appeng.api.stacks.AEItemKey.of(i), n - have, appeng.api.config.Actionable.MODULATE, who(p)); }); }
        static void ask(ServerPlayer p, int n) { var src = who(p); var node = net(p).getPivot(); plan = net(p).getCraftingService().beginCraftingCalculation(p.level(), new appeng.api.networking.crafting.ICraftingSimulationRequester() { public appeng.api.networking.security.IActionSource getActionSource() { return src; } public appeng.api.networking.IGridNode getGridNode() { return node; } }, appeng.api.stacks.AEItemKey.of(Reg.REINFORCED_PLATE.get()), n, appeng.api.networking.crafting.CalculationStrategy.REPORT_MISSING_ITEMS); }
        static void submit(ServerPlayer p) { try { var r = net(p).getCraftingService().submitJob(plan.get(), null, null, false, who(p)); check("trabalho aceito pela rede ME " + r.errorCode(), r.successful()); } catch (Exception x) { check("trabalho " + x, false); } }
    }

    // ------------------------------------------------------------------ Refined Storage
    private static final class Rs {
        private static final BlockPos PUSH = R.east();
        static void build(ServerPlayer p) { put(p, R, "exoarmors:exo_bench", Direction.NORTH); put(p, PUSH, "refinedstorage:autocrafter", Direction.WEST); put(p, R.east(2), "refinedstorage:creative_controller", null); put(p, R.east(3), "refinedstorage:4k_storage_block", null); put(p, R.east(4), "refinedstorage:grid", Direction.NORTH); }
        static void start(ServerPlayer p) {
            var c = com.refinedmods.refinedstorage.common.content.DataComponents.INSTANCE; ItemStack a = new ItemStack(item("refinedstorage:pattern")), b = a.copy();
            a.set(c.getPatternState(), new com.refinedmods.refinedstorage.common.autocrafting.PatternState(UUID.randomUUID(), com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternType.PROCESSING));
            a.set(c.getProcessingPatternState(), new com.refinedmods.refinedstorage.common.autocrafting.ProcessingPatternState(PLATE.stream().map(Supplier::get).map(s -> Optional.of(new com.refinedmods.refinedstorage.common.autocrafting.ProcessingPatternState.ProcessingIngredient(new com.refinedmods.refinedstorage.api.resource.ResourceAmount(r(s.getItem()), s.getCount()), List.of()))).toList(), List.of(Optional.of(new com.refinedmods.refinedstorage.api.resource.ResourceAmount(r(Reg.REINFORCED_PLATE.get()), 2)))));
            b.set(c.getPatternState(), new com.refinedmods.refinedstorage.common.autocrafting.PatternState(UUID.randomUUID(), com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternType.CRAFTING)); b.set(c.getCraftingPatternState(), new com.refinedmods.refinedstorage.common.autocrafting.CraftingPatternState(false, CraftingInput.ofPositioned(3, 3, List.of(grid()))));
            try { Object be = p.level().getBlockEntity(PUSH); var m = be.getClass().getDeclaredMethod("getPatternContainer"); m.setAccessible(true); var in = (net.minecraft.world.Container) m.invoke(be); in.setItem(0, a); in.setItem(1, b); } catch (ReflectiveOperationException x) { check("padrao no autocrafter " + x, false); } stock(p);
        }
        private static com.refinedmods.refinedstorage.api.network.Network net(ServerPlayer p) { for (Direction d : Direction.values()) { var h = p.serverLevel().getCapability(com.refinedmods.refinedstorage.neoforge.api.RefinedStorageNeoForgeApi.INSTANCE.getNetworkNodeContainerProviderCapability(), R.east(2), d); if (h != null) for (var c : h.getContainers()) return c.getNode().getNetwork(); } return null; }
        private static com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent store(ServerPlayer p) { return net(p).getComponent(com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent.class); }
        private static com.refinedmods.refinedstorage.common.support.resource.ItemResource r(Item i) { return new com.refinedmods.refinedstorage.common.support.resource.ItemResource(i); }
        private static com.refinedmods.refinedstorage.api.storage.Actor who(ServerPlayer p) { return new com.refinedmods.refinedstorage.common.api.storage.PlayerActor(p); }
        static int count(ServerPlayer p, Item i) { return (int) store(p).get(r(i)); }
        static void take(ServerPlayer p, Item i, int n) { store(p).extract(r(i), n, com.refinedmods.refinedstorage.api.core.Action.EXECUTE, who(p)); }
        static void stock(ServerPlayer p) { goods().forEach((i, n) -> { int have = count(p, i); if (have > n) take(p, i, have - n); else if (have < n) store(p).insert(r(i), n - have, com.refinedmods.refinedstorage.api.core.Action.EXECUTE, who(p)); }); }
        static boolean ask(ServerPlayer p, int n) { return net(p).getComponent(com.refinedmods.refinedstorage.api.network.autocrafting.AutocraftingNetworkComponent.class).ensureTask(r(Reg.REINFORCED_PLATE.get()), n, who(p), com.refinedmods.refinedstorage.api.autocrafting.calculation.CancellationToken.NONE) == com.refinedmods.refinedstorage.api.network.autocrafting.AutocraftingNetworkComponent.EnsureResult.TASK_CREATED; }
    }
}
