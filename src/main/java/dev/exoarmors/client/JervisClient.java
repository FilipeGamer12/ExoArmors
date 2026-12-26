package dev.exoarmors.client;

import dev.exoarmors.*;
import dev.exoarmors.client.screen.*;
import dev.exoarmors.data.*;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.network.PacketDistributor;

/** O lado visivel do Jervis: falas, marcadores atraves das paredes, navegacao e piloto automatico. */
public final class JervisClient {
    private static final int GOLD = 0xFFD27A;
    public static boolean on() { var p = Minecraft.getInstance().player; return p != null && JervisServer.on(p); }
    public static void ask(int action, String arg, int n) { PacketDistributor.sendToServer(new Net.JervisDo(action, arg, n)); }
    public static Component t(String k, Object... a) { return Component.translatable("jervis.exoarmors." + k, a); }

    // ------------------------------------------------------------------ roda
    static void menu(Minecraft mc, LocalPlayer p) {
        Jervis j = Research.of(p).jervis; List<RadialScreen.Entry> l = new ArrayList<>(); List<Runnable> go = new ArrayList<>(); boolean ore = has(0), way = goal != null;
        add(l, go, "ore", ore, () -> { if (ore) ask(JervisServer.ORE, "", 0); else mc.setScreen(new OreScreen()); }); add(l, go, "enchant", has(1), () -> ask(JervisServer.ENCHANTED, "", 0));
        add(l, go, "nav", way || flying, () -> ask(JervisServer.PLACES, "", 0));
        add(l, go, "site", false, () -> ask(JervisServer.SITE, "", 0)); add(l, go, "threat", j.has(Jervis.THREATS), () -> ask(JervisServer.THREATS, "", 0));
        add(l, go, "guard", j.has(Jervis.GUARD), () -> ask(JervisServer.TOGGLE, "", Jervis.GUARD)); add(l, go, "butler", j.has(Jervis.AUTO), () -> ask(JervisServer.BUTLER, "", 0));
        add(l, go, "status", j.has(Jervis.EMERGENCY), () -> ask(JervisServer.STATUS, "", 0)); add(l, go, "config", false, () -> mc.setScreen(new JervisScreen()));
        mc.setScreen(new RadialScreen(t("title"), l, ClientEvents.JERVIS, true, i -> go.get(i).run()).neon(true));
    }
    private static final Map<String, JervisFn> FN = Map.of("ore", JervisFn.ORE, "enchant", JervisFn.ENCHANT, "nav", JervisFn.NAV, "threat", JervisFn.THREATS, "guard", JervisFn.GUARD, "butler", JervisFn.BUTLER);
    private static final Map<String, Integer> ICON = Map.of("ore", NanoIcons.ORE, "enchant", NanoIcons.ENCHANT, "nav", NanoIcons.NAV, "site", NanoIcons.SITE, "threat", NanoIcons.THREAT, "guard", NanoIcons.GUARD, "butler", NanoIcons.BUTLER, "status", NanoIcons.STATUS, "config", NanoIcons.CONFIG);
    private static void add(List<RadialScreen.Entry> l, List<Runnable> go, String k, boolean active, Runnable r) {
        JervisFn f = FN.get(k); if (f != null && !JervisServer.can(Minecraft.getInstance().player, f)) { l.add(new RadialScreen.Entry(t("menu." + k), t("fn.locked", f.title()), 0x6A7078, false, NanoIcons.radial(ICON.get(k), 0x6A7078))); go.add(() -> say(List.of(t("fn.locked", f.title())), 2)); return; }
        l.add(new RadialScreen.Entry(t("menu." + k), t("menu." + k + ".info"), GOLD, active, NanoIcons.radial(ICON.get(k), GOLD))); go.add(r); }
    public static Component name(Net.Place q) { return q.kind() >= 4 || q.kind() == 0 && !q.name().matches("\\d+") ? Component.literal(q.name()) : t("place." + q.kind(), q.name()); }
    public static double far(Net.Place q) { var mc = Minecraft.getInstance(); return q.pos().dimension() != mc.level.dimension() ? 1e9 : q.spot(mc.level).distanceTo(mc.player.position()); }
    public static String metres(double d) { return d >= 1000 ? String.format(Locale.ROOT, "%.1f km", d / 1000) : (int) d + " m"; }
    public static Net.Place goal() { return goal; }
    public static void end() { stop(null); goal = null; }
    /** Destinos do servidor, mais os waypoints do mapa. */
    static void places(Net.Places d) { Minecraft mc = Minecraft.getInstance(); if (mc.player == null || mc.screen != null) return; List<Net.Place> l = new ArrayList<>(d.all()); l.addAll(dev.exoarmors.compat.MapBridge.all()); mc.setScreen(new PlacesScreen(l)); }
    /** Os pontos do Jervis no mapa, refeitos quando a lista, a dimensao ou o mapa mudam. */
    private static Object mapped; private static int mapWait;
    static void maps(Minecraft mc, LocalPlayer p) { if (!dev.exoarmors.compat.MapBridge.any() || --mapWait > 0) return; mapWait = 20; Object now = List.of(List.copyOf(Research.of(p).jervis.marks), mc.level.dimension(), ExoConfig.get(ExoConfig.MAP_EXPORT)); if (now.equals(mapped) || p.tickCount < 60) return; mapped = now; dev.exoarmors.compat.MapBridge.show(Research.of(p).jervis.marks); }
    /** Ordem de fuga do servidor. */
    static void flee(Net.Flee f) { var mc = Minecraft.getInstance(); if (mc.player == null || f.to().isEmpty()) return; if (mc.screen instanceof RadialScreen) mc.setScreen(null); goal = new Net.Place(4, t("place.safe").getString(), f.to().get()); reached = false; start(); fleeing = 30; }
    private static int fleeing;

