package dev.exoarmors.client.screen;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.client.*;
import dev.exoarmors.data.*;
import dev.exoarmors.item.ExoArmorItem;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.network.PacketDistributor;

/** Computador da bancada: arvore de pesquisa, montagem com previa 3D e armazenamento. */
public class BenchScreen extends AbstractContainerScreen<BenchMenu> {
    private static int tab;
    private static ResourceLocation node, recipe;
    private double panX = Double.NaN, panY; private int scroll;
    private List<RecipeHolder<AssemblyRecipe>> recipes = List.of();
    private Map<ResourceLocation, ResearchNode> nodes = Map.of();
    private static final int TX = 100, TY = 20, TW = 274, TH = 130, LIST = 148;
    private final GuidePanel guide = new GuidePanel(); private boolean book; // guia do mod, no botao "?"
    /** Para testes automaticos. */
    public void guide(int page) { book = page >= 0; if (book) guide.open(page); menu.showSlots = tab == 2 && !book && !help; }
    public void show(int t, ResourceLocation r) { tab = t; book = help = false; menu.showSlots = t == 2; if (r != null) recipe = r; }

    public BenchScreen(BenchMenu m, Inventory i, Component t) { super(m, i, t); imageWidth = BenchMenu.WIDTH; imageHeight = BenchMenu.HEIGHT; }

    @Override protected void init() {
        super.init();
        menu.showSlots = tab == 2;
        help = data().unlocked.isEmpty() && data().data[0] == 0; if (help) menu.showSlots = false; // primeira visita: explica de onde vem os dados
        recipes = new ArrayList<>(minecraft.level.getRecipeManager().getAllRecipesFor(Reg.ASSEMBLY.get()));
        recipes.sort(Comparator.<RecipeHolder<AssemblyRecipe>>comparingInt(r -> r.value().order()).thenComparing(r -> r.id().toString()));
        nodes = new LinkedHashMap<>();
        minecraft.level.registryAccess().registryOrThrow(ResearchNode.KEY).entrySet().forEach(e -> nodes.put(e.getKey().location(), e.getValue()));
        if (recipe == null && !recipes.isEmpty()) recipe = recipes.get(0).id();
        if (Double.isNaN(panX)) { // centraliza no proximo no disponivel
            ResearchNode f = nodes.entrySet().stream().filter(e -> available(e.getKey(), e.getValue())).map(Map.Entry::getValue).min(Comparator.comparingInt(ResearchNode::x)).orElse(null);
            panX = f == null ? 0 : -f.x() * 40.0 + 60; panY = 0;
        }
    }

    private PlayerData data() { return Research.of(minecraft.player); }
    private boolean done(ResourceLocation id) { return data().unlocked.contains(id); }
    private boolean available(ResourceLocation id, ResearchNode n) { return !done(id) && data().unlocked.containsAll(n.parents()); }
    public ResourceLocation selected() { return recipe; }
    private int have(SizedIngredient i) { int n = 0; Set<Item> seen = new HashSet<>(); for (ItemStack s : i.ingredient().getItems()) if (seen.add(s.getItem())) n += menu.supply.getOrDefault(s.getItem(), 0); return n; }
    private int accent() { return done(ExoArmors.id("mk3_frame")) ? 0xB862FF : done(ExoArmors.id("mk2_frame")) ? 0x54E8FF : 0xFF962C; }
    private static ItemStack show(SizedIngredient i) { ItemStack[] s = i.ingredient().getItems(); return s.length == 0 ? new ItemStack(Items.BARRIER) : s[(int) (System.currentTimeMillis() / 1200 % s.length)]; }
    private int nx(ResearchNode n) { return leftPos + TX + (int) panX + n.x() * 40; }
    private int ny(ResearchNode n) { return topPos + TY + TH / 2 - 11 + (int) panY + n.y() * 26; }

