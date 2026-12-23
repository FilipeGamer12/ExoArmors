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
    private final List<Page> pages = pages(); private static int page; private static int scroll; private int max;
    private int px, py, pw, ph; ItemStack tip = ItemStack.EMPTY;

    private static List<Page> pages() {
        var suits = Reg.SUITS; var chest = ArmorItem.Type.CHESTPLATE;
        List<Page> l = new ArrayList<>(List.of(
            new Page("start", () -> of(Reg.BENCH.get())),
            new Page("data", () -> of(Items.EXPERIENCE_BOTTLE)),
            new Page("bench", () -> of(Items.CRAFTING_TABLE), dev.exoarmors.block.BenchBlockEntity.MAX_ORDERS),
            new Page("energy", () -> of(Reg.GENERATOR.get()), cfg(ExoConfig.GENERATOR_RATE, 1), cfg(ExoConfig.LINK_RATE, 1)),
            new Page("controls", () -> of(Items.LEVER), key(ClientEvents.MENU), key(ClientEvents.USE), key(ClientEvents.CALL)),
            new Page("mk1", () -> of(suits.get(SuitType.MK1).get(chest).get())),
            new Page("mk2", () -> of(suits.get(SuitType.MK2).get(chest).get()), cfg(ExoConfig.BEAM_CHARGE_TICKS, 20)),
            new Page("mk3", () -> of(suits.get(SuitType.MK3).get(chest).get()), key(ClientEvents.CALL), cfg(ExoConfig.BEAM3_CHARGE, 20)),
            new Page("shield", () -> of(Items.SHIELD), cfg(ExoConfig.SHIELD_LIMIT, 1), cfg(ExoConfig.SHIELD_WINDOW, 20), cfg(ExoConfig.SHIELD_RESTORE, 20)),
            new Page("rack", () -> of(Reg.RACK.get())),
            new Page("dock", () -> of(Reg.DOCK.get()), cfg(ExoConfig.MAX_DOCKS, 1)),
            new Page("network", () -> of(Reg.COUPLER.get())),
            new Page("modules", () -> of(Reg.MODULE.get(SuitModule.BATTERY).get())),
            new Page("space", () -> of(Reg.MODULE.get(SuitModule.LIFE_SUPPORT).get())),
            new Page("compat", () -> of(Items.COMPARATOR))));
        return l;
    }
    void open(int i) { page = Mth.clamp(i, 0, pages.size() - 1); scroll = 0; }

    void draw(GuiGraphics g, Font f, int x, int y, int w, int h, int c, int mx, int my) {
        px = x; py = y; pw = w; ph = h; tip = ItemStack.EMPTY;
        g.fill(x, y, x + w, y + h, 0xFF090D12); g.renderOutline(x - 1, y - 1, w + 2, h + 2, Ui.LINE);
        for (int i = 0; i < pages.size(); i++) {
            int ry = y + 3 + i * 13; boolean on = i == page, o = in(mx, my, x + 2, ry, 84, 12);
            g.fill(x + 2, ry, x + 86, ry + 12, on ? 0xFF1E2833 : o ? 0xFF141C25 : 0xFF0C1117); if (on) g.fill(x + 2, ry, x + 4, ry + 12, 0xFF000000 | c);
            String t = pages.get(i).title().getString(); float k = Math.min(1, 74f / f.width(t)); g.pose().pushPose(); g.pose().translate(x + 8, ry + 2 + (1 - k) * 4, 0); g.pose().scale(k, k, 1); g.drawString(f, t, 0, 0, on ? Ui.TEXT : Ui.DIM, false); g.pose().popPose();
        }
        Page p = pages.get(page); int tx = x + 94, tw = w - 104, ty = y + 6;
        g.fill(x + 89, y, x + 90, y + h, Ui.LINE);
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
    private static final Set<String> PONDER = Set.of("bench", "energy", "rack", "dock", "network");
    private static String fill(String s, Object[] a) { for (int i = 0; i < a.length; i++) s = s.replace("{" + i + "}", a[i] instanceof Component c ? c.getString() : String.valueOf(a[i])); return s; }
    private static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    boolean click(double mx, double my) { for (int i = 0; i < pages.size(); i++) if (in(mx, my, px + 2, py + 3 + i * 13, 84, 12)) { open(i); return true; } return false; }
    void scroll(double v) { scroll = Mth.clamp((int) (scroll - v * 20), 0, max); }
}