    // ------------------------------------------------------------------ falas
    private record Speech(List<Component> lines, int tone, long born) {}
    private static Speech now; private static final ArrayDeque<Speech> QUEUE = new ArrayDeque<>();
    public static void say(List<Component> lines, int tone) {
        if (lines.isEmpty()) return; long t = net.minecraft.Util.getMillis(); Speech s = new Speech(lines, tone, t);
        if (now == null) now = s; else if (tone == 2 && now.tone != 2) { if (t - now.born < 1500) QUEUE.addFirst(now); now = s; } // alerta corta conversa
        else if (QUEUE.stream().noneMatch(q -> q.lines.equals(lines))) { QUEUE.add(s); while (QUEUE.size() > 5) QUEUE.poll(); return; }
        var mc = Minecraft.getInstance(); if (mc.player != null && ExoConfig.get(ExoConfig.JERVIS_SOUND)) mc.player.playSound(tone == 2 ? Reg.JERVIS_ALERT.get() : Reg.JERVIS_ON.get(), .5f, 1);
    }
    private static long life(Speech s) { int n = 0; for (Component c : s.lines) n += c.getString().length(); return QUEUE.isEmpty() ? 2600 + n * 55L : 1100 + n * 38L; }
    static void clear() { mapped = null; now = null; QUEUE.clear(); BLIPS.clear(); goal = null; OtherFlight.release(); Walker.stop(); settle = flying = borrowed = landing = false; stow = other = 0; }
    /** Quadro de fala: as letras surgem uma a uma e a onda ao lado acompanha a voz. */
    static void talk(GuiGraphics g, int w, float a, boolean sample) {
        var f = Minecraft.getInstance().font; if (!ExoConfig.get(ExoConfig.JERVIS_TEXT)) return; List<Component> lines; long age; int tone; long left;
        if (sample) { lines = List.of(t("sample")); age = 99999; tone = 0; left = 99999; } else { if (now == null) return; lines = now.lines; age = net.minecraft.Util.getMillis() - now.born; tone = now.tone; left = life(now) - age; if (left <= 0) { Speech q = QUEUE.poll(); now = q == null ? null : new Speech(q.lines, q.tone, net.minecraft.Util.getMillis()); return; } }
        a *= Mth.clamp(age / 180f, 0, 1) * Mth.clamp(left / 400f, 0, 1); int col = tone == 2 ? 0xFF7A5C : tone == 1 ? 0x8CFFDC : GOLD; List<net.minecraft.util.FormattedCharSequence> rows = new ArrayList<>(); for (Component c : lines) rows.addAll(f.split(c, w - 34));
        int h = 17 + rows.size() * 10; g.fill(3, 1, w - 3, h - 1, Hud.shade(0x080B12, Math.min(1, a * 1.1f))); if (Hud.steam()) Hud.plain(g, 0, 0, w, h, col, a); else Hud.panel(g, 0, 0, w, h, col, a); int ink = Hud.shade(col, a); if (ink >>> 24 < 9) return;
        g.drawString(f, "JERVIS", 26, 4, ink, false); boolean talking = age < 600 + chars(lines) * 22L; long ms = net.minecraft.Util.getMillis();
        for (int i = 0; i < 6; i++) { float q = talking ? 2 + 7 * Math.abs(Mth.sin(ms * .011f + i * 1.3f) * Mth.sin(ms * .0047f + i)) : 1.5f; int x = 5 + i * 3; g.fill(x, Math.round(12 - q), x + 2, Math.round(12 + q), ink); }
        int left2 = (int) (age / 22); for (int i = 0; i < rows.size() && left2 > 0; i++) { StringBuilder sb = new StringBuilder(); rows.get(i).accept((k, st, cp) -> { sb.appendCodePoint(cp); return true; }); String s = sb.toString(); g.drawString(f, s.length() <= left2 ? s : s.substring(0, left2), 26, 15 + i * 10, Hud.shade(0xF2ECDD, a), ExoConfig.get(ExoConfig.HUD_TEXT_SHADOW)); left2 -= s.length(); }
    }
    private static int chars(List<Component> l) { int n = 0; for (Component c : l) n += c.getString().length(); return n; }

