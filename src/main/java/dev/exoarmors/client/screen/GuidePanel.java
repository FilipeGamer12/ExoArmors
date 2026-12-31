package dev.exoarmors.client.screen;

import dev.exoarmors.*;
import dev.exoarmors.client.ClientEvents;
import dev.exoarmors.data.*;
import dev.exoarmors.item.ModuleItem;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.client.gui.*;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.*;
import net.minecraft.util.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ItemLike;
import net.neoforged.fml.ModList;

/** Guia do mod dentro da bancada: capitulos a esquerda, texto a direita. Os numeros vem da configuracao em uso. */
final class GuidePanel {
    private record Page(String id, Supplier<ItemStack> icon, Object... args) {
        Component title() { return Component.translatable("guide.exoarmors." + id); }
    }
    private static ItemStack of(ItemLike i) { return new ItemStack(i); }
    private static Component key(net.minecraft.client.KeyMapping k) { return k.getTranslatedKeyMessage(); }
    private static Object cfg(net.neoforged.neoforge.common.ModConfigSpec.ConfigValue<? extends Number> v, double div) { double d = ExoConfig.get(v).doubleValue() / div; return d == Math.rint(d) ? String.format("%,d", (long) d) : String.format("%.1f", d); }
    private final List<Line> lines = new ArrayList<>(); private final List<Page> pages = pages(); // nesta ordem: pages() preenche lines
    /** Para testes: posicao de um capitulo. */
    int find(String id) { for (int i = 0; i < pages.size(); i++) if (pages.get(i).id.equals(id)) return i; return 0; }
    private static int page; private static int scroll; private int max;
    private int px, py, pw, ph; ItemStack tip = ItemStack.EMPTY;

    private static Page page(String id, ItemLike icon, Object... a) { return new Page(id, () -> of(icon), a); }
    private static final int LIST = 122, ROW = 16, HEAD = 15; private record Line(String group, int page) {}
    private static int listAt;
    /** Capitulos agrupados: do comeco do jogo ao que depende de outros mods. */
    private List<Page> pages() {
        var suits = Reg.SUITS; var chest = ArmorItem.Type.CHESTPLATE; List<Page> l = new ArrayList<>();
        group(l, "basics", page("start", Reg.BENCH.get()), page("data", Reg.DATA_COLLECTOR.get(), dev.exoarmors.item.DataCollectorItem.percent()), page("bench", Items.CRAFTING_TABLE, dev.exoarmors.block.BenchBlockEntity.MAX_ORDERS), page("controls", Items.LEVER, key(ClientEvents.MENU), key(ClientEvents.USE), key(ClientEvents.CALL), key(ClientEvents.CONFIG)));
        group(l, "power", page("energy", Reg.GENERATOR.get(), cfg(ExoConfig.GENERATOR_RATE, 1), cfg(ExoConfig.CABLE_RATE, 1)), page("generators", Reg.GENERATORS.get(1).get(), cfg(ExoConfig.GENERATOR_RATES[0], 1), cfg(ExoConfig.GENERATOR_RATES[1], 1), cfg(ExoConfig.GENERATOR_RATES[2], 1), cfg(ExoConfig.GENERATOR_RATES[3], 1)), page("network", Reg.CABLE.get(), cfg(ExoConfig.CABLE_RATE, 1)));
        group(l, "suits", page("mk1", suits.get(SuitType.MK1).get(chest).get(), key(ClientEvents.CALL)), page("mk15", suits.get(SuitType.MK15).get(chest).get(), key(ClientEvents.USE), cfg(ExoConfig.MOLE_HEAT, 1), cfg(ExoConfig.VEIN_MAX, 1), cfg(ExoConfig.ZIP_COUNT, 1), cfg(ExoConfig.ZIP_RANGE, 1), cfg(ExoConfig.SEISMIC_RANGE, 1)), page("mk2", suits.get(SuitType.MK2).get(chest).get(), cfg(ExoConfig.BEAM_CHARGE_TICKS, 20)), page("mk25", Reg.SUITCASE.get(), key(ClientEvents.CALL), cfg(ExoConfig.CASE_CELL, 1000), cfg(ExoConfig.RESCUE_WAIT, 1200)), page("mk26", suits.get(SuitType.MK26).get(chest).get(), cfg(ExoConfig.SONAR_RANGE, 1), cfg(ExoConfig.DEEP_CEILING, 1), cfg(ExoConfig.of(SuitType.MK26).air, 60), cfg(ExoConfig.of(SuitType.MK26).flightSpeed, 1 / 72d)), page("mk3", suits.get(SuitType.MK3).get(chest).get(), key(ClientEvents.CALL), cfg(ExoConfig.BEAM3_CHARGE, 20), cfg(ExoConfig.DRONE_ORBIT, 1)), page("mk36", suits.get(SuitType.MK36).get(chest).get(), key(ClientEvents.USE), cfg(ExoConfig.BUILD_MAX, 1), cfg(ExoConfig.BUILD_REACH, 1)), page("mk4", Reg.NANO_CORE.get(), key(ClientEvents.CALL), cfg(ExoConfig.RESCUE_WAIT, 1200)));
        group(l, "docks", page("rack", Reg.RACK.get()), page("dock", Reg.DOCK.get(), cfg(ExoConfig.MAX_DOCKS, 1), key(ClientEvents.CALL)), page("nanodock", Reg.NANO_DOCK.get()), page("editor", Reg.NANO_BRAIN.get()), page("fab", Reg.FAB.get()));
        group(l, "systems", page("shield", Items.SHIELD, cfg(ExoConfig.SHIELD_LIMIT, 1), cfg(ExoConfig.SHIELD_WINDOW, 20), cfg(ExoConfig.SHIELD_RESTORE, 20)), page("armor", Items.IRON_CHESTPLATE, key(ClientEvents.USE), key(ClientEvents.MENU), key(ClientEvents.CALL), key(ClientEvents.CONFIG)), page("vision", Items.BLAZE_POWDER), page("modules", Reg.MODULE.get(SuitModule.BATTERY).get()), page("reactors", Reg.MODULE.get(SuitModule.FISSION).get(), cfg(ExoConfig.MODULES.get(SuitModule.FISSION).power, 1), cfg(ExoConfig.ROD_TICKS, 1200), cfg(ExoConfig.MODULES.get(SuitModule.FUSION).power, 1), key(ClientEvents.CONFIG)), page("jervis", Reg.MODULE.get(SuitModule.JERVIS).get(), key(ClientEvents.JERVIS)), page("server", Reg.SERVER.get(), cfg(ExoConfig.JERVIS_RANGE, 1), cfg(ExoConfig.SERVER_COST, 1)));
        group(l, "extra", page("space", Reg.MODULE.get(SuitModule.LIFE_SUPPORT).get()), page("air", Items.WATER_BUCKET, cfg(ExoConfig.of(SuitType.MK15).air, 1), cfg(ExoConfig.of(SuitType.MK2).air, 60), cfg(ExoConfig.of(SuitType.MK4).air, 60), cfg(ExoConfig.of(SuitType.MK26).air, 60)), page("compat", Items.COMPARATOR)); return l;
    }
    private void group(List<Page> l, String name, Page... p) { lines.add(new Line(name, -1)); for (Page q : p) { lines.add(new Line(name, l.size())); l.add(q); } }
    /** Percorre a lista visivel: linha e altura na tela. */
    private void rows(java.util.function.BiConsumer<Line, Integer> f) { int y = py + 4 - listAt; for (Line q : lines) { f.accept(q, y); y += q.page < 0 ? HEAD : ROW; } }
    private int tall() { int h = 8; for (Line q : lines) h += q.page < 0 ? HEAD : ROW; return h; }
    void open(int i) { page = Mth.clamp(i, 0, pages.size() - 1); scroll = 0; reveal = true; } private boolean reveal;

