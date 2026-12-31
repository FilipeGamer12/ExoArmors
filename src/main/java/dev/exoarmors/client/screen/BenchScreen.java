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
import net.minecraft.client.gui.components.EditBox;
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
    private int scroll;
    private List<RecipeHolder<AssemblyRecipe>> recipes = List.of();
    private Map<ResourceLocation, ResearchNode> nodes = Map.of();
    private static final int TY = 20;
    private final GuidePanel guide = new GuidePanel(); private boolean book; // guia do mod, no botao "?"
    /** Para testes automaticos. */
    public void guide(String id) { guide(guide.find(id)); }
    public void guide(int page) { book = page >= 0; if (book) guide.open(page); menu.showSlots = tab == 2 && !book && !help; }
    public void show(int t, ResourceLocation r) { tab(t); book = help = false; menu.showSlots = t == 2; if (r != null) recipe = base(r); }
    public void search(String q) { find.setValue(q); }
    public List<ResourceLocation> found() { return tab == 0 ? found : listed.stream().map(RecipeHolder::id).toList(); }

    public BenchScreen(BenchMenu m, Inventory i, Component t) { super(m, i, t); imageWidth = BenchMenu.WIDTH; imageHeight = BenchMenu.HEIGHT; }

    // ------------------------------------------------------------------ busca: cada aba guarda a sua
    private static final String[] QUERY = {"", "", ""}; private EditBox find; private List<ResourceLocation> found = List.of(); private List<RecipeHolder<AssemblyRecipe>> listed = List.of(); private int turn;
    private void tab(int i) { tab = i; picking = false; layout(); find.setValue(QUERY[i]); search(); }
    /** Sem acentos e em minusculas; cada palavra digitada precisa aparecer. */
    private static String plain(String s) { return java.text.Normalizer.normalize(s.toLowerCase(Locale.ROOT), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", ""); }
    private static boolean hit(String q, String... in) { String all = plain(String.join(" ", in)); for (String w : plain(q).trim().split("\\s+")) if (!all.contains(w)) return false; return true; }
    private static boolean hit(String q, ItemStack s) { return hit(q, s.getHoverName().getString(), net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).toString()); }
    private boolean searching() { return !QUERY[tab].isBlank(); }
    private void search() {
        String q = QUERY[tab]; turn = 0; scroll = 0; if (tab == 1) listed = q.isBlank() ? recipes : recipes.stream().filter(r -> hit(q, r.value().result())).toList();
        if (tab == 0) { found = q.isBlank() ? List.of() : nodes.entrySet().stream().filter(e -> hit(q, ResearchNode.title(e.getKey()).getString(), ResearchNode.desc(e.getKey()).getString())).sorted(Comparator.comparingInt((Map.Entry<ResourceLocation, ResearchNode> e) -> hit(q, ResearchNode.title(e.getKey()).getString()) ? 0 : 1).thenComparingInt(e -> e.getValue().x())).map(Map.Entry::getKey).toList(); if (!found.isEmpty()) reveal(found.get(0)); }
    }
    private void reveal(ResourceLocation id) { ResearchNode n = nodes.get(id); camX = n.x() * 40 + 11; camY = n.y() * 26 + 11; settle(); }

    // ------------------------------------------------------------------ tamanho da janela e camera da arvore
    /** A janela cresce com a tela, sempre na mesma proporcao, e todas as abas usam o mesmo tamanho. No minimo ela e a de sempre: 380 por 226. */
    private static final float MOST = 1.45f; /** Para testes: sempre no tamanho minimo. */ public static boolean small;
    /** Medidas de agora. up: altura ganha; sw: largura do menu da esquerda; TX: onde comeca o conteudo; tw e th: a arvore; cols, lw e lh: colunas, largura e altura da lista; cell e grow: lado de cada quadro dela e escala do icone; pw: largura da previa; qc, qr e qs: colunas, linhas e passo da fila. */
    private int up, sw, TX, tw, th, cols, lw, lh, pw, cell, qc, qr, qs; private float grow; /** Limites da arvore, em pixels dela. */ private int x0, y0, x1, y1;
    /** Ponto da arvore no centro da vista, e a escala de agora, que corre ate a pedida. ax e ay: o ponto debaixo do mouse, que nao sai do lugar durante o zoom. */
    private int sx, sy;
    private double camX = Double.NaN, camY, now = zoom, ax, ay, ox, oy; private long frame; private static double zoom = 1;
    private void layout() {
        float k = small ? 1 : Mth.clamp(Math.min((width - 16f) / BenchMenu.WIDTH, (height - 12f) / BenchMenu.HEIGHT), 1, MOST); imageWidth = Math.round(BenchMenu.WIDTH * k); imageHeight = Math.round(BenchMenu.HEIGHT * k); leftPos = (width - imageWidth) / 2; topPos = (height - imageHeight) / 2; up = imageHeight - BenchMenu.HEIGHT;
        sw = Math.round(84 * Math.min(k, 1.2f)); TX = sw + 16; tw = imageWidth - TX - 6; th = imageHeight - 96; grid(k);
        wide = tw >= SW + 118 && imageHeight >= 276; int dx = wide ? TX + 8 - 110 : TX + (tw - 248) / 2 - 110, dy = up / 2; sx = dx; sy = dy; // sem espaco para o painel, o estoque fica no meio
        for (int i = 0; i < menu.slots.size(); i++) { var a = (dev.exoarmors.mixin.SlotAccess) menu.slots.get(i); int[] p = menu.place[i]; a.exoarmors$x(p[0] + dx - (wide && i >= 18 && i < 24 ? 8 : 0)); a.exoarmors$y(p[1] + (!wide ? dy : i < 24 ? TY + 18 - 44 : imageHeight - 6 - 26 - 176)); }
        if (wide && tab == 2) flow(SW);
        if (find != null) find.setPosition(leftPos + imageWidth - 166, topPos + 7); if (!Double.isNaN(camX)) settle();
    }
    /** Os maiores icones com que todas as montagens cabem na lista; se nem assim couberem, aceita rolar ate duas linhas. Os da escala 1 servem para qualquer quantidade. */
    private void grid(float k) {
        int n = recipes.size(), s = Math.max(1, (int) minecraft.getWindow().getGuiScale()), most = small ? s : 2 * s;
        for (int over = 0; over <= 2; over += 2) for (int m = most; m > s; m--) {
            grow = m / (float) s; cell = Mth.ceil(16 * grow) + 2; int max = (tw - 6 - 156 - 7) / (cell + 2); if (max < 5) continue;
            for (cols = 5; cols <= max; cols++) { fit(); int rows = (n + cols - 1) / cols, seen = (lh - 5) / (cell + 2); if (rows <= seen + over) return; }
        }
        grow = 1; cell = 19; cols = Math.max(5, (tw - Math.round(156 * Math.min(k, 1.25f)) - 6 - 7) / 21); fit();
    }
    private void fit() { lw = cols * (cell + 2) + 7; pw = tw - lw - 6; flow(lw); lh = imageHeight - 26 - 5 - qr * qs - 5; }
    /** Reparte a fila numa largura dada. */
    private void flow(int w) { int max = BenchBlockEntity.MAX_ORDERS; qw = w; qc = Math.min(max, (w - 7) / 21); if (qc < max) qc = max / 2; qr = (max + qc - 1) / qc; qs = Math.min(27, (w - 7) / qc); }
    private int qw, qy;
    private int gx(int i) { return leftPos + TX + 4 + i % cols * (cell + 2); } private int gy(int i) { return topPos + TY + 4 + i / cols * (cell + 2) - scroll; }
    private int qx(int i) { return leftPos + TX + (qw - qc * qs + 2) / 2 + i % qc * qs; } private int qy(int i) { return qy + 3 + i / qc * qs; }
    private int most() { return Math.max(0, (listed.size() + cols - 1) / cols * (cell + 2) - lh + 6); }
    /** Escalas em que cada pixel do desenho ocupa pixels inteiros da tela, para os icones nao borrarem. */
    private double[] steps() { int s = Math.max(1, (int) minecraft.getWindow().getGuiScale()), a = (s + 1) / 2; double[] d = new double[2 * s - a + 1]; for (int i = 0; i < d.length; i++) d[i] = (a + i) / (double) s; return d; }
    /** O menu da esquerda usa um pouco da altura a mais para respirar. */
    private int tabH() { return 14 + Math.min(4, up / 24); } private int tabY(int i) { return topPos + 22 + i * (tabH() + 4); } private int dataY(int i) { return topPos + 90 + up / 4 + i * (14 + Math.min(4, up / 24)); }
    /** Para testes e para a demonstracao: o meio de cada botao, a partir do canto da janela. */
    public int[] spot(String n) { return switch (n) { case "build" -> new int[]{imageWidth - 6 - pw / 5, imageHeight - 14}; case "pick" -> new int[]{imageWidth - 30, TY + 8}; case "suits" -> new int[]{imageWidth - 17, imageHeight - 17}; case "next" -> new int[]{flip[0] + flip[2] - 13 - leftPos, flip[1] + 7 - topPos}; case "row" -> new int[]{TX + lw + 60, TY + 30}; default -> new int[]{sw / 2, imageHeight - 8}; }; }
    public String grid() { return cols + " por linha, icone " + 16 * grow + ", rola " + most() + ", previa " + pw; }
    public double zoom() { return now; } public int[] tree() { return new int[]{tw, th, (int) camX, (int) camY}; }
    private double cx() { return leftPos + TX + tw / 2.0; } private double cy() { return topPos + TY + th / 2.0; }
    private double tx(double mx) { return (mx - cx()) / now + camX; } private double ty(double my) { return (my - cy()) / now + camY; }
    /** A arvore nao foge da vista; se couber inteira, fica no meio. */
    private void settle() { camX = hold(camX, x0 - 22, x1 + 22, tw / now); camY = hold(camY, y0 - 16, y1 + 16, th / now); }
    private static double hold(double at, double lo, double hi, double view) { return hi - lo <= view + .01 ? (lo + hi) / 2 : Mth.clamp(at, lo + view / 2, hi - view / 2); }
    private void animate() { long t = System.nanoTime(); double dt = Math.min(.1, (t - frame) / 1e9); frame = t; if (now == zoom) return; now += (zoom - now) * (1 - Math.exp(-dt * 20)); if (Math.abs(now - zoom) < .004) now = zoom; camX = ax - ox / now; camY = ay - oy / now; settle(); }
    private boolean onNode(ResearchNode n, double mx, double my) { return inTree(mx, my) && hover(tx(mx), ty(my), n.x() * 40, n.y() * 26, 22, 22); }

    // ------------------------------------------------------------------ receitas do mesmo item
    private Map<ResourceLocation, List<RecipeHolder<AssemblyRecipe>>> groups = Map.of(); private boolean picking; private int[] pickBtn; private int pickAt;
    private ResourceLocation base(ResourceLocation id) { for (var e : groups.entrySet()) for (var h : e.getValue()) if (h.id().equals(id)) return e.getKey(); return id; }
    private RecipeHolder<AssemblyRecipe> chosen(ResourceLocation id) { var g = groups.get(id); return g == null ? null : Variants.chosen(g, data()); }
    /** De onde vem a receita: o mod dos ingredientes ou, se todos forem do jogo, o de quem a escreveu. */
    private static String source(RecipeHolder<AssemblyRecipe> h) {
        String ns = h.id().getNamespace(); if (h.id().getPath().startsWith("compat/")) for (var i : h.value().ingredients()) for (ItemStack s : i.ingredient().getItems()) { String k = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace(); if (!k.equals("minecraft") && !k.equals(ExoArmors.ID)) return mod(k); } return mod(ns);
    }
    private static String mod(String id) { return net.neoforged.fml.ModList.get().getModContainerById(id).map(m -> m.getModInfo().getDisplayName()).orElse(id); }
    public boolean choices() { return pickBtn != null; } public void choose(boolean on) { picking = on; pickAt = 0; }
    private static final int ROW = 31; private int rows() { return (imageHeight - 40) / ROW; }
    /** A lista de receitas toma o lugar da previa; o traco sob cada ingrediente diz se ha o bastante. */
    private void variants(GuiGraphics g, List<RecipeHolder<AssemblyRecipe>> l, int x, int y, int mx, int my, int c) {
        int all = imageHeight - 26, n = rows(); g.fill(x, y, x + pw, y + all, 0xFF090D12); g.renderOutline(x - 1, y - 1, pw + 2, all + 2, Ui.LINE); Ui.left(g, font, Component.translatable("screen.exoarmors.variant.title").getString(), x + 4, y + 4, pw - 8, c); var mine = chosen(recipe); pickAt = Mth.clamp(pickAt, 0, Math.max(0, l.size() - n));
        for (int i = 0; i < Math.min(n, l.size()); i++) {
            var h = l.get(i + pickAt); AssemblyRecipe r = h.value(); int ry = y + 15 + i * ROW; boolean on = h == mine, o = hover(mx, my, x + 2, ry, pw - 4, ROW - 2);
            g.fill(x + 2, ry, x + pw - 2, ry + ROW - 2, on ? 0xFF000000 | Ui.mul(c, .28f) : o ? 0xFF1E2833 : 0xFF10151C); if (on) g.renderOutline(x + 2, ry, pw - 4, ROW - 2, 0xFF000000 | c);
            String made = "x" + r.result().getCount() + (r.energy() > 0 ? "  " + Hud.fmt(r.energy()) + " FE" : ""); small(g, made, x + pw - 5 - font.width(made) * .75f, ry + 2, on ? 0xFFFFFF : Ui.DIM); small(g, font.plainSubstrByWidth(source(h), (int) ((pw - 14) / .75f) - font.width(made)), x + 5, ry + 2, on ? 0xFFFFFF : 0xB4C0CC);
            for (int k = 0; k < r.ingredients().size(); k++) { var in = r.ingredients().get(k); int px = x + 4 + k * 17; ItemStack s = show(in); g.renderItem(s, px, ry + 9); if (in.count() > 1) g.renderItemDecorations(font, s.copyWithCount(in.count()), px, ry + 9); g.fill(px, ry + 26, px + 16, ry + 27, 0xFF000000 | (have(in) >= in.count() ? Ui.GOOD : Ui.BAD)); if (hover(mx, my, px, ry + 9, 16, 16)) tip = s; }
        }
        if (l.size() > n) { int h = n * ROW, bar = h * n / l.size(), at = (h - bar) * pickAt / (l.size() - n); g.fill(x + pw - 2, y + 13 + at, x + pw, y + 13 + at + bar, 0xFF000000 | Ui.mul(c, .7f)); }
    }
    private void small(GuiGraphics g, String s, float x, float y, int c) { g.pose().pushPose(); g.pose().translate(x, y, 0); g.pose().scale(.75f, .75f, 1); g.drawString(font, s, 0, 0, c, false); g.pose().popPose(); }
    private void searchBox(GuiGraphics g, int c, int mx, int my) {
        int x = leftPos + imageWidth - 180, y = topPos + 4; boolean on = find.isFocused(); find.visible = !book && !help; if (book || help) return;
        g.fill(x, y, x + 154, y + 13, 0xFF0A0E13); g.renderOutline(x, y, 154, 13, on ? 0xFF000000 | c : hover(mx, my, x, y, 154, 13) ? 0xFF3A4856 : Ui.LINE); int m = 0xFF000000 | (on ? c : 0x6A7C88); // lupa
        g.renderOutline(x + 4, y + 3, 5, 5, m); g.fill(x + 9, y + 8, x + 10, y + 9, m); g.fill(x + 10, y + 9, x + 11, y + 10, m);
        if (searching() && tab < 2) { String n = String.valueOf(tab == 0 ? found.size() : listed.size()); g.drawString(font, n, x + 151 - font.width(n), y + 3, n.equals("0") ? Ui.BAD : Ui.DIM, false); }
    }
    @Override public boolean keyPressed(int k, int s, int m) {
        if (k == 256 && picking) { picking = false; return true; }
        if (find.isFocused() && find.visible) { if (k == 256) { find.setFocused(false); setFocused(null); } else if ((k == 257 || k == 335) && tab == 0 && !found.isEmpty()) { node = found.get(turn++ % found.size()); reveal(node); } else find.keyPressed(k, s, m); return true; } // digitar "e" nao fecha a bancada
        if (k == 70 && hasControlDown() && find.visible) { setFocused(find); find.setFocused(true); return true; } return super.keyPressed(k, s, m);
    }

    @Override protected void init() {
        nodes = new LinkedHashMap<>(Research.tree(minecraft.level.registryAccess())); var all = nodes.values(); x0 = 40 * all.stream().mapToInt(ResearchNode::x).min().orElse(0); x1 = 40 * all.stream().mapToInt(ResearchNode::x).max().orElse(0) + 22; y0 = 26 * all.stream().mapToInt(ResearchNode::y).min().orElse(0); y1 = 26 * all.stream().mapToInt(ResearchNode::y).max().orElse(0) + 22;
        double near = 9; for (double d : steps()) if (Math.abs(d - zoom) < Math.abs(near - zoom)) near = d; now = zoom = near; groups = new LinkedHashMap<>(); for (var l : Variants.groups(minecraft.level)) groups.put(l.get(0).id(), l); recipes = groups.values().stream().map(l -> l.get(0)).toList(); scroll = 0; layout(); super.init();
        menu.showSlots = tab == 2;
        help = data().unlocked.isEmpty() && data().data[0] == 0; if (help) menu.showSlots = false; // primeira visita: explica de onde vem os dados
        if (recipe != null) recipe = base(recipe);
        if (recipe == null && !recipes.isEmpty()) recipe = recipes.get(0).id();
        find = new EditBox(font, leftPos + imageWidth - 166, topPos + 7, 118, 10, Component.translatable("screen.exoarmors.search")); find.setBordered(false); find.setMaxLength(40); find.setTextColor(0xE4ECF4); find.setHint(Component.translatable("screen.exoarmors.search").withColor(0x55606C)); find.setValue(QUERY[tab]); addRenderableWidget(find);
        find.setResponder(q -> { if (!q.equals(QUERY[tab])) { QUERY[tab] = q; search(); } }); listed = recipes;
        if (Double.isNaN(camX)) { // centraliza no proximo no disponivel
            ResearchNode f = nodes.entrySet().stream().filter(e -> available(e.getKey(), e.getValue())).map(Map.Entry::getValue).min(Comparator.comparingInt(ResearchNode::x)).orElse(null);
            camX = f == null ? 0 : f.x() * 40 - 60 + tw / 2.0; camY = 11; settle();
        }
        search();
    }

    private PlayerData data() { return Research.of(minecraft.player); }
    private boolean done(ResourceLocation id) { return data().unlocked.contains(id); }
    private boolean available(ResourceLocation id, ResearchNode n) { return !done(id) && data().unlocked.containsAll(n.parents()); }
    public ResourceLocation selected() { return recipe; }
    private int have(SizedIngredient i) { int n = 0; Set<Item> seen = new HashSet<>(); for (ItemStack s : i.ingredient().getItems()) if (seen.add(s.getItem())) n += menu.supply.getOrDefault(s.getItem(), 0); return n; }
    private int accent() { return done(ExoArmors.id("mk3_frame")) ? 0xB862FF : done(ExoArmors.id("mk2_frame")) ? 0x54E8FF : 0xFF962C; }
    private static ItemStack show(SizedIngredient i) { ItemStack[] s = i.ingredient().getItems(); return s.length == 0 ? new ItemStack(Items.BARRIER) : s[(int) (System.currentTimeMillis() / 1200 % s.length)]; }
    private static int nx(ResearchNode n) { return n.x() * 40; }
    private static int ny(ResearchNode n) { return n.y() * 26; }

    // ------------------------------------------------------------------ desenho
    @Override protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos, c = accent();
        Ui.window(g, x, y, imageWidth, imageHeight, c);
        g.drawString(font, title, x + 8, y + 7, c, false);
        boolean hq = hover(mx, my, x + imageWidth - 20, y + 4, 13, 13);
        g.fill(x + imageWidth - 20, y + 4, x + imageWidth - 7, y + 17, book ? 0xFF000000 | Ui.mul(c, .5f) : hq ? 0xFF1E2833 : Ui.PANEL); g.renderOutline(x + imageWidth - 20, y + 4, 13, 13, book || hq ? 0xFF000000 | c : Ui.LINE);
        g.drawCenteredString(font, "?", x + imageWidth - 13, y + 7, book || hq ? 0xFFFFFF : c); if (hq) hint = List.of(Component.translatable("screen.exoarmors.guide"));
        searchBox(g, c, mx, my);
        if (book) { guide.draw(g, font, x + 7, y + 20, imageWidth - 14, imageHeight - 27, c, mx, my); return; } // o guia ocupa a janela inteira
        String[] tabs = {"research", "assembly", "storage"};
        for (int i = 0; i < 3; i++) {
            int ty = tabY(i), hh = tabH(); boolean on = tab == i, over = hover(mx, my, x + 6, ty, sw, hh);
            g.fill(x + 6, ty, x + 6 + sw, ty + hh, on ? 0xFF1E2833 : over ? 0xFF18202A : Ui.PANEL);
            g.fill(x + 6, ty, x + 8, ty + hh, 0xFF000000 | (on ? c : 0x2A3440));
            g.drawString(font, Component.translatable("screen.exoarmors." + tabs[i]), x + 13, ty + (hh - 8) / 2, on ? Ui.TEXT : Ui.DIM, false);
        }
        g.drawString(font, Component.translatable("screen.exoarmors.data"), x + 8, dataY(0) - 11, Ui.DIM, false);
        int[] col = Hud.TIER;
        for (int i = 0; i < 4; i++) {
            int ry = dataY(i); if (hover(mx, my, x + 6, ry, sw + 2, 14)) dataTip = i; g.fill(x + 8, ry + 1, x + 10, ry + 12, 0xFF000000 | col[i]);
            String n = Hud.fmt(data().data[i]); g.drawString(font, n, x + sw + 7 - font.width(n), ry + 3, col[i], false);
            String s = Component.translatable("screen.exoarmors.tier." + i).getString(); float room = sw - 10 - font.width(n); int cut = s.indexOf(' '); List<String> l = cut < 0 || font.width(s) * .75f <= room ? List.of(s) : List.of(s.substring(0, cut), s.substring(cut + 1)); // nome comprido vira duas linhas
            float k = Math.min(.75f, room / l.stream().mapToInt(font::width).max().orElse(1)); for (int j = 0; j < l.size(); j++) { g.pose().pushPose(); g.pose().translate(x + 13, ry + 6.8f - l.size() * 3.4f + j * 6.6f, 0); g.pose().scale(k, k, 1); g.drawString(font, l.get(j), 0, 0, dataTip == i ? 0xFFFFFF : 0xA8B4C0, false); g.pose().popPose(); }
        }
        g.drawString(font, Component.translatable("screen.exoarmors.energy"), x + 8, y + 164 + up, Ui.DIM, false);
        int hy = dataY(4); boolean ho = hover(mx, my, x + 6, hy, sw + 2, 13);
        g.fill(x + 6, hy, x + sw + 8, hy + 13, ho || help ? 0xFF2A2616 : 0xFF1B1A14); g.renderOutline(x + 6, hy, sw + 2, 13, ho || help ? 0xFFE8D27A : 0xFF4A4530);
        Ui.center(g, font, Component.translatable("screen.exoarmors.help"), x + 7 + sw / 2, hy + 3, sw, 0xE8D27A, true); y += up; // energia e andamento ficam no pe da janela
        float f = menu.maxEnergy() == 0 ? 0 : menu.energy() / (float) menu.maxEnergy();
        int bw = sw - 2; g.fill(x + 8, y + 175, x + 8 + bw, y + 181, 0xFF0A0E13); g.fillGradient(x + 8, y + 175, x + 8 + Math.round(bw * f), y + 181, 0xFF000000 | c, 0xFF000000 | Ui.mul(c, .5f));
        g.drawString(font, Hud.fmt(menu.energy()) + " / " + Hud.fmt(menu.maxEnergy()), x + 8, y + 184, Ui.TEXT, false);
        if (menu.data.get(7) > 0) { int k = y + 197; for (var s : font.split(Component.translatable("screen.exoarmors.stall." + menu.data.get(7)), sw + 2)) { if (k > y + 213) break; g.drawString(font, s, x + 8, k, 0xFFB04A, false); k += 9; } }
        else if (menu.data.get(5) > 0) {
            int w = bw * menu.data.get(4) / menu.data.get(5);
            g.drawString(font, Component.translatable("screen.exoarmors.building", 100 * menu.data.get(4) / menu.data.get(5)), x + 8, y + 199, c, false);
            g.fill(x + 8, y + 211, x + 8 + bw, y + 215, 0xFF0A0E13); g.fill(x + 8, y + 211, x + 8 + w, y + 215, 0xFF000000 | c);
        }
        y -= up; if (help) { helpPanel(g); return; }
        if (tab == 0) research(g, mx, my, c); else if (tab == 1) assembly(g, mx, my, pt, c);
        else if (wide) storage(g, mx, my, c);
        else if (swap) { hangar(g, x + TX, y + TY, tw, imageHeight - 26, mx, my, c); corner(g, mx, my, c); }
        else {
            corner(g, mx, my, c);
            for (var s : menu.slots) Ui.slot(g, x + s.x, y + s.y); x += sx; y += sy;
            g.drawString(font, Component.translatable("screen.exoarmors.inputs"), x + 110, y + 32, Ui.DIM, false);
            g.drawString(font, Component.translatable("screen.exoarmors.output"), x + 298, y + 32, Ui.DIM, false);
            boolean on = (menu.data.get(8) & 1) != 0, h2 = hover(mx, my, x + 298, y + 104, 60, 26); Ui.toggle(g, x + 298, y + 104, on); int ly = y + 118; for (var s : font.split(Component.translatable("screen.exoarmors.todock"), 64)) { g.drawString(font, s, x + 298, ly, h2 ? 0xFFFFFF : Ui.TEXT, false); ly += 9; } if (h2) hint = List.of(Component.translatable("screen.exoarmors.todock.tip"));
            g.drawString(font, playerInventoryTitle, x + 110, y + 104, Ui.DIM, false);
        }
    }

    // ------------------------------------------------------------------ estoque: espacos a esquerda, armaduras das docas a direita
    private static final int SW = 248; private boolean wide; private static int suitAt; private int[] flip = {0, 0, 0}; private int toggleY;
    private void card(GuiGraphics g, int x, int y, int w, int h) { g.fill(x, y, x + w, y + h, 0xFF090D12); g.renderOutline(x - 1, y - 1, w + 2, h + 2, Ui.LINE); }
    private void storage(GuiGraphics g, int mx, int my, int c) {
        int x = leftPos + TX, y = topPos + TY, end = topPos + imageHeight - 6, low = end - 108; card(g, x, y, SW, 62); card(g, x, low, SW, 108); for (var s : menu.slots) Ui.slot(g, leftPos + s.x, topPos + s.y);
        g.drawString(font, Component.translatable("screen.exoarmors.inputs"), x + 7, y + 6, Ui.DIM, false); g.drawString(font, Component.translatable("screen.exoarmors.output"), x + 187, y + 6, Ui.DIM, false); g.drawString(font, playerInventoryTitle, x + 7, low + 7, Ui.DIM, false);
        queue(g, x, y + 62 + 6, mx, my, c); int ty = y + 62 + 6 + qr * qs + 5 + 6, th = low - 6 - ty; toggleY = ty; boolean on = (menu.data.get(8) & 1) != 0, o = hover(mx, my, x, ty, SW, th); card(g, x, ty, SW, th); if (o) g.fill(x, ty, x + SW, ty + th, 0xFF10161D);
        var tip = font.split(Component.translatable("screen.exoarmors.todock.tip"), SW - 48); int n = Math.min(tip.size(), (th - 20) / 10), at = ty + (th - 11 - n * 10) / 2; Ui.toggle(g, x + 9, at - 1, on); g.drawString(font, Component.translatable("screen.exoarmors.todock"), x + 37, at + 1, o || on ? 0xFFFFFF : Ui.TEXT, false); for (int i = 0; i < n; i++) g.drawString(font, tip.get(i), x + 37, at + 13 + i * 10, Ui.DIM, false);
        hangar(g, x + SW + 7, y, tw - SW - 7, end - y, mx, my, c);
    }
    /** Janela pequena: o painel das armaduras nao cabe ao lado dos espacos, e um botao no canto troca um pelo outro. */
    private static boolean swap;
    private void corner(GuiGraphics g, int mx, int my, int c) {
        int x = leftPos + imageWidth - 26, y = topPos + imageHeight - 26; boolean o = hover(mx, my, x, y, 18, 18); g.fill(x, y, x + 18, y + 18, o ? 0xFF1E2833 : 0xFF10151C); g.renderOutline(x, y, 18, 18, o ? 0xFF000000 | c : Ui.mul(c, .6f) | 0xFF000000); g.renderItem(swap ? new ItemStack(Items.CHEST) : new ItemStack(Reg.SUITS.get(SuitType.MK2).get(ArmorItem.Type.HELMET).get()), x + 1, y + 1);
        if (o) hint = List.of(Component.translatable(swap ? "screen.exoarmors.storage" : "screen.exoarmors.suits"));
    }
    private int stored() { return menu.suits == null ? 0 : menu.suits.list().size(); }
    /** Uma armadura por vez, girando devagar, com a carga e o casco dela. */
    private void hangar(GuiGraphics g, int x, int y, int w, int h, int mx, int my, int c) {
        card(g, x, y, w, h); int n = stored(), mid = x + w / 2, end = y + h; Ui.left(g, font, Component.translatable("screen.exoarmors.suits").getString(), x + 7, y + 6, w - 14, Ui.DIM); flip = new int[]{0, 0, 0};
        if (n == 0) { int k = y + h / 2 - 14; for (var s : font.split(Component.translatable("screen.exoarmors.suits." + (menu.suits != null && menu.suits.docks() > 0 ? "none" : "nodock")), w - 24)) { g.drawString(font, s, mid - font.width(s) / 2, k, 0x6A7682, false); k += 10; } return; }
        boolean side = w > h; int mw = side ? w * 45 / 100 : w, ix = side ? x + mw : x, iw = side ? w - mw : w, turnY; Net.Stored s = menu.suits.list().get(suitAt = Math.floorMod(suitAt, n)); ItemStack face = s.pieces().get(1).isEmpty() ? s.pieces().stream().filter(q -> !q.isEmpty()).findFirst().orElse(ItemStack.EMPTY) : s.pieces().get(1); SuitType t = Suit.type(face); int text = side ? y + (h - 102) / 2 + 6 : end - 102, room = side ? h - 34 : text - y - 18, base = side ? end - 16 : text - 9, body = x + mw / 2; mid = ix + iw / 2; turnY = text + 82; flip = new int[]{ix, turnY, iw};
        for (int i = 0; i < 5; i++) g.fill(body - 48 + i * 6, base + i, body + 48 - i * 6, base + 1 + i, 0xFF000000 | Ui.mul(c, .5f - i * .08f)); SuitPreview.stacks(g, i -> s.pieces().get(i), body, y + 16 + room / 2 - 3, Math.min((room - 12) / 2.1f, mw / 1.5f), (System.currentTimeMillis() % 14000) / 14000f * 360);
        if (t != null) Ui.center(g, font, t.title(), mid, text, iw - 12, c, false); Ui.center(g, font, s.bay() == 0 ? s.dock() : Component.translatable("screen.exoarmors.suits.bay", s.dock(), s.bay()), mid, text + 11, iw - 12, Ui.DIM, false);
        long e = 0, em = 0, d = 0, dm = 0; for (ItemStack p : s.pieces()) if (p.getItem() instanceof ExoArmorItem a) { e += ExoArmorItem.energy(p); em += a.capacity(p); d += p.getMaxDamage() - p.getDamageValue(); dm += p.getMaxDamage(); }
        gauge(g, "rack.exoarmors.energy", em == 0 ? 0 : e / (float) em, ix + 8, text + 25, iw - 16, c); gauge(g, "rack.exoarmors.integrity", dm == 0 ? 0 : d / (float) dm, ix + 8, text + 38, iw - 16, 0x7ED87E);
        for (int i = 0; i < 4; i++) { ItemStack p = s.pieces().get(i); int px = mid - 42 + i * 22, py = text + 53; g.fill(px, py, px + 18, py + 18, p.isEmpty() ? 0xFF0B0F14 : 0xFF141A22); g.renderOutline(px, py, 18, 18, p.isEmpty() ? 0xFF1A2028 : Ui.LINE); if (!p.isEmpty()) g.renderItem(p, px + 1, py + 1); if (!p.isEmpty() && hover(mx, my, px, py, 18, 18)) tip = p; }
        for (int i = 0; i < 2; i++) { int bx = i == 0 ? ix + 6 : ix + iw - 20; boolean on = n > 1, o = on && hover(mx, my, bx, turnY, 14, 14); g.fill(bx, turnY, bx + 14, turnY + 14, o ? 0xFF1E2833 : 0xFF10151C); g.renderOutline(bx, turnY, 14, 14, o ? 0xFF000000 | c : Ui.LINE); g.drawString(font, i == 0 ? "<" : ">", bx + 5, turnY + 3, on ? o ? 0xFFFFFF : c : 0x3A444E, false); }
        Ui.center(g, font, Component.translatable("screen.exoarmors.suits.of", suitAt + 1, n), mid, turnY + 3, iw - 48, Ui.TEXT, false);
    }
    private void gauge(GuiGraphics g, String key, float f, int x, int y, int w, int c) { String v = Math.round(f * 100) + "%"; small(g, Component.translatable(key).getString(), x, y, 0xA8B4C0); small(g, v, x + w - font.width(v) * .75f, y, f < .2f ? Ui.BAD : Ui.TEXT); g.fill(x, y + 7, x + w, y + 10, 0xFF0A0E13); g.fill(x, y + 7, x + Math.round(w * f), y + 10, 0xFF000000 | (f < .2f ? 0xFF5A4A : c)); }
    /** Para testes: quantas armaduras a tela mostra, e se ha espaco para elas. */
    public String hangar() { return wide + " " + stored() + " " + suitAt; }

    private void research(GuiGraphics g, int mx, int my, int c) {
        int x = leftPos + TX, y = topPos + TY;
        animate(); g.fill(x, y, x + tw, y + th, 0xFF090D12); g.renderOutline(x - 1, y - 1, tw + 2, th + 2, Ui.LINE);
        g.enableScissor(x, y, x + tw, y + th); double unit = minecraft.getWindow().getGuiScale(); // daqui em diante, tudo em pixels da arvore, encostado nos pixels da tela
        g.pose().pushPose(); g.pose().translate(Math.round((cx() - camX * now) * unit) / unit, Math.round((cy() - camY * now) * unit) / unit, 0); g.pose().scale((float) now, (float) now, 1);
        int gap = now < .75 ? 32 : 16, l = (int) Math.floor(tx(x)) - 1, r = (int) Math.ceil(tx(x + tw)) + 1, t = (int) Math.floor(ty(y)) - 1, b = (int) Math.ceil(ty(y + th)) + 1;
        for (int i = Math.floorDiv(l, gap) * gap; i < r; i += gap) g.fill(i, t, i + 1, b, 0xFF0F151C); for (int i = Math.floorDiv(t, gap) * gap; i < b; i += gap) g.fill(l, i, r, i + 1, 0xFF0F151C);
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
            g.renderItem(new ItemStack(n.icon()), px + 3, py + 3); boolean seek = searching(), hot = found.contains(id); if (seek && hot) { g.renderOutline(px - 2, py - 2, 26, 26, 0xFF000000 | Ui.mul(0xFFFFFF, pulse)); g.renderOutline(px - 1, py - 1, 24, 24, 0xFF000000 | c); }
            if (seek ? !hot : !d && !a) { g.pose().pushPose(); g.pose().translate(0, 0, 200); g.fill(px + 1, py + 1, px + 21, py + 21, 0xB0090D12); g.pose().popPose(); }
        });
        g.pose().popPose(); if (now != 1) { String z = Math.round(now * 100) + "%"; g.pose().pushPose(); g.pose().translate(0, 0, 300); small(g, z, x + tw - 3 - font.width(z) * .75f, y + th - 8, Ui.DIM); g.pose().popPose(); } g.disableScissor();
        int dy = y + th + 5;
        ResearchNode n = node == null ? null : nodes.get(node);
        if (n == null) { g.drawWordWrap(font, Component.translatable("screen.exoarmors.research.hint"), x + 2, dy + 2, tw - 6, Ui.DIM); return; }
        g.drawString(font, ResearchNode.title(node), x + 2, dy, c, false);
        var lines = font.split(ResearchNode.desc(node), tw - 6);
        for (int i = 0; i < Math.min(2, lines.size()); i++) g.drawString(font, lines.get(i), x + 2, dy + 11 + i * 10, Ui.DIM, false);
        if (done(node)) { g.drawString(font, Component.translatable("screen.exoarmors.done"), x + 2, dy + 38, Ui.GOOD, false); return; }
        int cx = x + 2; boolean ok = available(node, n);
        int[] col = Hud.TIER;
        for (var k : n.cost()) { boolean e = data().data[k.tier()] >= k.amount(); ok &= e; if (hover(mx, my, cx, dy + 36, 70, 11)) dataTip = k.tier(); Component s = Component.translatable("screen.exoarmors.cost." + k.tier(), k.amount()); g.fill(cx, dy + 38, cx + 3, dy + 45, 0xFF000000 | col[k.tier()]); g.drawString(font, s, cx + 6, dy + 38, e ? Ui.TEXT : Ui.BAD, false); cx += font.width(s) + 14; }
        if (n.energy() > 0) { boolean e = menu.energy() >= n.energy(); ok &= e; g.drawString(font, Hud.fmt(n.energy()) + " FE", cx, dy + 38, e ? Ui.TEXT : Ui.BAD, false); }
        cx = x + 2;
        for (var i : n.items()) { ok &= ingredient(g, i, cx, dy + 49, mx, my); cx += 38; }
        if (n.server()) { boolean net = (menu.data.get(8) & 2) != 0; ok &= net; g.drawString(font, Component.translatable("screen.exoarmors.server.need"), x + tw - 4 - font.width(Component.translatable("screen.exoarmors.server.need")), dy + 38, net ? Ui.GOOD : Ui.BAD, false); }
        button(g, x + tw - 84, dy + 50, 84, Component.translatable("screen.exoarmors.unlock"), ok || minecraft.player.isCreative() && available(node, n), mx, my, c);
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
        g.fill(x, y, x + lw, y + lh, 0xFF090D12); g.renderOutline(x - 1, y - 1, lw + 2, lh + 2, Ui.LINE);
        g.enableScissor(x, y, x + lw, y + lh);
        if (listed.isEmpty()) g.drawCenteredString(font, Component.translatable("screen.exoarmors.search.none"), x + lw / 2, y + lh / 2 - 6, 0x55606C);
        for (int i = 0; i < listed.size(); i++) {
            int px = gx(i), py = gy(i), e = px + cell, f = py + cell; if (f < y || py > y + lh) continue; float in = (cell - 16 * grow) / 2;
            var r = listed.get(i); boolean un = open(chosen(r.id()).value());
            g.fill(px, py, e, f, r.id().equals(recipe) ? 0xFF000000 | Ui.mul(c, .4f) : hover(mx, my, px, py, cell, cell) ? 0xFF1E2833 : 0xFF141A22);
            g.pose().pushPose(); g.pose().translate(grow == 1 ? px + 1 : px + in, grow == 1 ? py + 1 : py + in, 0); g.pose().scale(grow, grow, 1); g.renderItem(r.value().result(), 0, 0); g.pose().popPose();
            if (!un) { g.pose().pushPose(); g.pose().translate(0, 0, 200); g.fill(px, py, e, f, 0xB8090D12); g.pose().popPose(); }
            if (hover(mx, my, px, py, cell, cell) && hover(mx, my, x, y, lw, lh)) tip = r.value().result();
        }
        if (most() > 0) { int bar = Math.max(12, lh * lh / (lh + most())), at = (lh - bar) * scroll / most(); g.fill(x + lw - 2, y + at, x + lw, y + at + bar, 0xFF000000 | Ui.mul(c, .7f)); }
        g.disableScissor(); queue(g, x, y + lh + 5, mx, my, c);
        var h = chosen(recipe); if (h == null) return; var same = groups.get(recipe); if (picking && same.size() > 1) { variants(g, same, x + lw + 6, y, mx, my, c); return; }
        AssemblyRecipe r = h.value(); int rx = x + lw + 6, box = 104 + up - Math.max(0, (r.ingredients().size() - 1) / 4 - 1) * 18, mid = rx + pw / 2, low = y + up; float size = Math.min(box / 104f, pw / 130f); // com tres linhas de ingredientes, a previa cede espaco
        g.fill(rx, y, rx + pw, y + box, 0xFF090D12); g.renderOutline(rx - 1, y - 1, pw + 2, box + 2, Ui.LINE);
        for (int i = 0; i < 5; i++) g.fill(mid - 48 + i * 6, y + box - 12 + i, mid + 48 - i * 6, y + box - 11 + i, 0xFF000000 | Ui.mul(c, .5f - i * .08f)); // plataforma
        preview(g, r.result(), mid, y + box / 2 - 2, size, pt);
        if (same.size() > 1) { // so quando ha o que escolher
            Component t = Component.translatable("screen.exoarmors.variant", same.indexOf(h) + 1, same.size()); int w = Math.min(152, font.width(t) + 10); pickBtn = new int[]{rx + pw - 2 - w, y + 2, w}; boolean o = hover(mx, my, pickBtn[0], y + 2, w, 13); g.pose().pushPose(); g.pose().translate(0, 0, 350);
            g.fill(pickBtn[0], y + 2, rx + pw - 2, y + 15, o ? 0xFF1E2833 : 0xF010151C); g.renderOutline(pickBtn[0], y + 2, w, 13, 0xFF000000 | (o ? c : Ui.mul(c, .6f))); Ui.center(g, font, t, pickBtn[0] + w / 2, y + 5, w - 6, o ? 0xFFFFFF : c, true); g.pose().popPose(); if (o) hint = List.of(Component.translatable("screen.exoarmors.variant.tip", source(h)), Component.translatable("screen.exoarmors.variant.tip2").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        Ui.left(g, font, r.result().getHoverName().getString() + (r.result().getCount() > 1 ? " x" + r.result().getCount() : ""), rx + 2, y + box + 5, pw - 2, c);
        boolean un = open(r);
        List<Assembler.Job> plan = un ? plan(h) : null; Set<Item> made = new HashSet<>(); if (plan != null) plan.forEach(j -> made.add(j.out().getItem()));
        for (int i = 0; i < r.ingredients().size(); i++) { boolean auto = Arrays.stream(r.ingredients().get(i).ingredient().getItems()).anyMatch(q -> made.contains(q.getItem())); ingredient(g, r.ingredients().get(i), rx + 2 + i % 4 * (pw / 4), y + box + 17 + i / 4 * 18, mx, my, auto); }
        Map<Item, Integer> ask = un && plan == null && !menu.craftable.isEmpty() && ExoConfig.get(ExoConfig.BENCH_ASKS) ? Assembler.missing(r, 1, menu.supply, pool, this::open, ExoConfig.get(ExoConfig.BENCH_AUTO_PARTS), menu.craftable) : null; boolean net = ask != null && !ask.isEmpty();
        long fe = r.energy(); int time = r.time(); if (plan != null) { fe = 0; time = 0; for (var j : plan) { fe += j.energy(); time += j.time(); } }
        g.drawString(font, Hud.fmt(fe) + " FE   " + time / 20 + "s", rx + 2, low + 160, Ui.DIM, false);
        if (!un) g.drawString(font, Component.translatable("screen.exoarmors.needs", ResearchNode.title(r.research().get())), rx + 2, low + 171, Ui.BAD, false);
        else if (plan != null && plan.size() > 1) g.drawString(font, Component.translatable("screen.exoarmors.steps", plan.size() - 1), rx + 2, low + 171, 0xE8D27A, false);
        else if (net) Ui.left(g, font, Component.translatable("screen.exoarmors.ask", ask.values().stream().mapToInt(Integer::intValue).sum()).getString(), rx + 2, low + 171, pw - 2, 0x54C8FF);
        boolean room = menu.queue.size() < BenchBlockEntity.MAX_ORDERS, armor = r.result().getItem() instanceof ExoArmorItem;
        suitBtn = null; int bw = Math.round(pw * .4f), aw = pw - bw - 4, bx = rx + pw - bw;
        if (armor) { button(g, rx, low + 184, aw, Component.translatable("screen.exoarmors.suit"), un && room && (r.station() == 0 || (menu.data.get(8) & (r.station() == 1 ? 4 : 8)) != 0), mx, my, 0x8696A6); suitBtn = btn; btn = null; if (hover(mx, my, rx, low + 184, aw, 16)) hint = List.of(Component.translatable("screen.exoarmors.suit.tip")); }
        int need = r.station(), flags = menu.data.get(8); boolean fab = need == 0 || (flags & (need == 1 ? 4 : 8)) != 0; if (un && !fab) { g.fill(rx + 2, low + 170, rx + pw, low + 181, 0xF20C1016); Ui.left(g, font, Component.translatable("screen.exoarmors.station." + need).getString(), rx + 2, low + 171, pw - 2, Ui.BAD); }
        else if (fab && need > 0 && hover(mx, my, rx, y, pw, box)) hint = List.of(Component.translatable("screen.exoarmors.station.ok"));
        if (un) un = fab;
        button(g, bx, low + 184, bw, Component.translatable(net ? "screen.exoarmors.build.ask" : "screen.exoarmors.build"), un && room && (plan != null || net || minecraft.player.isCreative()), mx, my, c);
        if (!armor && hover(mx, my, bx, low + 184, bw, 16)) hint = List.of(Component.translatable("screen.exoarmors.build.tip"));
    }
    private int[] suitBtn; private List<Component> hint = List.of();
    private boolean open(AssemblyRecipe r) { return r.research().map(q -> Research.unlocked(minecraft.player, q)).orElse(true); }
    /** O mesmo planejamento do servidor, refeito poucas vezes por segundo. */
    private List<Assembler.Job> plan; private List<AssemblyRecipe> pool = List.of(); private long planAt; private ResourceLocation planOf;
    private List<Assembler.Job> plan(RecipeHolder<AssemblyRecipe> h) {
        if (!h.id().equals(planOf) || System.currentTimeMillis() - planAt > 300) { planOf = h.id(); planAt = System.currentTimeMillis(); plan = Assembler.plan(h.value(), 1, new HashMap<>(menu.supply), pool = Variants.plans(minecraft.level, data()), this::open, ExoConfig.get(ExoConfig.BENCH_AUTO_PARTS)); }
        return plan;
    }
    /** Fila: o primeiro pedido mostra o andamento; clicar cancela e devolve os materiais. */
    private void queue(GuiGraphics g, int x, int y, int mx, int my, int c) {
        qy = y; g.fill(x, y, x + qw, y + qr * qs + 5, 0xFF090D12); g.renderOutline(x - 1, y - 1, qw + 2, qr * qs + 7, Ui.LINE); int box = qs - 2, in = (box - 16) / 2;
        for (int i = 0; i < BenchBlockEntity.MAX_ORDERS; i++) {
            int px = qx(i), py = qy(i); g.fill(px, py, px + box, py + box, 0xFF10151C);
            if (i >= menu.queue.size()) continue;
            Net.Step s = menu.queue.get(i); boolean o = hover(mx, my, px, py, box, box); g.fill(px, py, px + box, py + box, o ? 0xFF3A1E1C : 0xFF1A222C); g.renderItem(s.out(), px + in, py + in); g.renderItemDecorations(font, s.out(), px + in, py + in);
            if (s.jobs() == 0) { g.pose().pushPose(); g.pose().translate(0, 0, 210); g.fill(px, py, px + box, py + box, 0x90090D12); int dot = (int) (System.currentTimeMillis() / 300 % 3); for (int k = 0; k < 3; k++) g.fill(px + box / 2 - 4 + k * 4, py + box - 5, px + box / 2 - 2 + k * 4, py + box - 3, k == dot ? 0xFF54C8FF : 0xFF2A4658); g.pose().popPose(); }
            if (i == 0 && s.jobs() > 0 && menu.data.get(5) > 0) { g.pose().pushPose(); g.pose().translate(0, 0, 210); g.fill(px, py + box - 2, px + box, py + box, 0xFF0A0E13); g.fill(px, py + box - 2, px + box * menu.data.get(4) / menu.data.get(5), py + box, 0xFF000000 | c); g.pose().popPose(); }
            if (o) hint = List.of(s.out().getHoverName(), (s.jobs() == 0 ? Component.translatable("screen.exoarmors.queue.net") : Component.translatable("screen.exoarmors.queue.steps", s.jobs())).withStyle(net.minecraft.ChatFormatting.GRAY), Component.translatable("screen.exoarmors.queue.cancel").withColor(0xFF6B5A));
        }
        if (menu.queue.isEmpty()) g.drawCenteredString(font, Component.translatable("screen.exoarmors.queue"), x + qw / 2, y + qr * qs / 2 - 2, 0x55606C);
    }

    private void preview(GuiGraphics g, ItemStack s, int x, int y, float size, float pt) {
        float a = (System.currentTimeMillis() % 12000) / 12000f * 360;
        PoseStack ps = g.pose();
        ps.pushPose(); ps.translate(x, y, 150); ps.scale(size, size, size);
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
        Ui.center(g, font, t, x + w / 2, y + 4, w - 6, on ? 0xFFFFFF : 0x55606C, true);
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
            int more = dev.exoarmors.item.DataCollectorItem.percent(); if (more > 0) l.add(line("collector", more));
        }
        return l;
    }
    private static Component line(String k, Object... a) { return Component.translatable("screen.exoarmors.source." + k, a); }
    private void helpPanel(GuiGraphics g) {
        int x = leftPos + TX, y = topPos + TY, yy = y + 6, all = imageHeight - 26;
        g.fill(x, y, x + tw, y + all, 0xFF090D12); g.renderOutline(x - 1, y - 1, tw + 2, all + 2, 0xFF4A4530);
        // encolhe o bastante para tudo caber na caixa, em qualquer idioma
        List<List<net.minecraft.util.FormattedCharSequence>> text = new ArrayList<>(); int tall = 0;
        for (int t = 0; t < 2; t++) { var q = font.split(Component.translatable("screen.exoarmors.help.desc." + t + (t == 0 && ExoConfig.get(ExoConfig.COLLECTOR_REQUIRED) ? ".collector" : "")), tw - 24); text.add(q); tall += 24 + 10 * q.size() + 11 * sources(t * 2).size(); }
        float k = Math.min(1, (all - 8f) / (tall - 9)); g.pose().pushPose(); g.pose().translate(x, yy, 0); g.pose().scale(k, k, 1); g.pose().translate(-x, -yy, 0);
        for (int t = 0; t < 2; t++) { // campo; depois as MKs, que funcionam todas do mesmo jeito
            int c = Hud.TIER[t];
            g.fill(x + 6, yy, x + 9, yy + 9, 0xFF000000 | c); g.drawString(font, Component.translatable("screen.exoarmors.help.title." + t), x + 14, yy + 1, c, false); yy += 13;
            for (var q : text.get(t)) { g.drawString(font, q, x + 14, yy, Ui.DIM, false); yy += 10; }
            yy += 2;
            for (Component s : sources(t * 2)) { g.drawString(font, s, x + 18, yy, Ui.TEXT, false); yy += 11; }
            yy += 9;
        }
        g.pose().popPose();
    }

    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {}
    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        menu.showSlots = tab == 2 && !book && !help && (wide || !swap); tip = ItemStack.EMPTY; btn = suitBtn = pickBtn = null; dataTip = -1; hint = List.of();
        super.render(g, mx, my, pt);
        if (tab == 2 && !book && !help && searching()) for (var s : menu.slots) if (s.isActive()) { boolean ok = s.hasItem() && hit(QUERY[2], s.getItem()); g.pose().pushPose(); g.pose().translate(0, 0, 310); if (ok) g.renderOutline(leftPos + s.x - 1, topPos + s.y - 1, 18, 18, 0xFF000000 | accent()); else g.fill(leftPos + s.x, topPos + s.y, leftPos + s.x + 16, topPos + s.y + 16, 0xC0090D12); g.pose().popPose(); }
        renderTooltip(g, mx, my);
        if (dataTip >= 0) {
            List<Component> l = new ArrayList<>(); l.add(Component.translatable("screen.exoarmors.tier.long." + dataTip).withColor(Hud.TIER[dataTip])); l.add(Component.translatable("screen.exoarmors.tip." + Math.min(1, dataTip) + (dataTip == 0 && ExoConfig.get(ExoConfig.COLLECTOR_REQUIRED) ? ".collector" : ""), "MK" + dataTip).withStyle(net.minecraft.ChatFormatting.GRAY)); l.addAll(sources(dataTip));
            g.renderComponentTooltip(font, l, mx, my);
        } else if (book && !guide.tip.isEmpty()) g.renderTooltip(font, guide.tip, mx, my);
        else if (!hint.isEmpty()) g.renderComponentTooltip(font, hint, mx, my);
        else if (!tip.isEmpty()) g.renderTooltip(font, tip, mx, my);
        else if (tab == 0 && !help && !book && inTree(mx, my)) nodes.forEach((id, n) -> { if (onNode(n, mx, my)) g.renderTooltip(font, ResearchNode.title(id), mx, my); });
    }

    // ------------------------------------------------------------------ entrada
    private static boolean hover(double mx, double my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    private boolean inTree(double mx, double my) { return hover(mx, my, leftPos + TX, topPos + TY, tw, th); }
    private void click() { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.3f)); }

    @Override public boolean mouseClicked(double mx, double my, int b) {
        if (find.visible && hover(mx, my, leftPos + imageWidth - 180, topPos + 4, 154, 13)) { if (b == 1) find.setValue(""); setFocused(find); find.setFocused(true); find.mouseClicked(Mth.clamp(mx, find.getX(), find.getX() + 117), find.getY() + 1, 0); return true; } find.setFocused(false); setFocused(null);
        if (!book) for (int i = 0; i < 3; i++) if (hover(mx, my, leftPos + 6, tabY(i), sw, tabH())) { tab(i); help = book = false; menu.showSlots = i == 2; click(); return true; }
        if (!book && hover(mx, my, leftPos + 6, dataY(4), sw + 2, 13)) { help = !help; book = false; menu.showSlots = tab == 2 && !help; click(); return true; }
        if (hover(mx, my, leftPos + imageWidth - 20, topPos + 4, 13, 13)) { book = !book; help = false; menu.showSlots = tab == 2 && !book; click(); return true; }
        if (book) { if (guide.click(mx, my)) click(); return true; }
        if (help) return true;
        if (tab == 2 && !wide && hover(mx, my, leftPos + imageWidth - 26, topPos + imageHeight - 26, 18, 18)) { swap = !swap; click(); return true; }
        if (tab == 2 && (wide || swap) && stored() > 1 && hover(mx, my, flip[0], flip[1], flip[2], 14)) { if (mx < flip[0] + 24) suitAt--; else if (mx >= flip[0] + flip[2] - 24) suitAt++; else return true; click(); return true; }
        if (tab == 2 && !wide && swap) return true;
        if (tab == 2 && (wide ? hover(mx, my, leftPos + TX, toggleY, SW, topPos + imageHeight - 6 - 108 - 6 - toggleY) : hover(mx, my, leftPos + sx + 298, topPos + sy + 104, 64, 34))) { PacketDistributor.sendToServer(new Net.BenchAction(Net.BenchAction.TO_DOCK, ExoArmors.id("dock"), 0)); click(); return true; }
        if (tab == 1 && picking && hover(mx, my, leftPos + TX + lw + 6, topPos + TY, pw, imageHeight - 26)) {
            var l = groups.get(recipe); for (int i = 0; l != null && i < Math.min(rows(), l.size()); i++) if (i + pickAt < l.size() && hover(mx, my, leftPos + TX + lw + 8, topPos + TY + 15 + i * ROW, pw - 4, ROW - 2)) { ResourceLocation id = l.get(i + pickAt).id(); Variants.pick(minecraft.level, data(), id); PacketDistributor.sendToServer(new Net.BenchAction(Net.BenchAction.PICK, id, 0)); picking = false; click(); } return true;
        }
        if (tab == 1 && pickBtn != null && hover(mx, my, pickBtn[0], pickBtn[1], pickBtn[2], 13)) { choose(true); click(); return true; }
        if (tab == 1 && suitBtn != null && hover(mx, my, suitBtn[0], suitBtn[1], suitBtn[2], 16)) { PacketDistributor.sendToServer(new Net.BenchAction(Net.BenchAction.SUIT, recipe, 0)); click(); return true; }
        if (tab == 1 || tab == 2 && wide) for (int i = 0; i < menu.queue.size(); i++) if (hover(mx, my, qx(i), qy(i), qs - 2, qs - 2)) { PacketDistributor.sendToServer(new Net.BenchAction(Net.BenchAction.CANCEL, ExoArmors.id("queue"), i)); click(); return true; }
        if (btn != null && hover(mx, my, btn[0], btn[1], btn[2], 16)) {
            PacketDistributor.sendToServer(new Net.BenchAction(tab == 0 ? Net.BenchAction.RESEARCH : Net.BenchAction.CRAFT, tab == 0 ? node : chosen(recipe).id(), hasShiftDown() ? 5 : 1)); click(); return true;
        }
        if (tab == 0 && inTree(mx, my)) { for (var e : nodes.entrySet()) if (onNode(e.getValue(), mx, my)) { node = e.getKey(); click(); } return true; }
        if (tab == 1 && hover(mx, my, leftPos + TX, topPos + TY, lw, lh)) {
            for (int i = 0; i < listed.size(); i++) if (hover(mx, my, gx(i), gy(i), cell, cell)) { recipe = listed.get(i).id(); picking = false; click(); }
            return true;
        }
        return super.mouseClicked(mx, my, b);
    }
    @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        if (!book && tab == 0 && inTree(mx, my)) { now = zoom; camX -= dx / now; camY -= dy / now; settle(); return true; }
        return super.mouseDragged(mx, my, b, dx, dy);
    }
    @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (book) { guide.scroll(mx, v); return true; }
        if (tab == 0 && !help && inTree(mx, my)) {
            if (hasShiftDown() || h != 0 && v == 0) { camX -= (v + h) * 32 / now; settle(); return true; } double[] l = steps(); double to = zoom; if (v > 0) { for (double d : l) if (d > zoom + .001) { to = d; break; } } else for (double d : l) if (d < zoom - .001) to = d;
            if (v != 0 && to != zoom) { ax = tx(mx); ay = ty(my); ox = mx - cx(); oy = my - cy(); zoom = to; } return true;
        }
        if (tab == 2 && (wide || swap) && stored() > 1 && v != 0 && mx >= (wide ? leftPos + TX + SW : leftPos + TX)) { suitAt -= (int) Math.signum(v); return true; }
        if (tab == 1 && picking && mx >= leftPos + TX + lw + 6) { pickAt -= (int) Math.signum(v); return true; }
        if (tab == 1) { scroll = Mth.clamp((int) (scroll - v * (cell + 2)), 0, most()); return true; }
        return super.mouseScrolled(mx, my, h, v);
    }
}