    // ------------------------------------------------------------------ marcadores
    private record Marks(List<Net.Blip> all, long until) {}
    private static final Map<Integer, Marks> BLIPS = new HashMap<>();
    static void blips(Net.Blips b) { if (b.all().isEmpty() || b.ticks() <= 0) BLIPS.remove(b.kind()); else BLIPS.put(b.kind(), new Marks(b.all(), net.minecraft.Util.getMillis() + b.ticks() * 50L + 400)); }
    private static boolean has(int k) { Marks s = BLIPS.get(k); return s != null && s.until > net.minecraft.Util.getMillis(); }
    static boolean marked() { return !BLIPS.isEmpty(); }
    static void overlay(GuiGraphics g, Minecraft mc, LocalPlayer p, float pt, float a) {
        long now = net.minecraft.Util.getMillis(); BLIPS.values().removeIf(s -> s.until < now); Vec3 look = p.getViewVector(pt), eye = p.getEyePosition(pt); Net.Blip aimed = null; double best = .9965;
        for (Marks s : BLIPS.values()) for (Net.Blip b : s.all) { double q = b.pos().getCenter().subtract(eye).normalize().dot(look); if (q > best) { best = q; aimed = b; } }
        for (var e : BLIPS.entrySet()) for (Net.Blip b : e.getValue().all) {
            float[] r = Hud.rect(new AABB(b.pos()), g); if (r == null) continue; float d = (float) Math.sqrt(b.pos().distToCenterSqr(eye.x, eye.y, eye.z)), k = b == aimed ? 1 : Mth.clamp(1.25f - d / 60, .6f, 1) * a; int c = ShieldFx.mixWhite(b.color(), .25f);
            float cx = (r[0] + r[2]) / 2, cy = (r[1] + r[3]) / 2, h = Math.max(4, Math.min(60, (r[2] - r[0]) / 2)); g.fill((int) (cx - h), (int) (cy - h), (int) (cx + h), (int) (cy + h), Hud.shade(c, k * .16f)); Neon.frame(g, cx - h, cy - h, h * 2, h * 2, Math.max(2, h * .45f), c, k); Neon.frame(g, cx - h + 1, cy - h + 1, h * 2 - 2, h * 2 - 2, Math.max(2, h * .45f), c, k * .6f);
            if (b == aimed || e.getValue().all.size() <= 6 && d < 40) { String s = (int) d + " m"; g.pose().pushPose(); g.pose().translate(cx, cy + h + 3, 0); g.pose().scale(.75f, .75f, 1); g.drawCenteredString(mc.font, s, 0, 0, Hud.shade(c, k)); g.pose().popPose(); }
            if (b == aimed && !b.icon().isEmpty()) { g.renderItem(b.icon(), (int) cx - 8, (int) (cy - h) - 19); }
        }
        if (goal != null && goal.kind() == 0 && !Research.of(p).docks.contains(goal.pos())) { goal = null; stop("pilot.stop"); } // a doca deixou de existir
        if (goal == null) return; if (goal.pos().dimension() != mc.level.dimension()) return; Vec3 to = goal.spot(mc.level); double far = to.distanceTo(p.getPosition(pt));
        if (far < 3.5 && !reached && !flying) { reached = true; say(List.of(t("nav.done", name(goal))), 1); goal = null; return; }
        float[] r = Hud.rect(new AABB(to.x - .6, to.y - .1, to.z - .6, to.x + .6, to.y + 1.1, to.z + .6), g); String s = name(goal).getString() + "  " + (far >= 1000 ? String.format(Locale.ROOT, "%.1f km", far / 1000) : (int) far + " m"); float x, y; boolean out = r == null || (r[0] + r[2]) / 2 < 12 || (r[0] + r[2]) / 2 > g.guiWidth() - 12 || (r[1] + r[3]) / 2 < 40 || (r[1] + r[3]) / 2 > g.guiHeight() - 60;
        if (out) { float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-(to.x - p.getX()), to.z - p.getZ())) - p.getViewYRot(pt)); double an = Math.toRadians(yaw); x = g.guiWidth() / 2f + (float) Math.sin(an) * g.guiWidth() * .36f; y = g.guiHeight() / 2f - (float) Math.cos(an) * g.guiHeight() * .28f; } else { x = (r[0] + r[2]) / 2; y = (r[1] + r[3]) / 2; }
        NanoIcons.place(g, goal, x - 8, y - 9, 16, a); g.drawCenteredString(mc.font, s, (int) x, (int) y + 9, Hud.shade(ShieldFx.mixWhite(goal.color(), .2f), a));
    }

    // ------------------------------------------------------------------ piloto automatico
    private static Net.Place goal; private static boolean reached, flying; private static int stuck, warm; private static final Map<Long, Integer> SEEN = new HashMap<>(); private static double near;
    public static boolean flying() { return flying; }
    /** Para testes e para a navegacao: define o destino. */
    public static void go(Net.Place p, boolean fly) { goal = p; reached = false; if (fly) start(); }
    private static void start() {
        LocalPlayer p = Minecraft.getInstance().player; borrowed = landing = false; stow = 0; if (!JervisServer.can(p, JervisFn.PILOT)) { say(List.of(t("fn.locked", JervisFn.PILOT.title())), 2); return; } other = p.isCreative() && stored(p) ? 0 : OtherFlight.kind(p); if (other == 0 && !Suit.canFly(p)) { if (!stored(p)) { say(List.of(t("pilot.no")), 2); return; } borrowed = true; dressing = 0; ClientEvents.send(Net.Key.SUIT_UP, true); }
        if (other == OtherFlight.WALK) Walker.start(p); flying = true; stuck = 0; warm = 0; SEEN.clear(); near = Double.MAX_VALUE; free = 0; turn = 30; lookY = p.getYRot(); lookX = p.getXRot(); headingYaw = lookY; headingPitch = lookX; say(List.of(t(borrowed ? "pilot.dress" : "pilot.go", name(goal))), 0);
    }
    /** A armadura saiu do nucleo so para esta viagem; landing: descendo para poder recolhe-la. */
    /** Voo de outro mod em uso (OtherFlight); 0 com as nossas armaduras. */
    private static int other; private static boolean settle;
    private static boolean borrowed, landing; private static int dressing, stow, descent;
    /** Camera livre: ticks ate ela voltar para a frente, e o ultimo angulo que o piloto deixou. */
    private static int free, turn; private static float lookY, lookX; static float headingYaw, headingPitch;
    /** Armadura pronta para voar dentro do Nucleo Nano ou da maleta que o jogador carrega. */
    static boolean stored(LocalPlayer p) {
        if (Suit.wearing(p)) return false; boolean[] ok = {false}; java.util.function.Consumer<ItemStack> f = s -> { if (!s.is(Reg.NANO_CORE.get()) && !s.is(Reg.SUITCASE.get())) return; NanoStore n = NanoStore.of(s); ok[0] |= !n.peek(1).isEmpty() && !n.peek(3).isEmpty() && dev.exoarmors.item.NanoCoreItem.energy(s, false) > 0; };
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) f.accept(p.getInventory().getItem(i)); dev.exoarmors.compat.CuriosBridge.each(p, s -> true, (s, q) -> f.accept(s)); return ok[0];
    }
    /** Ha armadura que voe, vestida ou no nucleo. */
    public static boolean canPilot() { var p = Minecraft.getInstance().player; return p != null && JervisServer.can(p, JervisFn.PILOT) && (Suit.canFly(p) || stored(p) || OtherFlight.kind(p) != 0); }
    /** Com a MK1, ele vai andando. */
    public static boolean walks() { var p = Minecraft.getInstance().player; return p != null && OtherFlight.kind(p) == OtherFlight.WALK; }
    static void stop(String why) { Walker.stop(); if (other == OtherFlight.JETPACK) OtherFlight.release(); if (flying) { flying = false; if (why != null) say(List.of(t(why)), why.equals("pilot.done") || why.equals("pilot.stow") ? 1 : 0); } }
    /** Vira a camera para o rumo. Na largada (turn) ela vai de qualquer jeito: um esbarrao no mouse nao segura. */
    private static void look(LocalPlayer p, float yaw, float pitch) {
        if (turn > 0) { turn--; free = 0; } else if (Math.abs(Mth.wrapDegrees(p.getYRot() - lookY)) + Math.abs(p.getXRot() - lookX) > .05f) free = 60; // o jogador mexeu o mouse: a camera e dele, o rumo nao muda
        if (free > 0) free--; else { p.setYRot(p.getYRot() + Mth.wrapDegrees(yaw - p.getYRot()) * (turn > 0 ? .24f : .16f)); p.setXRot(Mth.lerp(turn > 0 ? .2f : .1f, p.getXRot(), pitch)); } lookY = p.getYRot(); lookX = p.getXRot();
    }
    /** Ainda no chao, vestindo ou decolando: ja olha para onde vai. */
    private static void ahead(LocalPlayer p) { if (goal == null) return; Vec3 d = goal.spot(p.level()).subtract(p.position()); if (d.horizontalDistance() < 1) return; headingYaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)); turn = Math.max(turn, 10); look(p, headingYaw, 0); }
    /** Velocidade para este tick, ou nulo se ele nao estiver no comando. */
    static Vec3 pilot(Minecraft mc, LocalPlayer p) {
        if (stow > 0 && --stow % 8 == 0) { if (Suit.core(p) == SuitType.MK4 && p.onGround()) ClientEvents.send(Net.Key.SUIT_OFF, true); else if (Suit.core(p) == null) stow = 0; } // chegou: devolve a armadura ao nucleo
        if (settle) { if (p.onGround() || p.isInWater() || OtherFlight.touched(mc.options) || OtherFlight.pack(p).isEmpty()) { settle = false; OtherFlight.release(); } else OtherFlight.fly(mc, p, Vec3.ZERO, 0, true); return null; } // chegou de jetpack: desce sem se machucar
        if (!flying) return null; var o = mc.options;
        if (borrowed && !Suit.canFly(p) && goal != null && ++dressing < 60) { ahead(p); return null; } // os nanobos ainda estao fechando
        if (goal == null || goal.pos().dimension() != p.level().dimension() || !on() || (other == 0 ? !Suit.canFly(p) : OtherFlight.kind(p) != other) || p.isDeadOrDying()) { stop("pilot.stop"); return null; }
        boolean jet = other == OtherFlight.JETPACK, keys = jet ? OtherFlight.touched(o) : o.keyUp.isDown() || o.keyDown.isDown() || o.keyLeft.isDown() || o.keyRight.isDown(); if (fleeing > 0) { if (fleeing > 1 || !keys) fleeing--; } // em fuga, so vale soltar e apertar de novo
        else if (mc.screen == null && (jet ? keys : o.keyUp.isDown() || o.keyDown.isDown() || o.keyLeft.isDown() || o.keyRight.isDown() || o.keyJump.isDown() || o.keyShift.isDown())) { stop("pilot.stop"); return null; }
        if (other == OtherFlight.WALK) {
            if (p.getAbilities().flying) { p.getAbilities().flying = false; p.onUpdateAbilities(); } int r = Walker.tick(mc, p, goal.pos().pos(), goal.spot(p.level())); headingYaw = Walker.heading; look(p, headingYaw, 8);
            if (r == Walker.ARRIVED) { stop("pilot.done"); goal = null; } else if (r == Walker.NEAREST) stop("walk.near"); else if (r == Walker.STUCK) stop("pilot.stuck"); return null;
        }
        if (landing) { // desce em linha reta ate tocar o chao
            if (p.onGround()) { landing = borrowed = false; p.getAbilities().flying = false; p.onUpdateAbilities(); goal = null; stop("pilot.stow"); stow = 48; return Vec3.ZERO; }
            if (p.isInWater() || ++descent > 200) { landing = borrowed = false; goal = null; stop("pilot.keep"); return Vec3.ZERO; } return new Vec3(0, -.38, 0);
        }
        Vec3 end = goal.spot(p.level()).add(0, 1.2, 0), at = p.position().add(0, .9, 0); double flat = Math.hypot(end.x - at.x, end.z - at.z), far = end.distanceTo(at);
        if (borrowed && (far < 2.6 || flat < 1.5 && end.y < at.y && at.y - end.y < 5)) { landing = true; descent = 0; return new Vec3(0, -.3, 0); }
        if (jet && (far < 3.2 || flat < 2.2)) { stop("pilot.done"); goal = null; settle = true; return null; }
        if (far < 2.6 || flat < 1.5 && end.y < at.y && at.y - end.y < 5) { boolean air = !p.level().getBlockState(BlockPos.containing(p.position().add(0, -4, 0))).blocksMotion(); for (int k = 1; air && k < 5; k++) air = dev.exoarmors.compat.Ships.at(p.level(), p.position().add(0, -k + .5, 0)) == null; /* o conves de um navio tambem e chao */ stop("pilot.done"); goal = null; if (!air) { p.getAbilities().flying = false; p.onUpdateAbilities(); } return Vec3.ZERO; }
        if (other == 0 && !Suit.state(p).has(SuitState.FLIGHT)) { if (warm++ % 10 == 0) ClientEvents.send(Net.Key.FLIGHT, true); if (warm > 60) stop("pilot.stop"); else ahead(p); return null; } if (!jet && !p.getAbilities().flying) { p.getAbilities().flying = true; if (other != 0) p.onUpdateAbilities(); }
        Level l = p.level(); Vec3 aim = end; boolean sky = !l.dimensionType().hasCeiling();
        if (sky && flat > 14) { // em viagem: por cima do que houver no caminho
            double top = l.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(at.x), Mth.floor(at.z)); Vec3 dir = new Vec3(end.x - at.x, 0, end.z - at.z).normalize(); for (int i = 0; i <= 56; i += 8) { if (i > flat) break; top = Math.max(top, l.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(at.x + dir.x * i), Mth.floor(at.z + dir.z * i))); }
            double cruise = Math.max(top + 9, end.y + 2); aim = new Vec3(at.x + dir.x * 24, cruise, at.z + dir.z * 24); if (at.y < cruise - 6 && l.canSeeSky(p.blockPosition())) aim = new Vec3(at.x + dir.x * 6, cruise, at.z + dir.z * 6);
        }
        Vec3 want = aim.subtract(at).normalize(), best = null; double top = -9; Vec3 v0 = p.getDeltaMovement(); long cell = p.blockPosition().asLong(); if (p.tickCount % 4 == 0) SEEN.merge(BlockPos.of(cell).asLong(), 1, Integer::sum);
        for (int i = -1; i < 60; i++) { // direcoes espalhadas numa esfera, mais a direta
            Vec3 d; if (i < 0) d = want; else { double y = 1 - (i + .5) / 30.0, r = Math.sqrt(Math.max(0, 1 - y * y)), q = i * 2.399963; d = new Vec3(Math.cos(q) * r, y, Math.sin(q) * r); }
            double open = clear(l, p, at, d, i < 0 ? Math.min(9, far) : 9) / 9; if (i < 0 && far < 9) open = open * 9 / Math.max(.1, far); if (open < .2) continue; BlockPos q = BlockPos.containing(at.add(d.scale(3))); int been = SEEN.getOrDefault(q.asLong(), 0);
            double score = d.dot(want) * 1.25 + Math.min(1, open) * 1.1 + (v0.lengthSqr() > .01 ? d.dot(v0.normalize()) * .3 : 0) - Math.min(1.6, been * .22) + (i < 0 && open >= .99 ? .5 : 0); if (score > top) { top = score; best = d; }
        }
        if (p.tickCount % 20 == 0) { if (far < near - 1) { near = far; stuck = 0; } else if (++stuck > 25) { stop("pilot.stuck"); return Vec3.ZERO; } }
        if (best == null) best = new Vec3(0, 1, 0); double sp = other != 0 ? .8 : ExoConfig.get(ExoConfig.of(Suit.core(p)).flightSpeed) * .75; double room = clear(l, p, at, best, 12); sp = Math.min(sp, Math.max(.22, Math.min(room * .13, far * .09)));
        float yaw = (float) Math.toDegrees(Math.atan2(-best.x, best.z)), pitch = (float) -Math.toDegrees(Math.asin(Mth.clamp(best.y, -1, 1))) * .6f; if (best.horizontalDistance() > .2) headingYaw = yaw; headingPitch = pitch;
        look(p, headingYaw, pitch); if (jet) { p.setYRot(p.getYRot() + Mth.wrapDegrees(headingYaw - p.getYRot()) * .5f); lookY = p.getYRot(); if (!OtherFlight.fly(mc, p, best, far, false)) stop("pilot.fuel"); return null; } // o jetpack empurra para onde se olha
        return v0.lerp(best.scale(sp), .28);
    }
    /** Quanto da para andar nessa direcao com o corpo inteiro. */
    private static double clear(Level l, LocalPlayer p, Vec3 at, Vec3 d, double max) {
        double m = max; Vec3 s = new Vec3(-d.z, 0, d.x); s = s.lengthSqr() < .01 ? new Vec3(1, 0, 0) : s.normalize();
        for (Vec3 o : new Vec3[]{new Vec3(0, -.75, 0), new Vec3(0, .85, 0), s.scale(.42), s.scale(-.42)}) { Vec3 a = at.add(o); HitResult h = l.clip(new ClipContext(a, a.add(d.scale(max)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p)); if (h.getType() != HitResult.Type.MISS) m = Math.min(m, dev.exoarmors.compat.Ships.hit(l, h).distanceTo(a) - .35); } return Math.max(0, m);
    }
    private JervisClient() {}
}