    void draw(GuiGraphics g, Font f, int x, int y, int w, int h, int c, int mx, int my) {
        px = x; py = y; pw = w; ph = h; tip = ItemStack.EMPTY;
        g.fill(x, y, x + w, y + h, 0xFF090D12); g.renderOutline(x - 1, y - 1, w + 2, h + 2, Ui.LINE);
        if (reveal) { reveal = false; int[] at = {0}; rows((q, ry) -> { if (q.page == page) at[0] = ry; }); if (at[0] < y + 18) listAt -= y + 18 - at[0]; else if (at[0] > y + h - ROW - 4) listAt += at[0] - (y + h - ROW - 4); }
        listAt = Mth.clamp(listAt, 0, Math.max(0, tall() - h)); g.enableScissor(x, y, x + LIST, y + h);
        rows((q, ry) -> {
            if (ry < y - ROW || ry > y + h) return; if (q.page < 0) { String t = Component.translatable("guide.exoarmors.group." + q.group).getString().toUpperCase(Locale.ROOT); g.pose().pushPose(); g.pose().translate(x + 6, ry + 5, 0); g.pose().scale(.75f, .75f, 1); g.drawString(f, t, 0, 0, c, false); g.pose().popPose(); g.fill(x + 10 + (int) (f.width(t) * .75f), ry + 8, x + LIST - 8, ry + 9, 0xFF000000 | Ui.mul(c, .35f)); return; }
            boolean on = q.page == page, o = in(mx, my, x + 3, ry, LIST - 9, ROW - 1) && my >= y && my < y + h; g.fill(x + 3, ry, x + LIST - 6, ry + ROW - 1, on ? 0xFF1E2833 : o ? 0xFF141C25 : 0xFF0C1117); if (on) g.fill(x + 3, ry, x + 5, ry + ROW - 1, 0xFF000000 | c);
            g.pose().pushPose(); g.pose().translate(x + 8, ry + 1.5f, 0); g.pose().scale(.75f, .75f, 1); g.renderItem(pages.get(q.page).icon.get(), 0, 0); g.pose().popPose();
            String t = pages.get(q.page).title().getString(); float k = Math.min(1, (LIST - 34f) / f.width(t)); g.pose().pushPose(); g.pose().translate(x + 24, ry + (ROW - 1) / 2f - 4 * k + .5f, 0); g.pose().scale(k, k, 1); g.drawString(f, t, 0, 0, on || o ? 0xFFFFFF : 0xB4C0CC, false); g.pose().popPose();
        });
        g.disableScissor(); int all = tall(); if (all > h) { int bar = Math.max(14, h * h / all), at = y + (h - bar) * listAt / (all - h); g.fill(x + LIST - 4, y, x + LIST - 2, y + h, 0xFF141A22); g.fill(x + LIST - 4, at, x + LIST - 2, at + bar, 0xFF000000 | Ui.mul(c, .7f)); }
        Page p = pages.get(page); int tx = x + LIST + 8, tw = w - LIST - 18, ty = y + 6;
        g.fill(x + LIST, y, x + LIST + 1, y + h, Ui.LINE);
        g.renderItem(p.icon.get(), tx, ty - 1); g.drawString(f, p.title(), tx + 21, ty + 4, c, false); g.fill(tx, ty + 18, tx + tw, ty + 19, 0xFF000000 | Ui.mul(c, .4f));
        int top = ty + 24, bottom = y + h - 4, yy = top - scroll;
        g.enableScissor(tx - 2, top, x + w - 1, bottom);
        for (String par : Language.getInstance().getOrDefault("guide.exoarmors." + p.id + ".text").split("\n")) { // "- " no inicio vira marcador
            boolean dot = par.startsWith("- "); String raw = dot ? par.substring(2) : par; int in = dot ? 8 : 0;
            var lines = f.split(Component.literal(fill(raw, p.args)), tw - in);
            if (dot) g.fill(tx + 1, yy + 3, tx + 4, yy + 6, 0xFF000000 | c);
            for (FormattedCharSequence q : lines) { g.drawString(f, q, tx + in, yy, dot ? 0xC4D0DC : Ui.TEXT, false); yy += 10; }
            yy += 4;
        }
        if (p.id.equals("modules") || p.id.equals("space")) for (SuitModule m : SuitModule.values()) { // ficha de cada modulo, direto do registro
            if (p.id.equals("space") && !Set.of(SuitModule.LIFE_SUPPORT, SuitModule.THERMAL, SuitModule.FILTER, SuitModule.GRAVITY, SuitModule.SOLAR).contains(m)) continue;
            ItemStack s = of(Reg.MODULE.get(m).get()); g.renderItem(s, tx, yy); if (in(mx, my, tx, yy, 16, 16) && my > top && my < bottom) tip = s;
            g.drawString(f, s.getHoverName(), tx + 20, yy, m.color, false); int k = yy + 10;
            for (Component d : ModuleItem.describe(m)) for (var q : f.split(Component.literal(d.getString()), tw - 20)) { g.drawString(f, q, tx + 20, k, Ui.DIM, false); k += 10; }
            yy = Math.max(k, yy + 18) + 4;
        }
        if (ModList.get().isLoaded("ponder") && PONDER.contains(p.id)) for (var q : f.split(Component.translatable("guide.exoarmors.ponder"), tw)) { g.drawString(f, q, tx, yy, 0xE8D27A, false); yy += 10; }
        g.disableScissor();
        max = Math.max(0, yy + scroll - bottom); scroll = Math.min(scroll, max);
        if (max > 0) { int len = bottom - top, bar = Math.max(12, len * len / (len + max)), at = top + (len - bar) * scroll / max; g.fill(x + w - 5, top, x + w - 3, bottom, 0xFF141A22); g.fill(x + w - 5, at, x + w - 3, at + bar, 0xFF000000 | Ui.mul(c, .8f)); }
    }
    /** Capitulos cujo bloco tem cena do Ponder. */
    private static final Set<String> PONDER = Set.of("bench", "energy", "rack", "dock", "network", "nanodock", "editor");
    private static String fill(String s, Object[] a) { for (int i = 0; i < a.length; i++) s = s.replace("{" + i + "}", a[i] instanceof Component c ? c.getString() : String.valueOf(a[i])); return s; }
    private static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    boolean click(double mx, double my) { boolean[] hit = {false}; if (my >= py && my < py + ph) rows((q, ry) -> { if (q.page >= 0 && !hit[0] && in(mx, my, px + 3, ry, LIST - 9, ROW - 1)) { hit[0] = true; page = q.page; scroll = 0; } }); return hit[0]; }
    void scroll(double mx, double v) { if (mx < px + LIST) listAt = Mth.clamp((int) (listAt - v * 20), 0, Math.max(0, tall() - ph)); else scroll = Mth.clamp((int) (scroll - v * 20), 0, max); }
}
