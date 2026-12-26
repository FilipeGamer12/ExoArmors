package dev.exoarmors.devtest;

import static dev.exoarmors.devtest.DevTest.*;
import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.client.*;
import dev.exoarmors.client.screen.*;
import dev.exoarmors.data.*;
import dev.exoarmors.item.*;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 150 a 153: as telas em espanhol, frances, russo e ingles. Mede o que transborda das caixas ou se sobrepoe. */
final class DevLang {
    private static final String CODE = Map.of("150", "es_es", "151", "fr_fr", "152", "ru_ru", "153", "en_us").getOrDefault(PART, "en_us");
    private record Box(float x0, float y0, float x1, float y1, String text) { float area() { return (x1 - x0) * (y1 - y0); } boolean has(float x, float y) { return x >= x0 && x <= x1 && y >= y0 && y <= y1; } }
    /** Desenha de verdade e anota onde ficou cada texto e cada caixa. */
    private static final class Rec extends GuiGraphics {
        final List<Box> texts = new ArrayList<>(), boxes = new ArrayList<>(); Rec() { super(mc, mc.renderBuffers().bufferSource()); }
        private Box at(float x0, float y0, float x1, float y1, String s) { Matrix4f m = pose().last().pose(); Vector3f a = m.transformPosition(new Vector3f(x0, y0, 0)), b = m.transformPosition(new Vector3f(x1, y1, 0)); return new Box(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.max(a.x, b.x), Math.max(a.y, b.y), s); }
        private void note(int w, float x, float y, String s) { if (!s.isBlank()) texts.add(at(x, y, x + w - 1, y + 7, s)); }
        @Override public int drawString(Font f, String s, float x, float y, int c, boolean sh) { if (s != null) note(f.width(s), x, y, s); return super.drawString(f, s, x, y, c, sh); }
        @Override public int drawString(Font f, FormattedCharSequence s, float x, float y, int c, boolean sh) { StringBuilder b = new StringBuilder(); s.accept((i, st, k) -> { b.appendCodePoint(k); return true; }); note(f.width(s), x, y, b.toString()); return super.drawString(f, s, x, y, c, sh); }
        @Override public void fill(RenderType t, int x0, int y0, int x1, int y1, int z, int c) { if (Math.abs(x1 - x0) >= 14 && Math.abs(y1 - y0) >= 8) boxes.add(at(x0, y0, x1, y1, "")); super.fill(t, x0, y0, x1, y1, z, c); }
        @Override public void renderOutline(int x, int y, int w, int h, int c) { if (w >= 14 && h >= 8) boxes.add(at(x, y, x + w, y + h, "")); super.renderOutline(x, y, w, h, c); }
    }
    private static void measure(String n) {
        Screen s = mc.screen; if (s == null) { check(n + ": tela aberta", false); return; } Rec r = new Rec(); try { s.render(r, -1, -1, 0); r.flush(); } catch (Throwable x) { ExoArmors.LOG.error("[DEVTEST] FAIL desenhar " + n, x); return; } int bad = 0; float w = r.guiWidth(), h = r.guiHeight();
        for (Box t : r.texts) { float cx = (t.x0 + t.x1) / 2, cy = (t.y0 + t.y1) / 2; Box in = r.boxes.stream().filter(b -> b.has(cx, cy)).min(Comparator.comparingDouble(Box::area)).orElse(new Box(0, 0, w, h, "")); float over = Math.max(in.x0 - t.x0, t.x1 - in.x1); if (over > .6f) { bad++; ExoArmors.LOG.info(String.format(Locale.ROOT, "[IDIOMA] %s %s transborda %.0f px (caixa %.0f): %s", CODE, n, over, in.x1 - in.x0, t.text)); } }
        for (int i = 0; i < r.texts.size(); i++) for (int k = i + 1; k < r.texts.size(); k++) { Box a = r.texts.get(i), b = r.texts.get(k); if (a.text.equals(b.text)) continue; float ix = Math.min(a.x1, b.x1) - Math.max(a.x0, b.x0), iy = Math.min(a.y1, b.y1) - Math.max(a.y0, b.y0); if (ix > 1.5f && iy > 2.5f) { bad++; ExoArmors.LOG.info(String.format(Locale.ROOT, "[IDIOMA] %s %s sobrepoe %.0f px: %s || %s", CODE, n, ix, a.text, b.text)); } }
        ExoArmors.LOG.info("[DEVTEST] PASS tela {}: {} textos, {} problemas", n, r.texts.size(), bad);
    }
    private static void see(int gap, String n) { at(gap, () -> measure(n)); shot(1, n); }
    private static void poke(Object o, String f, Object v) { for (Class<?> k = o.getClass(); k != null; k = k.getSuperclass()) try { var q = k.getDeclaredField(f); q.setAccessible(true); q.set(o, v); return; } catch (NoSuchFieldException x) { } catch (Exception x) { break; } check("campo " + f, false); }
    private static void close() { at(1, () -> { if (mc.screen != null) mc.screen.onClose(); mc.setScreen(null); if (mc.player.containerMenu != mc.player.inventoryMenu) mc.player.closeContainer(); }); at(2, () -> {}); }
    private static void bench(java.util.function.Consumer<BenchScreen> c) { at(1, () -> { if (mc.screen instanceof BenchScreen s) c.accept(s); else check("bancada aberta", false); }); }
    static void screens() {
        at(1, () -> { mc.options.languageCode = CODE; mc.getLanguageManager().setSelected(CODE); mc.reloadResourcePacks(); }); for (int i = 0; i < 8; i++) at(10, () -> { if (mc.getOverlay() != null) try { Thread.sleep(700); } catch (InterruptedException x) { } }); at(5, () -> check("idioma " + CODE + ": " + net.minecraft.client.resources.language.I18n.get("block.exoarmors.suit_dock"), mc.getOverlay() == null)); DevNano.start();
        server(5, p -> { p.getAbilities().invulnerable = true; PlayerData d = Research.of(p); d.data[0] = 1234; d.data[1] = 98_765; d.data[2] = 45; d.data[3] = 12_345; d.docks.clear(); Net.syncData(p); DevTest.dock(p, DOCK).owner.set(p); DevTest.dock(p, DOCK).energy.set(900_000); store(p, DOCK, 0, SuitType.MK3); store(p, DOCK, 1, SuitType.MK2); DockBlock.link(p, DOCK, false); DevTest.bench(p).energy.set(200_000); p.openMenu(DevTest.bench(p), BENCH); });
        bench(s -> {}); at(8, () -> {}); bench(s -> s.show(0, null)); see(3, "bancada_pesquisa"); bench(s -> s.show(1, ExoArmors.id("assembly/mk2_chestplate"))); see(3, "bancada_montagem"); bench(s -> s.show(2, null)); see(3, "bancada_estoque"); bench(s -> { s.show(0, null); s.mouseClicked((s.width - 380) / 2.0 + 40, (s.height - 226) / 2.0 + 152, 0); }); see(3, "bancada_dados"); for (String id : List.of("start", "data", "mk15", "mk26", "mk25", "mk36", "jervis")) { bench(s -> s.guide(id)); see(3, "guia_" + id); } close();
        server(2, p -> DevTest.dock(p, DOCK).openScreen(p)); for (int i = 0; i < 3; i++) { int k = i; at(i == 0 ? 8 : 1, () -> { if (mc.screen instanceof DockScreen q) q.tab(k); }); see(3, "doca_" + i); } at(1, () -> mc.setScreen(new BlockPainter(DOCK, null, ((DockBlockEntity) mc.level.getBlockEntity(DOCK)).face(1)))); see(4, "pintura"); at(1, () -> mc.setScreen(new AccessScreen(DOCK, null))); see(4, "acesso"); close();
        server(2, p -> { store(p, DOCK, 1, SuitType.MK4); wear(p, SuitType.MK4); ItemStack c = p.getItemBySlot(EquipmentSlot.CHEST).copy(); c.set(Reg.MODULES.get(), Modules.of(c).with(SuitModule.FISSION, 1).with(SuitModule.SPACE_SHIFT, 1)); p.setItemSlot(EquipmentSlot.CHEST, c); ItemStack h = p.getItemBySlot(EquipmentSlot.HEAD).copy(); h.set(Reg.MODULES.get(), Modules.of(h).with(SuitModule.JERVIS, 1)); p.setItemSlot(EquipmentSlot.HEAD, h); ItemStack l = p.getItemBySlot(EquipmentSlot.LEGS).copy(); l.set(Reg.MODULES.get(), Modules.of(l).with(SuitModule.WIRELESS, 4)); p.setItemSlot(EquipmentSlot.LEGS, l); });
        at(8, () -> mc.setScreen(new NanoEditor(DOCK, null, ((DockBlockEntity) mc.level.getBlockEntity(DOCK)).cur(1)))); see(6, "nano_simples"); at(1, () -> { Screen s = mc.screen; for (var f : s.getClass().getDeclaredFields()) if (f.getType() == boolean.class && f.getName().toLowerCase().contains("adv")) poke(s, f.getName(), true); }); see(3, "nano_avancado"); close();
        server(2, NanoServer::openReactor); see(8, "reator"); close(); at(1, () -> mc.setScreen(new ModuleScreen(null))); see(4, "modulos"); at(1, () -> mc.setScreen(new ChargerScreen())); see(4, "carregador"); at(1, () -> mc.setScreen(new HudScreen())); see(4, "hud_editor"); at(1, () -> mc.setScreen(new JervisScreen())); see(4, "jervis_0"); at(1, () -> JervisScreen.page(true)); see(3, "jervis_1");
        at(1, () -> mc.setScreen(new OreScreen())); see(4, "minerios"); at(1, () -> mc.setScreen(new MarkScreen())); see(4, "marcar"); at(1, () -> mc.setScreen(new PlacesScreen(List.of(new Net.Place(0, "1", GlobalPos.of(Level.OVERWORLD, DOCK)), new Net.Place(1, "", GlobalPos.of(Level.OVERWORLD, new BlockPos(20, -60, 9))), new Net.Place(2, "", GlobalPos.of(Level.NETHER, new BlockPos(2, 60, 9))), new Net.Place(3, "", GlobalPos.of(Level.OVERWORLD, new BlockPos(-90, -60, 9))))))); see(4, "lugares"); close();
        server(2, p -> { set(p, new BlockPos(3, -60, 1), "exoarmors:jervis_server"); var b = (ServerBlockEntity) p.level().getBlockEntity(new BlockPos(3, -60, 1)); b.owner.set(p); b.fns = JervisFn.CORE.bit(); b.energy.set(200_000); b.sync(); }); at(10, () -> { var s = new ServerScreen(new BlockPos(3, -60, 1)); mc.setScreen(s); s.show(0, JervisFn.ORE); }); see(5, "servidor_0"); at(1, () -> { if (mc.screen instanceof ServerScreen s) s.booster(0); }); see(3, "servidor_ampl"); at(1, () -> { if (mc.screen instanceof ServerScreen s) s.show(1, null); }); see(3, "servidor_1"); close();
        for (KeyMapping k : List.of(ClientEvents.MENU, ClientEvents.JERVIS, ClientEvents.CONFIG)) { at(2, () -> KeyMapping.click(k.getKey())); at(8, () -> { if (mc.screen instanceof RadialScreen r) r.point(2); }); see(1, "roda_" + k.getName().substring(k.getName().lastIndexOf('.') + 1)); close(); }
        int i = 0; for (SuitType t : List.of(SuitType.MK1, SuitType.MK2, SuitType.MK3, SuitType.MK4)) { server(2, p -> { wear(p, t); look(p, .5, -60, -1.5, 0, 20); }); shot(75, "visor_" + i++); }
        at(1, () -> mc.setScreen(new net.neoforged.neoforge.client.gui.ConfigurationScreen(net.neoforged.fml.ModList.get().getModContainerById(ExoArmors.ID).get(), null))); see(8, "config"); close();
    }
    private DevLang() {}
}