    // ------------------------------------------------------------------ desenho
    @Override protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos, c = accent();
        Ui.window(g, x, y, imageWidth, imageHeight, c);
        g.drawString(font, title, x + 8, y + 7, c, false);
        boolean hq = hover(mx, my, x + imageWidth - 20, y + 4, 13, 13);
        g.fill(x + imageWidth - 20, y + 4, x + imageWidth - 7, y + 17, book ? 0xFF000000 | Ui.mul(c, .5f) : hq ? 0xFF1E2833 : Ui.PANEL); g.renderOutline(x + imageWidth - 20, y + 4, 13, 13, book || hq ? 0xFF000000 | c : Ui.LINE);
        g.drawCenteredString(font, "?", x + imageWidth - 13, y + 7, book || hq ? 0xFFFFFF : c); if (hq) hint = List.of(Component.translatable("screen.exoarmors.guide"));
        String[] tabs = {"research", "assembly", "storage"};
        for (int i = 0; i < 3; i++) {
            int ty = y + 22 + i * 18; boolean on = tab == i, over = hover(mx, my, x + 6, ty, 84, 14);
            g.fill(x + 6, ty, x + 90, ty + 14, on ? 0xFF1E2833 : over ? 0xFF18202A : Ui.PANEL);
            g.fill(x + 6, ty, x + 8, ty + 14, 0xFF000000 | (on ? c : 0x2A3440));
            g.drawString(font, Component.translatable("screen.exoarmors." + tabs[i]), x + 13, ty + 3, on ? Ui.TEXT : Ui.DIM, false);
        }
        g.drawString(font, Component.translatable("screen.exoarmors.data"), x + 8, y + 84, Ui.DIM, false);
        int[] col = Hud.TIER;
        for (int i = 0; i < 4; i++) {
            if (hover(mx, my, x + 6, y + 95 + i * 12, 86, 12)) dataTip = i;
            g.fill(x + 8, y + 97 + i * 12, x + 11, y + 104 + i * 12, 0xFF000000 | col[i]);
            g.drawString(font, Component.translatable("screen.exoarmors.tier." + i), x + 15, y + 97 + i * 12, Ui.DIM, false);
            String n = Hud.fmt(data().data[i]); g.drawString(font, n, x + 90 - font.width(n), y + 97 + i * 12, col[i], false);
        }
        g.drawString(font, Component.translatable("screen.exoarmors.energy"), x + 8, y + 164, Ui.DIM, false);
        boolean ho = hover(mx, my, x + 6, y + 146, 86, 13);
        g.fill(x + 6, y + 146, x + 92, y + 159, ho || help ? 0xFF2A2616 : 0xFF1B1A14); g.renderOutline(x + 6, y + 146, 86, 13, ho || help ? 0xFFE8D27A : 0xFF4A4530);
        g.drawCenteredString(font, Component.translatable("screen.exoarmors.help"), x + 49, y + 149, 0xE8D27A);
        float f = menu.maxEnergy() == 0 ? 0 : menu.energy() / (float) menu.maxEnergy();
        g.fill(x + 8, y + 175, x + 90, y + 181, 0xFF0A0E13); g.fillGradient(x + 8, y + 175, x + 8 + Math.round(82 * f), y + 181, 0xFF000000 | c, 0xFF000000 | Ui.mul(c, .5f));
        g.drawString(font, Hud.fmt(menu.energy()) + " / " + Hud.fmt(menu.maxEnergy()), x + 8, y + 184, Ui.TEXT, false);
        if (menu.data.get(5) > 0) {
            int w = 82 * menu.data.get(4) / menu.data.get(5);
            g.drawString(font, Component.translatable("screen.exoarmors.building", 100 * menu.data.get(4) / menu.data.get(5)), x + 8, y + 199, c, false);
            g.fill(x + 8, y + 211, x + 90, y + 215, 0xFF0A0E13); g.fill(x + 8, y + 211, x + 8 + w, y + 215, 0xFF000000 | c);
        }
        if (book) { guide.draw(g, font, x + TX, y + TY, TW, 200, c, mx, my); return; }
        if (help) { helpPanel(g); return; }
        if (tab == 0) research(g, mx, my, c); else if (tab == 1) assembly(g, mx, my, pt, c);
        else {
            for (var s : menu.slots) Ui.slot(g, x + s.x, y + s.y);
            g.drawString(font, Component.translatable("screen.exoarmors.inputs"), x + 110, y + 32, Ui.DIM, false);
            g.drawString(font, Component.translatable("screen.exoarmors.output"), x + 298, y + 32, Ui.DIM, false);
            g.drawString(font, playerInventoryTitle, x + 110, y + 104, Ui.DIM, false);
        }
    }

    private void research(GuiGraphics g, int mx, int my, int c) {
        int x = leftPos + TX, y = topPos + TY;
        g.fill(x, y, x + TW, y + TH, 0xFF090D12); g.renderOutline(x - 1, y - 1, TW + 2, TH + 2, Ui.LINE);
        g.enableScissor(x, y, x + TW, y + TH);
        for (int i = Mth.positiveModulo((int) panX, 16); i < TW; i += 16) g.fill(x + i, y, x + i + 1, y + TH, 0xFF0F151C);
        for (int i = Mth.positiveModulo((int) panY, 16); i < TH; i += 16) g.fill(x, y + i, x + TW, y + i + 1, 0xFF0F151C);
        nodes.forEach((id, n) -> { for (ResourceLocation p : n.parents()) {
            ResearchNode q = nodes.get(p); if (q == null) continue;
            int col = 0xFF000000 | (done(id) ? c : done(p) ? 0x5A6B7C : 0x232C36), ax = nx(q) + 22, ay = ny(q) + 11, bx = nx(n), by = ny(n) + 11, m = bx - 9;
            g.fill(ax, ay, m + 1, ay + 1, col); g.fill(m, Math.min(ay, by), m + 1, Math.max(ay, by) + 1, col); g.fill(m, by, bx, by + 1, col);
        } });
        float pulse = .6f + .4f * Mth.sin(System.currentTimeMillis() % 6283 / 200f);
        nodes.forEach((id, n) -> {
            int px = nx(n), py = ny(n); boolean d = done(id), a = available(id, n);
            g.fill(px, py, px + 22, py + 22, d ? 0xFF000000 | Ui.mul(c, .28f) : 0xFF141A22);
            g.renderOutline(px, py, 22, 22, 0xFF000000 | (id.equals(node) ? 0xFFFFFF : d ? c : a ? Ui.mul(0xE4ECF4, pulse) : 0x2A3440));
            g.renderItem(new ItemStack(n.icon()), px + 3, py + 3);
            if (!d && !a) { g.pose().pushPose(); g.pose().translate(0, 0, 200); g.fill(px + 1, py + 1, px + 21, py + 21, 0xB0090D12); g.pose().popPose(); }
        });
        g.disableScissor();
        int dy = y + TH + 5;
        ResearchNode n = node == null ? null : nodes.get(node);
        if (n == null) { g.drawWordWrap(font, Component.translatable("screen.exoarmors.research.hint"), x + 2, dy + 2, TW - 6, Ui.DIM); return; }
        g.drawString(font, ResearchNode.title(node), x + 2, dy, c, false);
        var lines = font.split(ResearchNode.desc(node), TW - 6);
        for (int i = 0; i < Math.min(2, lines.size()); i++) g.drawString(font, lines.get(i), x + 2, dy + 11 + i * 10, Ui.DIM, false);
        if (done(node)) { g.drawString(font, Component.translatable("screen.exoarmors.done"), x + 2, dy + 38, Ui.GOOD, false); return; }
        int cx = x + 2; boolean ok = available(node, n);
        int[] col = Hud.TIER;
        for (var k : n.cost()) { boolean e = data().data[k.tier()] >= k.amount(); ok &= e; if (hover(mx, my, cx, dy + 36, 70, 11)) dataTip = k.tier(); Component s = Component.translatable("screen.exoarmors.cost." + k.tier(), k.amount()); g.fill(cx, dy + 38, cx + 3, dy + 45, 0xFF000000 | col[k.tier()]); g.drawString(font, s, cx + 6, dy + 38, e ? Ui.TEXT : Ui.BAD, false); cx += font.width(s) + 14; }
        if (n.energy() > 0) { boolean e = menu.energy() >= n.energy(); ok &= e; g.drawString(font, Hud.fmt(n.energy()) + " FE", cx, dy + 38, e ? Ui.TEXT : Ui.BAD, false); }
        cx = x + 2;
        for (var i : n.items()) { ok &= ingredient(g, i, cx, dy + 49, mx, my); cx += 38; }
        button(g, x + TW - 84, dy + 50, 84, Component.translatable("screen.exoarmors.unlock"), ok || minecraft.player.isCreative() && available(node, n), mx, my, c);
    }

    private boolean ingredient(GuiGraphics g, SizedIngredient i, int x, int y, int mx, int my) { return ingredient(g, i, x, y, mx, my, false); }
    /** auto: falta, mas a bancada fabrica sozinha. */
    private boolean ingredient(GuiGraphics g, SizedIngredient i, int x, int y, int mx, int my, boolean auto) {
        int h = have(i); boolean ok = h >= i.count() || minecraft.player.isCreative(); ItemStack s = show(i);
        g.renderItem(s, x, y);
        g.pose().pushPose(); g.pose().translate(x + 17, y + 5, 0); g.pose().scale(.75f, .75f, 1);
        g.drawString(font, Hud.fmt(Math.min(h, 9999)) + "/" + i.count(), 0, 0, ok ? Ui.GOOD : auto ? 0xE8D27A : Ui.BAD, false); g.pose().popPose();
        if (hover(mx, my, x, y, 16, 16)) tip = s;
        return ok;
    }
    private ItemStack tip = ItemStack.EMPTY;

    private void assembly(GuiGraphics g, int mx, int my, float pt, int c) {
        int x = leftPos + TX, y = topPos + TY;
        g.fill(x, y, x + 112, y + LIST, 0xFF090D12); g.renderOutline(x - 1, y - 1, 114, LIST + 2, Ui.LINE);
        g.enableScissor(x, y, x + 112, y + LIST);
        for (int i = 0; i < recipes.size(); i++) {
            int px = x + 4 + i % 5 * 21, py = y + 4 + i / 5 * 21 - scroll;
            var r = recipes.get(i); boolean un = r.value().research().map(q -> Research.unlocked(minecraft.player, q)).orElse(true);
            g.fill(px, py, px + 19, py + 19, r.id().equals(recipe) ? 0xFF000000 | Ui.mul(c, .4f) : hover(mx, my, px, py, 19, 19) ? 0xFF1E2833 : 0xFF141A22);
            g.renderItem(r.value().result(), px + 1, py + 1);
            if (!un) { g.pose().pushPose(); g.pose().translate(0, 0, 200); g.fill(px, py, px + 19, py + 19, 0xB8090D12); g.pose().popPose(); }
            if (hover(mx, my, px, py, 19, 19) && hover(mx, my, x, y, 112, LIST)) tip = r.value().result();
        }
        g.disableScissor(); queue(g, x, y + LIST + 5, mx, my, c);
        var h = recipes.stream().filter(q -> q.id().equals(recipe)).findFirst().orElse(null);
        if (h == null) return;
        AssemblyRecipe r = h.value(); int rx = x + 118;
        g.fill(rx, y, rx + 156, y + 104, 0xFF090D12); g.renderOutline(rx - 1, y - 1, 158, 106, Ui.LINE);
        for (int i = 0; i < 5; i++) g.fill(rx + 30 + i * 6, y + 92 + i, rx + 126 - i * 6, y + 93 + i, 0xFF000000 | Ui.mul(c, .5f - i * .08f)); // plataforma
        preview(g, r.result(), rx + 78, y + 50, pt);
        g.drawString(font, font.plainSubstrByWidth(r.result().getHoverName().getString(), 154), rx + 2, y + 109, c, false);
        boolean un = open(r);
        List<Assembler.Job> plan = un ? plan(h) : null; Set<Item> made = new HashSet<>(); if (plan != null) plan.forEach(j -> made.add(j.out().getItem()));
        for (int i = 0; i < r.ingredients().size(); i++) { boolean auto = Arrays.stream(r.ingredients().get(i).ingredient().getItems()).anyMatch(q -> made.contains(q.getItem())); ingredient(g, r.ingredients().get(i), rx + 2 + i % 4 * 39, y + 121 + i / 4 * 18, mx, my, auto); }
        Map<Item, Integer> ask = un && plan == null && !menu.craftable.isEmpty() && ExoConfig.get(ExoConfig.BENCH_ASKS) ? Assembler.missing(r, 1, menu.supply, recipes.stream().map(RecipeHolder::value).toList(), this::open, ExoConfig.get(ExoConfig.BENCH_AUTO_PARTS), menu.craftable) : null; boolean net = ask != null && !ask.isEmpty();
        long fe = r.energy(); int time = r.time(); if (plan != null) { fe = 0; time = 0; for (var j : plan) { fe += j.energy(); time += j.time(); } }
        g.drawString(font, Hud.fmt(fe) + " FE   " + time / 20 + "s", rx + 2, y + 160, Ui.DIM, false);
        if (!un) g.drawString(font, Component.translatable("screen.exoarmors.needs", ResearchNode.title(r.research().get())), rx + 2, y + 171, Ui.BAD, false);
        else if (plan != null && plan.size() > 1) g.drawString(font, Component.translatable("screen.exoarmors.steps", plan.size() - 1), rx + 2, y + 171, 0xE8D27A, false);
        else if (net) g.drawString(font, font.plainSubstrByWidth(Component.translatable("screen.exoarmors.ask", ask.values().stream().mapToInt(Integer::intValue).sum()).getString(), 154), rx + 2, y + 171, 0x54C8FF, false);
        boolean room = menu.queue.size() < BenchBlockEntity.MAX_ORDERS, armor = r.result().getItem() instanceof ExoArmorItem;
        suitBtn = null;
        if (armor) { button(g, rx, y + 184, 90, Component.translatable("screen.exoarmors.suit"), un && room, mx, my, 0x8696A6); suitBtn = btn; btn = null; if (hover(mx, my, rx, y + 184, 90, 16)) hint = List.of(Component.translatable("screen.exoarmors.suit.tip")); }
        button(g, rx + 94, y + 184, 62, Component.translatable(net ? "screen.exoarmors.build.ask" : "screen.exoarmors.build"), un && room && (plan != null || net || minecraft.player.isCreative()), mx, my, c);
        if (!armor && hover(mx, my, rx + 94, y + 184, 62, 16)) hint = List.of(Component.translatable("screen.exoarmors.build.tip"));
    }
    private int[] suitBtn; private List<Component> hint = List.of();
    private boolean open(AssemblyRecipe r) { return r.research().map(q -> Research.unlocked(minecraft.player, q)).orElse(true); }
    /** O mesmo planejamento do servidor, refeito poucas vezes por segundo. */
    private List<Assembler.Job> plan; private long planAt; private ResourceLocation planOf;
    private List<Assembler.Job> plan(RecipeHolder<AssemblyRecipe> h) {
        if (!h.id().equals(planOf) || System.currentTimeMillis() - planAt > 300) { planOf = h.id(); planAt = System.currentTimeMillis(); plan = Assembler.plan(h.value(), 1, new HashMap<>(menu.supply), recipes.stream().map(RecipeHolder::value).toList(), this::open, ExoConfig.get(ExoConfig.BENCH_AUTO_PARTS)); }
        return plan;
    }
    /** Fila: o primeiro pedido mostra o andamento; clicar cancela e devolve os materiais. */
    private void queue(GuiGraphics g, int x, int y, int mx, int my, int c) {
        g.fill(x, y, x + 112, y + 47, 0xFF090D12); g.renderOutline(x - 1, y - 1, 114, 49, Ui.LINE);
        for (int i = 0; i < BenchBlockEntity.MAX_ORDERS; i++) {
            int px = x + 4 + i % 5 * 21, py = y + 3 + i / 5 * 21; g.fill(px, py, px + 19, py + 19, 0xFF10151C);
            if (i >= menu.queue.size()) continue;
            Net.Step s = menu.queue.get(i); boolean o = hover(mx, my, px, py, 19, 19); g.fill(px, py, px + 19, py + 19, o ? 0xFF3A1E1C : 0xFF1A222C); g.renderItem(s.out(), px + 1, py + 1); g.renderItemDecorations(font, s.out(), px + 1, py + 1);
            if (s.jobs() == 0) { g.pose().pushPose(); g.pose().translate(0, 0, 210); g.fill(px, py, px + 19, py + 19, 0x90090D12); int dot = (int) (System.currentTimeMillis() / 300 % 3); for (int k = 0; k < 3; k++) g.fill(px + 5 + k * 4, py + 14, px + 7 + k * 4, py + 16, k == dot ? 0xFF54C8FF : 0xFF2A4658); g.pose().popPose(); }
            if (i == 0 && s.jobs() > 0 && menu.data.get(5) > 0) { g.pose().pushPose(); g.pose().translate(0, 0, 210); g.fill(px, py + 17, px + 19, py + 19, 0xFF0A0E13); g.fill(px, py + 17, px + 19 * menu.data.get(4) / menu.data.get(5), py + 19, 0xFF000000 | c); g.pose().popPose(); }
            if (o) hint = List.of(s.out().getHoverName(), (s.jobs() == 0 ? Component.translatable("screen.exoarmors.queue.net") : Component.translatable("screen.exoarmors.queue.steps", s.jobs())).withStyle(net.minecraft.ChatFormatting.GRAY), Component.translatable("screen.exoarmors.queue.cancel").withColor(0xFF6B5A));
        }
        if (menu.queue.isEmpty()) g.drawCenteredString(font, Component.translatable("screen.exoarmors.queue"), x + 56, y + 19, 0x55606C);
    }

    private void preview(GuiGraphics g, ItemStack s, int x, int y, float pt) {
        float a = (System.currentTimeMillis() % 12000) / 12000f * 360;
        PoseStack ps = g.pose();
        ps.pushPose(); ps.translate(x, y, 150);
        if (s.getItem() instanceof ExoArmorItem e) {
            int slot = DockBlockEntity.slot(e.getEquipmentSlot());
            float k = new float[]{112, 82, 98, 120}[slot], c = new float[]{-.26f, .32f, .98f, 1.28f}[slot];
            ps.scale(k, k, -k); ps.mulPose(Axis.XP.rotationDegrees(-12)); ps.mulPose(Axis.YP.rotationDegrees(a)); ps.translate(0, -c, 0);
            Lighting.setupForEntityInInventory();
            ExoSuitModel m = ExoSuitModel.get(e.suit); m.neutral();
            m.draw(ps, g.bufferSource(), LightTexture.FULL_BRIGHT, slot, 1, false, Paint.of(s));
            g.flush(); Lighting.setupFor3DItems();
        } else { ps.scale(3.4f, 3.4f, 1); g.renderItem(s, -8, -8); }
        ps.popPose();
    }

    private void button(GuiGraphics g, int x, int y, int w, Component t, boolean on, int mx, int my, int c) {
        boolean o = on && hover(mx, my, x, y, w, 16);
        g.fill(x, y, x + w, y + 16, on ? 0xFF000000 | Ui.mul(c, o ? .6f : .38f) : 0xFF141A22); g.renderOutline(x, y, w, 16, on ? 0xFF000000 | c : Ui.LINE);
        g.drawCenteredString(font, t, x + w / 2, y + 4, on ? 0xFFFFFF : 0x55606C);
        btn = on ? new int[]{x, y, w} : btn;
    }
    private int[] btn;

    // ------------------------------------------------------------------ como conseguir dados
    private boolean help; private int dataTip = -1;
    private static List<Component> sources(int tier) {
        List<Component> l = new ArrayList<>();
        int kill = ExoConfig.get(ExoConfig.DATA_PER_KILL);
        if (tier == 0) {
            l.add(line("kill", kill)); l.add(line("boss", kill * 10)); l.add(line("ore", ExoConfig.get(ExoConfig.DATA_PER_ORE))); l.add(line("craft", ExoConfig.get(ExoConfig.DATA_PER_CRAFT)));
        } else {
            l.add(line("kill", kill)); l.add(line("boss", kill * 10)); l.add(line("mine", 1, ExoConfig.get(ExoConfig.DATA_BLOCKS)));
            if (tier > 1) { l.add(line("flight", 1, ExoConfig.get(ExoConfig.DATA_FLIGHT_SECONDS))); l.add(line("scan", ExoConfig.get(ExoConfig.DATA_PER_SCAN))); }
        }
        return l;
    }
    private static Component line(String k, Object... a) { return Component.translatable("screen.exoarmors.source." + k, a); }
    private void helpPanel(GuiGraphics g) {
        int x = leftPos + TX, y = topPos + TY, yy = y + 8;
        g.fill(x, y, x + TW, y + 200, 0xFF090D12); g.renderOutline(x - 1, y - 1, TW + 2, 202, 0xFF4A4530);
        for (int t = 0; t < 2; t++) { // campo; depois as MKs, que funcionam todas do mesmo jeito
            int c = Hud.TIER[t];
            g.fill(x + 6, yy, x + 9, yy + 9, 0xFF000000 | c); g.drawString(font, Component.translatable("screen.exoarmors.help.title." + t), x + 14, yy + 1, c, false); yy += 13;
            for (var q : font.split(Component.translatable("screen.exoarmors.help.desc." + t), TW - 24)) { g.drawString(font, q, x + 14, yy, Ui.DIM, false); yy += 10; }
            yy += 2;
            for (Component s : sources(t == 0 ? 0 : 2)) { g.drawString(font, s, x + 18, yy, Ui.TEXT, false); yy += 11; }
            yy += 9;
        }
    }

    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {}
    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        tip = ItemStack.EMPTY; btn = suitBtn = null; dataTip = -1; hint = List.of();
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
        if (dataTip >= 0) {
            List<Component> l = new ArrayList<>(); l.add(Component.translatable("screen.exoarmors.tier.long." + dataTip).withColor(Hud.TIER[dataTip])); l.add(Component.translatable("screen.exoarmors.tip." + Math.min(1, dataTip), "MK" + dataTip).withStyle(net.minecraft.ChatFormatting.GRAY)); l.addAll(sources(dataTip));
            g.renderComponentTooltip(font, l, mx, my);
        } else if (book && !guide.tip.isEmpty()) g.renderTooltip(font, guide.tip, mx, my);
        else if (!hint.isEmpty()) g.renderComponentTooltip(font, hint, mx, my);
        else if (!tip.isEmpty()) g.renderTooltip(font, tip, mx, my);
        else if (tab == 0 && !help && !book && inTree(mx, my)) nodes.forEach((id, n) -> { if (hover(mx, my, nx(n), ny(n), 22, 22)) g.renderTooltip(font, ResearchNode.title(id), mx, my); });
    }

    // ------------------------------------------------------------------ entrada
    private static boolean hover(double mx, double my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    private boolean inTree(double mx, double my) { return hover(mx, my, leftPos + TX, topPos + TY, TW, TH); }
    private void click() { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.3f)); }

    @Override public boolean mouseClicked(double mx, double my, int b) {
        for (int i = 0; i < 3; i++) if (hover(mx, my, leftPos + 6, topPos + 22 + i * 18, 84, 14)) { tab = i; help = book = false; menu.showSlots = i == 2; click(); return true; }
        if (hover(mx, my, leftPos + 6, topPos + 146, 86, 13)) { help = !help; book = false; menu.showSlots = tab == 2 && !help; click(); return true; }
        if (hover(mx, my, leftPos + imageWidth - 20, topPos + 4, 13, 13)) { book = !book; help = false; menu.showSlots = tab == 2 && !book; click(); return true; }
        if (book) { if (guide.click(mx, my)) click(); return true; }
        if (help) return true;
        if (tab == 1 && suitBtn != null && hover(mx, my, suitBtn[0], suitBtn[1], suitBtn[2], 16)) { PacketDistributor.sendToServer(new Net.BenchAction(Net.BenchAction.SUIT, recipe, 0)); click(); return true; }
        if (tab == 1) for (int i = 0; i < menu.queue.size(); i++) if (hover(mx, my, leftPos + TX + 4 + i % 5 * 21, topPos + TY + LIST + 8 + i / 5 * 21, 19, 19)) { PacketDistributor.sendToServer(new Net.BenchAction(Net.BenchAction.CANCEL, ExoArmors.id("queue"), i)); click(); return true; }
        if (btn != null && hover(mx, my, btn[0], btn[1], btn[2], 16)) {
            PacketDistributor.sendToServer(new Net.BenchAction(tab == 0 ? Net.BenchAction.RESEARCH : Net.BenchAction.CRAFT, tab == 0 ? node : recipe, hasShiftDown() ? 5 : 1)); click(); return true;
        }
        if (tab == 0 && inTree(mx, my)) { for (var e : nodes.entrySet()) if (hover(mx, my, nx(e.getValue()), ny(e.getValue()), 22, 22)) { node = e.getKey(); click(); } return true; }
        if (tab == 1 && hover(mx, my, leftPos + TX, topPos + TY, 112, LIST)) {
            for (int i = 0; i < recipes.size(); i++) if (hover(mx, my, leftPos + TX + 4 + i % 5 * 21, topPos + TY + 4 + i / 5 * 21 - scroll, 19, 19)) { recipe = recipes.get(i).id(); click(); }
            return true;
        }
        return super.mouseClicked(mx, my, b);
    }
    @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        if (!book && tab == 0 && inTree(mx, my)) { panX = Mth.clamp(panX + dx, -560, 200); panY = Mth.clamp(panY + dy, -140, 140); return true; }
        return super.mouseDragged(mx, my, b, dx, dy);
    }
    @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (book) { guide.scroll(v); return true; }
        if (tab == 0 && inTree(mx, my)) { panX = Mth.clamp(panX + v * 24, -560, 200); return true; }
        if (tab == 1) { scroll = Mth.clamp((int) (scroll - v * 21), 0, Math.max(0, (recipes.size() + 4) / 5 * 21 - LIST + 10)); return true; }
        return super.mouseScrolled(mx, my, h, v);
    }
}
