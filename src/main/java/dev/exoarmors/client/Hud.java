package dev.exoarmors.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.exoarmors.*;
import dev.exoarmors.data.*;
import dev.exoarmors.item.ExoArmorItem;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.*;
import java.lang.Math;

/** HUD tatico modular. Cada modulo tem posicao propria e pode ser desligado na tela de edicao. */
public final class Hud {
    public enum Module {
        STATUS(118, 44, 0, 1, 152, 62), COMPASS(170, 24, .5f, 0, 196, 34), TARGET(132, 48, .5f, .16f, 154, 52), FLIGHT(70, 44, .94f, .42f, 84, 42), ABILITIES(112, 30, 1, 1, 148, 46), ALERTS(130, 12, .5f, .7f, 170, 14), RADAR(68, 78, 0, 0, 68, 78), REACTOR(110, 52, 1, .12f, 110, 52), JERVIS(196, 40, 0, .43f, 196, 40), AIR(81, 11, .62f, .8f, 81, 11);
        private final int w, h, nw, nh; final float dx, dy;
        public float x, y; public boolean on = true;
        /** nw e nh: tamanho na MK3. */
        Module(int w, int h, float dx, float dy, int nw, int nh) { this.w = w; this.h = h; this.nw = nw; this.nh = nh; this.dx = x = dx; this.dy = y = dy; }
        public int w() { return neon() ? nw : w; }
        public int h() { return neon() ? nh + (this == STATUS && helmet == SuitType.MK36 ? 10 : 0) : h; }
        /** O radar so existe na MK3. */
        public boolean fits() { return this == REACTOR ? helmet == SuitType.MK4 : this == JERVIS ? helmet != null && helmet.tier >= 3 || JervisClient.on() : this != RADAR || neon(); }
        boolean docked() { return this == AIR && Math.abs(x - dx) < 1e-3 && Math.abs(y - dy) < 1e-3; }
        public void reset() { x = dx; y = dy; on = true; }
        public Component title() { return Component.translatable("hud.exoarmors." + name().toLowerCase(Locale.ROOT)); }
    }

    private static final ResourceLocation ICONS = ExoArmors.id("textures/gui/icons.png");
    static Net.ScanReply scan;
    private static final Matrix4f VIEW = new Matrix4f();
    private static Vec3 cam = Vec3.ZERO;
    private static boolean laidOut;
    private static SuitType helmet; private static int boot = 100, scanTimer;
    private static Entity entity; private static BlockPos block;
    private static final List<LivingEntity> THREATS = new ArrayList<>();
    private static float shownEnergy; private static double flow; private static long lastEnergy = -1;
    private static final List<LivingEntity> BLIPS = new ArrayList<>();
    private static double speed;

    // ------------------------------------------------------------------ layout
    public static void load() {
        for (Module m : Module.values()) m.reset();
        for (String s : ExoConfig.get(ExoConfig.HUD_LAYOUT)) try {
            String[] p = s.split(";"); Module m = Module.valueOf(p[0]);
            m.x = Mth.clamp(Float.parseFloat(p[1]), 0, 1); m.y = Mth.clamp(Float.parseFloat(p[2]), 0, 1); m.on = p[3].equals("1");
        } catch (RuntimeException e) { ExoArmors.LOG.warn("Linha de layout do HUD ignorada: {}", s); }
        laidOut = true;
    }
    public static void save() {
        ExoConfig.HUD_LAYOUT.set(Arrays.stream(Module.values()).map(m -> String.format(Locale.ROOT, "%s;%.4f;%.4f;%d", m.name(), m.x, m.y, m.on ? 1 : 0)).toList());
        ExoConfig.CLIENT.save();
    }
    static void capture(RenderLevelStageEvent e) { VIEW.set(e.getProjectionMatrix()).mul(e.getModelViewMatrix()); cam = e.getCamera().getPosition(); }

    public static int accent(net.minecraft.world.entity.player.Player p) {
        if (ExoConfig.get(ExoConfig.HUD_SUIT_COLOR) && p != null) return Suit.wearing(p) ? Paint.light(p) : 0x54E8FF;
        try { return Integer.parseInt(ExoConfig.get(ExoConfig.HUD_COLOR), 16) & 0xFFFFFF; } catch (NumberFormatException e) { return 0x54E8FF; }
    }

    // ------------------------------------------------------------------ coleta
    static void tick(Minecraft mc, LocalPlayer p) {
        SuitType h = SuitAnim.of(p).open() ? null : Suit.at(p, EquipmentSlot.HEAD); Neon.nano = h == SuitType.MK4 || h == null && Suit.core(p) == SuitType.MK4;
        shield(p); if (flash > 0) flash--; POPS.removeIf(q -> ++q.age > 70);
        if (h != helmet) { helmet = h; boot = h != null && ExoConfig.get(ExoConfig.HUD_BOOT) ? 0 : 100; if (h != null) { if (SuitType.like(h, SuitType.MK1)) p.playSound(Reg.MK1_BOOT.get(), .25f, 1); else p.playSound(SoundEvents.BEACON_POWER_SELECT, .35f, 1.9f); }; }
        if (boot < 100) boot++;
        if (h == null) { THREATS.clear(); BLIPS.clear(); lastEnergy = -1; flow = 0; entity = null; block = null; return; }
        speed = Mth.lerp(.3, speed, p.position().distanceTo(new Vec3(p.xo, p.yo, p.zo)) * 20);
        shownEnergy = Mth.lerp(.2f, shownEnergy, Suit.capacity(p) == 0 ? 0 : Suit.energy(p) / (float) Suit.capacity(p));
        if (p.tickCount % 20 == 0) { long e = Suit.energy(p); if (lastEnergy >= 0) flow = Math.abs(e - lastEnergy) > Suit.capacity(p) / 4 ? 0 : flow == 0 ? e - lastEnergy : Mth.lerp(.4, flow, e - lastEnergy); if (Math.abs(flow) < 1) flow = 0; lastEnergy = e; } // FE por segundo
        if (SuitType.like(h, SuitType.MK3) && p.tickCount % 5 == 0) {
            BLIPS.clear(); double r = ExoConfig.get(ExoConfig.THREAT_RANGE);
            mc.level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), e -> e != p && e.isAlive() && !e.isInvisible() && !e.isSpectator() && (e instanceof Enemy || e instanceof net.minecraft.world.entity.player.Player && !e.isCrouching()) && e.distanceTo(p) < r).stream().limit(48).forEach(BLIPS::add);
        }
        if (p.tickCount % 8 == 0) {
            THREATS.clear();
            double r = ExoConfig.get(ExoConfig.THREAT_RANGE);
            if (h.tier >= 2) mc.level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), e -> e instanceof Enemy && e.isAlive() && !e.isInvisible() && e.distanceTo(p) < r && p.hasLineOfSight(e)).stream()
                    .sorted(Comparator.comparingDouble(e -> e.distanceToSqr(p))).limit(ExoConfig.get(ExoConfig.MAX_BRACKETS)).forEach(THREATS::add);
        }
        boolean scanner = Research.feature(p, Research.SCANNER); // sem o scanner, so nome e mod do que esta ao alcance da mao
        double range = scanner ? ExoConfig.get(ExoConfig.SCAN_RANGE) : Math.max(5, p.blockInteractionRange());
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        HitResult b = p.pick(range, 1, false);
        double max = b.getType() == HitResult.Type.MISS ? range : dev.exoarmors.compat.Ships.hit(mc.level, b).distanceTo(eye);
        EntityHitResult eh = ProjectileUtil.getEntityHitResult(p, eye, eye.add(look.scale(max)), p.getBoundingBox().expandTowards(look.scale(max)).inflate(1), e -> !e.isSpectator() && e != p && !e.isPassengerOfSameVehicle(p) && (e instanceof LivingEntity || e.isPickable()), max * max);
        Entity ne = eh == null ? null : eh.getEntity();
        BlockPos nb = ne == null && b instanceof BlockHitResult bh && b.getType() == HitResult.Type.BLOCK ? bh.getBlockPos() : null;
        boolean changed = ne != entity || !Objects.equals(nb, block);
        entity = ne; block = nb;
        if (changed) { scanTimer = 6; scan = nb == null || scan == null || !scan.pos().equals(nb) ? null : scan; }
        else if (--scanTimer <= 0 && (ne != null || nb != null)) { scanTimer = ne != null ? 200 : 15; if (scanner) PacketDistributor.sendToServer(new Net.Scan(ne == null ? -1 : ne.getId(), nb == null ? BlockPos.ZERO : nb)); }
    }

    /** Verdade enquanto o painel do capacete identifica o que esta na mira: Jade e parecidos ficam escondidos. */
    public static boolean covers() {
        Minecraft mc = Minecraft.getInstance(); LocalPlayer p = mc.player; if (p == null || helmet == null || !laidOut) return false;
        return ExoConfig.get(ExoConfig.HUD_ENABLED) && ExoConfig.get(ExoConfig.HUD_REPLACE) && Module.TARGET.on && (p.isCreative() || Suit.energy(p) > 0);
    }

    // ------------------------------------------------------------------ desenho
    static int mix(int a, int b, float k) { int r = 0; for (int i = 0; i < 24; i += 8) r |= (int) Mth.lerp(k, a >> i & 255, b >> i & 255) << i; return r; }
    /** A MK3 tem a propria linguagem: placas cortadas e barras inclinadas. */
    static boolean neon() { return SuitType.like(helmet, SuitType.MK3); }
    private static void head(GuiGraphics g, String s, int x, int y, int rgb, float a) { if (neon()) Neon.title(g, s, x, y, rgb, fade(a)); else text(g, s, x, y, rgb, a); }
    private static float width(String s) { return Minecraft.getInstance().font.width(s) * sm(); }
    private static void right(GuiGraphics g, String s, float x, float y, int rgb, float a) { small(g, s, x - width(s), y, rgb, a); }
    private static void fit(GuiGraphics g, String s, float x, float y, float w, int rgb, float a) { float k = Math.min(1, w / Math.max(1, width(s))); g.pose().pushPose(); g.pose().translate(x, y + (1 - k) * 3, 0); g.pose().scale(k, k, 1); small(g, s, 0, 0, rgb, a); g.pose().popPose(); }
    private static int alpha(int rgb, float a) { return (int) (255 * Mth.clamp(a * ExoConfig.get(ExoConfig.HUD_OPACITY).floatValue(), 0, 1)) << 24 | rgb & 0xFFFFFF; }
    private static void text(GuiGraphics g, String s, int x, int y, int rgb, float a) {
        int c = alpha(rgb, a); if (c >>> 24 > 8) g.drawString(Minecraft.getInstance().font, s, x, y, c, ExoConfig.get(ExoConfig.HUD_TEXT_SHADOW));
    }
    private static void small(GuiGraphics g, String s, float x, float y, int rgb, float a) {
        g.pose().pushPose(); g.pose().translate(x, y, 0); g.pose().scale(sm(), sm(), 1); text(g, s, 0, 0, rgb, a); g.pose().popPose();
    }
    /** Escala do texto pequeno, sempre em pixels inteiros para nao serrilhar. */
    private static float sm() {
        float real = (float) (Minecraft.getInstance().getWindow().getGuiScale() * ExoConfig.get(ExoConfig.HUD_SCALE));
        return Math.max(1, (float) Math.floor(.75f * real + .01f)) / real;
    }
    /** O capacete da MK1 tem instrumentos de latao no lugar do visor digital. */
    static boolean steam() { return SuitType.like(helmet, SuitType.MK1); }
    private static float fade(float a) { return Mth.clamp(a * ExoConfig.get(ExoConfig.HUD_OPACITY).floatValue(), 0, 1); }
    /** Painel translucido com cantos chanfrados. */
    static void panel(GuiGraphics g, int x, int y, int w, int h, int rgb, float a) {
        if (steam()) { Steam.frame(g, Steam.PLATE, x, y, w, h, fade(a)); return; }
        if (neon()) { Neon.plate(g, x, y, w, h, rgb, fade(a)); return; }
        plain(g, x, y, w, h, rgb, a);
    }
    /** O painel do visor da MK2. */
    static void plain(GuiGraphics g, int x, int y, int w, int h, int rgb, float a) {
        g.fill(x + 2, y, x + w - 2, y + h, alpha(0x070A10, a * .5f)); g.fill(x, y + 2, x + 2, y + h - 2, alpha(0x070A10, a * .5f)); g.fill(x + w - 2, y + 2, x + w, y + h - 2, alpha(0x070A10, a * .5f));
        int c = alpha(rgb, a * .9f);
        g.fill(x, y + 2, x + 1, y + 9, c); g.fill(x + 2, y, x + 9, y + 1, c); g.fill(x + w - 1, y + h - 9, x + w, y + h - 2, c); g.fill(x + w - 9, y + h - 1, x + w - 2, y + h, c);
    }
    static void bar(GuiGraphics g, int x, int y, int w, int h, float v, int rgb, float a) {
        if (steam()) { // tubo de vidro com liquido
            g.fill(x - 1, y - 1, x + w + 1, y + h + 1, alpha(0x7A5626, a)); g.fill(x, y, x + w, y + h, alpha(0x1A110B, a)); int k = Math.round(w * Mth.clamp(v, 0, 1)); g.fill(x, y, x + k, y + h, alpha(rgb, a)); g.fill(x, y, x + w, y + 1, alpha(0xFFFFFF, a * .28f)); return;
        }
        if (neon()) { Neon.bar(g, x, y, w, h, v, rgb, fade(a)); return; }
        int n = w / 4;
        for (int i = 0; i < n; i++) g.fill(x + i * 4, y, x + i * 4 + 3, y + h, alpha(rgb, a * (i < Math.ceil(v * n - .01) ? 1 : .18f)));
    }
    public static String fmt(double v) { return v >= 1e9 ? String.format(Locale.ROOT, "%.1fG", v / 1e9) : v >= 1e6 ? String.format(Locale.ROOT, "%.1fM", v / 1e6) : v >= 1e3 ? String.format(Locale.ROOT, "%.1fk", v / 1e3) : String.valueOf((long) v); }
    private static String tr(String k, Object... a) { return Component.translatable("hud.exoarmors." + k, a).getString(); }

    /** Tudo num lote so: sem isso, o jogo envia cada retangulo e cada texto separadamente. */
    @SuppressWarnings("deprecation") public static void render(GuiGraphics g, DeltaTracker dt) { together = !Meshes.plain; try { g.drawManaged(() -> paint(g, dt)); } finally { together = false; } }
    /** O HUD inteiro num lote: trocar de tipo de desenho ja mantem a ordem, entao as placas nao precisam se enviar uma a uma. */
    static boolean together;
    private static void paint(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen() || mc.screen instanceof dev.exoarmors.client.screen.HudScreen || !ExoConfig.get(ExoConfig.HUD_ENABLED)) return;
        if (!laidOut) load();
        LocalPlayer p = mc.player;
        ZipClient.overlay(g, mc); pops(g, mc, dt.getGameTimeDeltaPartialTick(false)); charge(g, p, dt.getGameTimeDeltaPartialTick(false));
        CaseFx.visor(g, dt.getGameTimeDeltaPartialTick(false)); if (Suit.state(p).has(SuitState.DOCKED)) return; // cena da doca sem HUD por cima
        if (mc.screen instanceof dev.exoarmors.client.screen.RadialScreen) return;
        if (helmet == null && JervisClient.on() && !(mc.screen != null && !(mc.screen instanceof net.minecraft.client.gui.screens.ChatScreen))) { JervisClient.overlay(g, mc, p, dt.getGameTimeDeltaPartialTick(false), 1); module(g, Module.JERVIS, mc, p, dt.getGameTimeDeltaPartialTick(false), 1); return; } // so o Comunicador, sem visor
        if (helmet == null || !mc.options.getCameraType().isFirstPerson() && mc.screen != null) return;
        RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc();
        float pt = dt.getGameTimeDeltaPartialTick(false), t = boot + pt;
        if (boot < 100 && t < 46) { boot(g, mc, t); if (t < (neon() ? 38 : 26)) return; }
        float in = boot >= 100 ? 1 : neon() ? Mth.clamp((t - 38) / 8, 0, 1) : Mth.clamp((t - 26) / 18, 0, 1);
        if (Suit.energy(p) <= 0 && !p.isCreative()) { // sem carga: so o essencial
            module(g, Module.STATUS, mc, p, pt, in * .6f); module(g, Module.ALERTS, mc, p, pt, in); return;
        }
        if (ExoConfig.get(ExoConfig.HUD_BRACKETS)) for (LivingEntity e : THREATS) if (e.isAlive()) bracket(g, mc, e, pt, in);
        SpecialFx.overlay(g, mc, p, pt, in); if (JervisClient.on() || JervisClient.marked()) JervisClient.overlay(g, mc, p, pt, in);
        for (Module m : Module.values()) module(g, m, mc, p, pt, in);
    }

    public static void module(GuiGraphics g, Module m, Minecraft mc, LocalPlayer p, float pt, float a) {
        if (!m.on || !m.fits()) return;
        float k = ExoConfig.get(ExoConfig.HUD_SCALE).floatValue();
        g.pose().pushPose();
        g.pose().translate(left(m, g.guiWidth()), top(m, g.guiWidth(), g.guiHeight()), 0);
        g.pose().scale(k, k, 1);
        int c = accent(p);
        switch (m) {
            case STATUS -> status(g, p, c, a);
            case COMPASS -> { if (helmet == null || helmet.tier >= 2) compass(g, mc, p, c, a, pt); }
            case TARGET -> target(g, mc, p, c, a, pt);
            case FLIGHT -> { if (helmet == null || Suit.state(p).has(SuitState.FLIGHT) || mc.screen instanceof dev.exoarmors.client.screen.HudScreen) flight(g, mc, p, c, a); }
            case ABILITIES -> abilities(g, p, c, a, pt);
            case AIR -> { boolean demo = mc.screen instanceof dev.exoarmors.client.screen.HudScreen; if (demo || DeepClient.shows(p)) air(g, p, c, a, demo); }
            case ALERTS -> alerts(g, p, a);
            case RADAR -> radar(g, p, c, a, pt); case REACTOR -> reactor(g, p, c, a, mc.screen instanceof dev.exoarmors.client.screen.HudScreen); case JERVIS -> { g.pose().translate(0, 0, 60); JervisClient.talk(g, 196, a, mc.screen instanceof dev.exoarmors.client.screen.HudScreen); }
        }
        g.pose().popPose();
    }

    private static float scale() { return ExoConfig.get(ExoConfig.HUD_SCALE).floatValue(); }
    /** O ar mora em cima da barra de fome ate alguem arrasta-lo para outro lugar. */
    public static float left(Module m, int gw) { return m.docked() ? gw / 2f + 91 - m.w() * scale() : 6 + m.x * (gw - 12 - m.w() * scale()); }
    /** Posicao vertical; sobe o modulo se ele fosse cobrir a hotbar ou as barras de vida e fome. */
    public static float top(Module m, int gw, int gh) {
        if (m.docked()) return gh - Minecraft.getInstance().gui.rightHeight + 9.5f - m.h() * scale(); // logo acima da fome, ou das bolhas quando elas voltam
        float k = scale(), x = left(m, gw), y = 6 + m.y * (gh - 12 - m.h() * k);
        boolean over = x + m.w() * k > gw / 2f - 87 && x < gw / 2f + 87 && y + m.h() * k > gh - 52;
        return over ? gh - 54 - m.h() * k : y;
    }

    /** Ar do capacete, na linguagem de cada armadura: manometro e nixies na MK1.5, painel na MK2, placa de neon da MK3 em diante. */
    private static void air(GuiGraphics g, LocalPlayer p, int c, float a, boolean demo) {
        SuitState s = Suit.state(p); int max = demo ? 1200 : s.airMax, left = demo ? 840 : max - s.air; float k = max < 0 ? 1 : Mth.clamp(left / (float) max, 0, 1), o = fade(a), beat = k < .25f ? .55f + .45f * Mth.sin(p.tickCount * (k < .1f ? .8f : .4f)) : 1; String n = tr("air"), t = max < 0 ? "\u221E" : Air.clock(left);
        if (steam()) { // plaquinha com um manometro e os segundos em nixies
            Steam.frame(g, Steam.PLATE, 5, 0, 76, 11, o); Steam.gauge(g, 0, -2, 15, k, o); small(g, n, 18, 3, Steam.CREAM, a); if (max > 0 && left < 2000) { Steam.nixie(g, 53, 1, 9, (left + 19) / 20, 2, o * beat); small(g, "s", 73, 3, Steam.AMBER, a); } else right(g, t, 76, 3, Steam.AMBER, a * beat); return; }
        if (neon()) { int c2 = Neon.second(c), col = k < .1f ? Neon.BAD : k < .25f ? Neon.WARN : c2; Neon.plate(g, 0, 0, 81, 11, 3, c, c2, o); small(g, n, 5, 3, c, a); Neon.bar(g, 17, 3, 36, 5, k, 9, col, o * beat); right(g, t, 77, 3, col, a * beat); return; }
        int col = k < .1f ? 0xFF4E3C : k < .25f ? 0xFFC23C : c; g.fill(0, 0, 81, 11, alpha(0x070A10, a * .5f)); g.fill(0, 0, 5, 1, alpha(c, a)); g.fill(0, 0, 1, 5, alpha(c, a)); g.fill(76, 10, 81, 11, alpha(c, a)); g.fill(80, 6, 81, 11, alpha(c, a)); small(g, n, 4, 3, c, a); bar(g, 17, 4, 36, 3, k, col, a * beat); right(g, t, 77, 3, k < .25f ? col : 0xEAF2F8, a * beat);
    }
    /** Manometro com a carga, tres valvulas com a porcentagem e uma lampada por peca. */
    private static void gauges(GuiGraphics g, LocalPlayer p, float a) {
        float f = fade(a), t = p.tickCount * .9f, shake = shownEnergy > 0 ? Mth.sin(t) * .005f + (Suit.state(p).has(SuitState.FIRING) ? Mth.sin(t * 2.7f) * .03f : 0) : 0;
        Steam.frame(g, Steam.PLATE, 16, 3, 102, 41, f); Steam.gauge(g, 0, 0, 44, shownEnergy + shake, f);
        SuitType t0 = Suit.core(p) != null ? Suit.core(p) : helmet; { String nm = t0.title().getString(); float k = Math.min(1, 68f / Minecraft.getInstance().font.width(nm)); g.pose().pushPose(); g.pose().translate(47, 8 + (1 - k) * 4, 0); g.pose().scale(k, k, 1); text(g, nm, 0, 0, Steam.CREAM, a); g.pose().popPose(); }
        Steam.nixie(g, 46, 18, 14, Math.round(shownEnergy * 100), 3, f); text(g, "%", 75, 21, Steam.AMBER, a);
        String fe = fmt(Suit.energy(p)) + " FE"; small(g, fe, 111 - Minecraft.getInstance().font.width(fe) * sm(), 34, Steam.CREAM, a * .9f);
        for (int i = 0; i < 4; i++) { ItemStack s = p.getItemBySlot(Suit.SLOTS[i]); float h = Suit.type(s) == null ? -1 : 1 - s.getDamageValue() / (float) Math.max(1, s.getMaxDamage()); Steam.bulb(g, 44 + i * 8, 32, 10, h < 0 ? 0 : h > .5f ? 1 : h > .2f ? 2 : p.tickCount / 6 % 2 == 0 ? 3 : 0, f); }
        if (Suit.state(p).has(SuitState.MINING)) icon(g, ClientEvents.icon(Net.Key.MINING), 97, 17, 12, Steam.AMBER, f); // martelo ligado
    }
    private static void status(GuiGraphics g, LocalPlayer p, int c, float a) {
        if (steam()) { gauges(g, p, a); return; }
        if (neon()) { vitals(g, p, c, a); return; }
        panel(g, 0, 0, 118, 44, c, a);
        SuitType t = Suit.core(p) != null ? Suit.core(p) : helmet;
        // boneco: cada parte muda de cor com a integridade da peca
        int[][] r = {{9, 5, 8, 7}, {8, 13, 10, 11}, {9, 25, 8, 8}, {8, 34, 10, 4}};
        for (int i = 0; i < 4; i++) {
            ItemStack s = p.getItemBySlot(Suit.SLOTS[i]);
            boolean exo = Suit.type(s) != null;
            float f = exo ? 1 - s.getDamageValue() / (float) Math.max(1, s.getMaxDamage()) : 0;
            int col = !exo ? 0x55606C : f > .5f ? c : f > .2f ? 0xFFC23C : 0xFF4E3C;
            g.fill(r[i][0], r[i][1], r[i][0] + r[i][2], r[i][1] + r[i][3], alpha(col, a * (exo ? .85f : .3f)));
            if (i == 1) { g.fill(5, 13, 7, 23, alpha(col, a * .7f)); g.fill(19, 13, 21, 23, alpha(col, a * .7f)); }
        }
        text(g, t == null ? "MK--" : t.title().getString(), 28, 6, c, a);
        int ec = shownEnergy < .15f ? 0xFF4E3C : c;
        bar(g, 28, 18, 84, 6, shownEnergy, ec, a);
        small(g, Math.round(shownEnergy * 100) + "%", 28, 28, ec, a);
        String fe = fmt(Suit.energy(p)) + " FE";
        small(g, fe, 112 - Minecraft.getInstance().font.width(fe) * sm(), 28, 0xC8D2DC, a * .85f);
        SuitState s = Suit.state(p);
        boolean broken = s.has(SuitState.BROKEN);
        String mode = broken ? tr("shield_broken", back()) : s.has(SuitState.SHIELD) ? ExoConfig.get(ExoConfig.SHIELD_LIMIT) <= 0 ? tr("shield_on") : tr("shield_left", Math.round(100 * shieldLeft(p))) : s.has(SuitState.MINING) ? tr(s.has(SuitState.AREA) ? "mine_area" : "mine_on") : tr("nominal");
        small(g, mode, 28, 36, broken ? 0xFF6B5A : s.has(SuitState.SHIELD) && shieldLeft(p) < .4f ? 0xFFC23C : 0x8FA0B0, a * .85f);
    }

    /** MK3: carga com consumo e tempo restante, casco por peca e escudo. */
    private static void vitals(GuiGraphics g, LocalPlayer p, int c, float a) {
        int c2 = Neon.second(c); SuitState s = Suit.state(p); SuitType t = Suit.core(p) != null ? Suit.core(p) : helmet; panel(g, 0, 0, 152, Module.STATUS.h(), c, a);
        head(g, t.title().getString(), 8, 5, c, a);
        String mode = s.has(SuitState.MINING) ? tr(s.has(SuitState.AREA) ? "mine_area" : "mine_on") : ""; right(g, mode, 140, 7, c2, a);
        int ec = shownEnergy < .15f ? Neon.BAD : shownEnergy < .3f ? Neon.WARN : c; String pc = Math.round(shownEnergy * 100) + "%";
        text(g, pc, 8, 17, mix(ec, 0xFFFFFF, .3f), a); Neon.bar(g, 36, 17, 108, 7, shownEnergy, 24, ec, fade(a));
        small(g, fmt(Suit.energy(p)) + " FE", 8, 28, Neon.TEXT, a); String w = flow == 0 ? tr("idle") : (flow > 0 ? "+" : "-") + fmt(Math.abs(flow)) + " FE/s"; if (flow < 0) { int sec = (int) (Suit.energy(p) / -flow); w += "  " + tr("left", sec >= 3600 ? sec / 3600 + "h" + String.format(Locale.ROOT, "%02d", sec / 60 % 60) : sec >= 60 ? sec / 60 + "min" : sec + "s"); }
        right(g, w, 144, 28, flow < 0 ? Neon.WARN : flow > 0 ? c2 : Neon.DIM, a);
        fit(g, tr("hull"), 8, 39, 26, Neon.DIM, a);
        for (int i = 0; i < 4; i++) {
            ItemStack q = p.getItemBySlot(Suit.SLOTS[i]); boolean exo = Suit.type(q) != null; float f = exo ? 1 - q.getDamageValue() / (float) Math.max(1, q.getMaxDamage()) : 0; int x = 36 + i * 27, col = !exo ? Neon.DIM : f > .5f ? c : f > .2f ? Neon.WARN : Neon.BAD;
            Neon.bar(g, x, 38, 26, 3, f, 5, col, fade(a)); String n = exo ? Math.round(f * 100) + "%" : "--"; small(g, n, x + 12 - width(n) / 2, 43, exo ? Neon.TEXT : Neon.DIM, a);
        }
        boolean on = s.has(SuitState.SHIELD) || s.has(SuitState.DOME), broken = s.has(SuitState.BROKEN); float left = broken ? 0 : shieldLeft(p); int sc = broken ? Neon.BAD : on ? left < .4f ? Neon.WARN : c2 : Neon.DIM;
        if (Suit.core(p) == SuitType.MK36 && helmet == SuitType.MK36) { int n = SpecialFx.home(p); fit(g, tr("bees"), 8, 63, 26, Neon.DIM, a); Neon.bar(g, 36, 63, 74, 4, n / (float) Hive.BEES, Hive.BEES, c2, fade(a)); right(g, n + "/" + Hive.BEES, 144, 62, Neon.TEXT, a); }
        fit(g, tr(s.has(SuitState.DOME) ? "dome" : "shield"), 8, 53, 26, Neon.DIM, a); Neon.bar(g, 36, 53, 74, 4, broken ? 1 - Mth.clamp(back() * 20f / ExoConfig.get(ExoConfig.SHIELD_RESTORE), 0, 1) : on ? left : 0, 12, sc, fade(a));
        right(g, broken ? back() + "s" : on ? Math.round(left * 100) + "%" : tr("off"), 144, 52, sc, a);
    }
    /** MK3: hostis e jogadores em volta, com a frente para cima. */
    private static void radar(GuiGraphics g, LocalPlayer p, int c, float a, float pt) {
        float o = fade(a), cx = 34, cy = 34, R = 31, yaw = p.getViewYRot(pt), sweep = (System.currentTimeMillis() % 2600) / 2600f * Mth.TWO_PI; int c2 = Neon.second(c);
        g.flush(); RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc(); RenderSystem.disableCull(); RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionColorShader);
        dev.exoarmors.client.screen.RadialScreen.ring(g, cx, cy, 0, R, 0, Math.PI * 2, Neon.a(Neon.INK, .55f * o), Neon.a(Neon.INK, .75f * o));
        for (int i = 0; i < 8; i++) dev.exoarmors.client.screen.RadialScreen.ring(g, cx, cy, 0, R, sweep - i * .09, sweep - i * .09 + .09, Neon.a(c, .05f * o), Neon.a(c, (.26f - i * .03f) * o));
        dev.exoarmors.client.screen.RadialScreen.ring(g, cx, cy, R * .5f, R * .5f + .6f, 0, Math.PI * 2, Neon.a(c, .3f * o), Neon.a(c, .3f * o));
        for (int i = 0; i < 4; i++) dev.exoarmors.client.screen.RadialScreen.ring(g, cx, cy, R, R + 1.4f, i * Math.PI / 2 + .12, (i + 1) * Math.PI / 2 - .12, Neon.a(i % 2 == 0 ? c : c2, .9f * o), Neon.a(i % 2 == 0 ? c : c2, .9f * o));
        RenderSystem.enableCull();
        g.fill(33, 32, 35, 36, Neon.a(0xFFFFFF, .9f * o)); g.fill(34, 4, 35, 8, Neon.a(0xFFFFFF, .7f * o));
        double range = ExoConfig.get(ExoConfig.THREAT_RANGE); int foes = 0; float sin = Mth.sin(yaw * Mth.DEG_TO_RAD), cos = Mth.cos(yaw * Mth.DEG_TO_RAD);
        for (LivingEntity e : BLIPS) {
            if (!e.isAlive()) continue; boolean foe = e instanceof Enemy; if (foe) foes++; Vec3 d = e.getPosition(pt).subtract(p.getPosition(pt)); double fwd = -d.x * sin + d.z * cos, side = -d.x * cos - d.z * sin;
            float k = (float) ((R - 3) / range), x = cx + (float) side * k, y = cy - (float) fwd * k; double len = Math.hypot(x - cx, y - cy); if (len > R - 2) continue;
            int X = Math.round(x), Y = Math.round(y), col = Neon.a(foe ? Neon.BAD : 0xFFFFFF, o); g.fill(X - 1, Y - 1, X + 1, Y + 1, col);
            if (d.y > 3) g.fill(X - 1, Y - 3, X + 1, Y - 2, col); else if (d.y < -3) g.fill(X - 1, Y + 2, X + 1, Y + 3, col); // acima ou abaixo
        }
        String n = foes == 0 ? tr("clear") : foes == 1 ? tr("threats.one") : tr("threats", foes); small(g, n, 34 - width(n) / 2, 70, foes == 0 ? Neon.DIM : Neon.BAD, a);
    }

    private static void compass(GuiGraphics g, Minecraft mc, LocalPlayer p, int c, float a, float pt) {
        if (neon()) { band(g, mc, p, c, a, pt); return; }
        float yaw = Mth.positiveModulo(p.getViewYRot(pt) + 180, 360);
        String[] n = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        for (int d = 0; d < 360; d += 15) {
            float o = Mth.wrapDegrees(d - yaw);
            if (Math.abs(o) > 62) continue;
            int x = 85 + Math.round(o * 1.32f); float f = a * (1 - Math.abs(o) / 70);
            if (d % 45 == 0) { String s = n[d / 45]; text(g, s, x - mc.font.width(s) / 2, 2, d == 0 ? c : 0xDDE6EE, f); } else g.fill(x, 5, x + 1, 9, alpha(0x9AA8B6, f * .7f));
        }
        for (GlobalPos dock : Research.of(p).docks) if (dock.dimension() == p.level().dimension() && !dev.exoarmors.compat.Ships.away(p.level(), dock.pos())) { // direcao das docas vinculadas
            Vec3 at = dev.exoarmors.compat.Ships.real(p.level(), dock.pos()); float to = (float) Math.toDegrees(Math.atan2(at.x - p.getX(), -(at.z - p.getZ()))), o = Mth.clamp(Mth.wrapDegrees(to - yaw), -62, 62);
            int x = 85 + Math.round(o * 1.32f); g.fill(x - 1, 11, x + 2, 14, alpha(0xFFFFFF, a));
        }
        g.fill(8, 12, 162, 13, alpha(c, a * .35f)); g.fill(84, 11, 87, 14, alpha(c, a));
        String s = String.format(Locale.ROOT, "%03d°", (int) yaw);
        if (ExoConfig.get(ExoConfig.HUD_CLOCK)) { long d = (mc.level.getDayTime() + 6000) % 24000; s += String.format(Locale.ROOT, "   %02d:%02d", d / 1000, d % 1000 * 60 / 1000); }
        small(g, s, 85 - mc.font.width(s) * sm() / 2, 17, 0xB8C4D0, a);
    }

    /** MK3: faixa de rumo com hostis e docas marcados, hora e posicao. */
    private static void band(GuiGraphics g, Minecraft mc, LocalPlayer p, int c, float a, float pt) {
        float yaw = Mth.positiveModulo(p.getViewYRot(pt) + 180, 360); int c2 = Neon.second(c), mid = 98; String[] n = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        Neon.slash(g, 6, 13, 78, 1, c, fade(a * .6f)); Neon.slash(g, 112, 13, 78, 1, c, fade(a * .6f)); Neon.slash(g, 0, 10, 3, 6, c2, fade(a)); Neon.slash(g, 190, 10, 3, 6, c2, fade(a)); Neon.frame(g, mid - 13, 0, 26, 14, 5, c, fade(a));
        for (int d = 0; d < 360; d += 15) {
            float o = Mth.wrapDegrees(d - yaw); if (Math.abs(o) > 64) continue; int x = mid + Math.round(o * 1.42f); float f = a * (1 - Math.abs(o) / 74);
            if (d % 45 == 0) { String s = n[d / 45]; text(g, s, x - mc.font.width(s) / 2, 3, d == 0 ? c2 : Neon.TEXT, f); } else g.fill(x, 5, x + 1, 9, alpha(c, f * .8f));
        }
        for (LivingEntity e : BLIPS) if (e instanceof Enemy && e.isAlive()) { float o = Mth.wrapDegrees(bearing(p, e.getX(), e.getZ()) - yaw); if (Math.abs(o) < 64) { int x = mid + Math.round(o * 1.42f); g.fill(x, 11, x + 1, 13, alpha(Neon.BAD, a)); g.fill(x - 1, 9, x + 2, 11, alpha(Neon.BAD, a)); } }
        for (GlobalPos dock : Research.of(p).docks) if (dock.dimension() == p.level().dimension() && !dev.exoarmors.compat.Ships.away(p.level(), dock.pos())) { Vec3 at = dev.exoarmors.compat.Ships.real(p.level(), dock.pos()); int x = mid + Math.round(Mth.clamp(Mth.wrapDegrees(bearing(p, at.x, at.z) - yaw), -64, 64) * 1.42f); g.fill(x - 1, 15, x + 2, 16, alpha(0xFFFFFF, a)); g.fill(x, 14, x + 1, 17, alpha(0xFFFFFF, a)); }
        String s = String.format(Locale.ROOT, "%03d°", (int) yaw); small(g, s, mid - width(s) / 2, 17, mix(c, 0xFFFFFF, .4f), a);
        if (ExoConfig.get(ExoConfig.HUD_CLOCK)) { long d = (mc.level.getDayTime() + 6000) % 24000; right(g, String.format(Locale.ROOT, "%02d:%02d", d / 1000, d % 1000 * 60 / 1000), mid - 16, 17, Neon.DIM, a); }
        small(g, p.getBlockX() + "  " + p.getBlockY() + "  " + p.getBlockZ(), mid + 16, 17, Neon.DIM, a);
    }
    private static float bearing(LocalPlayer p, double x, double z) { return (float) Math.toDegrees(Math.atan2(x - p.getX(), -(z - p.getZ()))); }

    private static String mod(ResourceLocation id) { return ModList.get().getModContainerById(id.getNamespace()).map(m -> m.getModInfo().getDisplayName()).orElse(id.getNamespace()); }
    /** Colheita: porcentagem de crescimento, ou -1. */
    private static int grown(net.minecraft.world.level.block.state.BlockState st) {
        var b = st.getBlock(); if (!(b instanceof net.minecraft.world.level.block.CropBlock || b instanceof net.minecraft.world.level.block.StemBlock || b instanceof net.minecraft.world.level.block.NetherWartBlock || b instanceof net.minecraft.world.level.block.CocoaBlock || b instanceof net.minecraft.world.level.block.SweetBerryBushBlock)) return -1;
        for (var q : st.getProperties()) if (q instanceof net.minecraft.world.level.block.state.properties.IntegerProperty i && i.getName().equals("age")) return 100 * st.getValue(i) / Collections.max(i.getPossibleValues());
        return -1;
    }
    private static void target(GuiGraphics g, Minecraft mc, LocalPlayer p, int c, float a, float pt) {
        int W = Module.TARGET.w();
        if (entity != null && entity.isAlive()) {
            boolean foe = entity instanceof Enemy; int col = foe ? neon() ? Neon.BAD : 0xFF7A5C : c; LivingEntity l = entity instanceof LivingEntity q && !(q instanceof net.minecraft.world.entity.decoration.ArmorStand) ? q : null;
            String d = String.format(Locale.ROOT, "%.0fm", entity.distanceTo(p)), m = mod(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
            panel(g, 0, 0, W, l == null ? 26 : 43, col, a);
            head(g, mc.font.plainSubstrByWidth(entity.getDisplayName().getString(), W - 42), 7, 5, col, a); right(g, d, W - 8, neon() ? 8 : 6, 0xC8D2DC, a); small(g, m, 7, l == null ? 16 : 34, steam() ? Steam.DIM : 0x9AA8B6, a);
            if (l == null) return;
            bar(g, 7, 16, W - 14, 5, l.getHealth() / l.getMaxHealth(), col, a);
            small(g, String.format(Locale.ROOT, "%.0f / %.0f", l.getHealth(), l.getMaxHealth()), 7, 24, 0xDDE6EE, a);
            if (l.getArmorValue() > 0) right(g, tr("armor", l.getArmorValue()), W - 8, 24, 0x9AA8B6, a);
            if (neon()) { String k = tr(l instanceof net.minecraft.world.entity.player.Player ? "player" : foe ? "hostile" : "neutral"); right(g, k, W - 8, 34, foe ? Neon.BAD : Neon.second(c), a); }
        } else if (block != null) {
            var st = mc.level.getBlockState(block);
            if (st.isAir()) return;
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(st.getBlock());
            Net.ScanReply r = scan != null && scan.pos().equals(block) ? scan : null;
            boolean rich = r != null && (r.energyMax() > 0 || r.slots() > 0 || !r.fluid().isEmpty());
            double gap = dev.exoarmors.compat.Ships.distanceSqr(mc.level, block, p.position()); if (!rich && gap > 400) return; // paisagem distante nao polui a tela
            int age = grown(st); boolean near = gap < 49, bare = near && !p.isCreative() && st.requiresCorrectToolForDrops() && !Mole.worn(p) && !p.hasCorrectToolForDrops(st) && !Suit.state(p).has(SuitState.MINING);
            int rows = (age >= 0 ? 1 : 0) + (bare ? 1 : 0) + (r == null ? 0 : (r.energyMax() > 0 ? 1 : 0) + (r.slots() > 0 ? 1 : 0) + (r.fluid().isEmpty() ? 0 : 1)), y = 24;
            panel(g, 0, 0, W, 25 + rows * 9, c, a * (rich ? 1 : .7f));
            ItemStack icon = st.getBlock().getCloneItemStack(mc.level, block, st);
            if (!icon.isEmpty()) g.renderItem(icon, 4, 4);
            text(g, mc.font.plainSubstrByWidth(st.getBlock().getName().getString(), W - 34), 24, 4, 0xEAF2F8, a);
            small(g, mod(id), 24, 14, c, a * .9f);
            if (age >= 0) { small(g, tr("grown", age), 7, y, age >= 100 ? 0x7CE0A0 : 0xDDE6EE, a); y += 9; }
            if (bare) { fit(g, tr("wrong_tool"), 7, y, W - 14, 0xFFC23C, a); y += 9; }
            if (r == null) return;
            if (r.energyMax() > 0) { small(g, "FE", 7, y, 0x9AA8B6, a); bar(g, 20, y, 52, 5, Mth.clamp(r.energy() / (float) r.energyMax(), 0, 1), c, a); small(g, fmt(r.energy()) + "/" + fmt(r.energyMax()), 76, y, 0xDDE6EE, a); y += 9; }
            if (r.slots() > 0) { small(g, tr("slots", r.used(), r.slots()), 7, y, 0xDDE6EE, a); y += 9; }
            if (!r.fluid().isEmpty()) small(g, mc.font.plainSubstrByWidth(r.fluid().getHoverName().getString(), 100) + "  " + fmt(r.fluid().getAmount()) + " mB", 7, y, 0x86C8FF, a);
        }
    }

    private static void flight(GuiGraphics g, Minecraft mc, LocalPlayer p, int c, float a) {
        if (neon()) { // velocidade em relacao ao maximo do turbo, numa coluna inclinada
            float top = (float) (ExoConfig.get(ExoConfig.of(Suit.core(p) == null ? helmet : Suit.core(p)).flightSpeed) * 20), v = Mth.clamp((float) speed / Math.max(1, top), 0, 1); Neon.plate(g, 0, 0, 84, 42, c, fade(a * .8f)); int n = 9; for (int i = 0; i < n; i++) Neon.slash(g, 2.5f + i * .25f, 37 - i * 3.8f, 4 + i * .15f, 2.6f, i > 6 ? Neon.second(c) : c, fade(a * (i < Math.ceil(v * n) ? 1 : .18f)));
            g.pose().pushPose(); g.pose().translate(5, 3, 0); readings(g, mc, p, c, a); g.pose().popPose(); return;
        }
        g.fill(0, 0, 1, 44, alpha(c, a * .6f));
        for (int i = 0; i < 9; i++) g.fill(1, i * 5 + 1, i % 4 == 0 ? 6 : 4, i * 5 + 2, alpha(c, a * .5f));
        readings(g, mc, p, c, a);
    }
    private static void readings(GuiGraphics g, Minecraft mc, LocalPlayer p, int c, float a) {
        head(g, String.format(Locale.ROOT, "%.0f", speed * 3.6), 10, 2, neon() ? c : 0xEAF2F8, a); small(g, "km/h", 12 + mc.font.width(String.format(Locale.ROOT, "%.0f", speed * 3.6)), 4, 0x9AA8B6, a);
        int ground = p.getBlockY();
        BlockPos.MutableBlockPos q = p.blockPosition().mutable();
        while (q.getY() > mc.level.getMinBuildHeight() && mc.level.getBlockState(q).isAir()) q.move(Direction.DOWN);
        small(g, tr("altitude", ground), 10, neon() ? 13 : 16, 0xC8D2DC, a); small(g, tr("ground", Math.max(0, ground - q.getY() - 1)), 10, neon() ? 21 : 25, 0xC8D2DC, a);
        small(g, tr(Suit.state(p).has(SuitState.BOOST) ? "boosting" : "hovering"), 10, neon() ? 29 : 35, c, a);
    }

    // ---- escudo: o servidor conta; aqui so se repete a conta para mostrar
    private static final ArrayDeque<float[]> BLOWS = new ArrayDeque<>(); private static int brokenAt = -1;
    static void blow(float d) { BLOWS.add(new float[]{Minecraft.getInstance().player.tickCount, d}); }
    private static float shieldLeft(LocalPlayer p) { double l = SuitServer.shieldLimit(p); float sum = 0; for (float[] b : BLOWS) sum += b[1]; return l <= 0 ? 1 : Mth.clamp(1 - sum / (float) l, 0, 1); }
    private static int back() { int t = brokenAt < 0 ? 0 : Minecraft.getInstance().player.tickCount - brokenAt; return Math.max(1, (ExoConfig.get(ExoConfig.SHIELD_RESTORE) - t + 19) / 20); }
    private static void shield(LocalPlayer p) {
        BLOWS.removeIf(b -> p.tickCount - b[0] >= ExoConfig.get(ExoConfig.SHIELD_WINDOW) || b[0] > p.tickCount);
        if (!Suit.state(p).has(SuitState.BROKEN)) brokenAt = -1; else if (brokenAt < 0 || brokenAt > p.tickCount) { brokenAt = p.tickCount; BLOWS.clear(); }
    }

    static int flash; // destaca o nome logo apos trocar de habilidade
    static void icon(GuiGraphics g, int i, int x, int y, int size, int rgb, float a) {
        if (i >= 100) { NanoIcons.draw(g, i - 100, x, y, size, rgb, a); return; } g.flush(); RenderSystem.enableBlend(); RenderSystem.setShaderColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, a);
        g.blit(ICONS, x, y, size, size, i * 12, 0, 12, 12, 204, 12); RenderSystem.setShaderColor(1, 1, 1, 1);
    }
    private static void abilities(GuiGraphics g, LocalPlayer p, int c, float a, float pt) {
        List<Net.Key> can = ClientEvents.available(p); if (can.isEmpty()) return;
        Net.Key k = can.contains(ClientEvents.selected) ? ClientEvents.selected : can.get(0); SuitType t = Suit.core(p);
        var font = Minecraft.getInstance().font; float op = a * ExoConfig.get(ExoConfig.HUD_OPACITY).floatValue();
        boolean on = ClientEvents.active(p, k);
        if (steam()) { // mostrador com o icone, nome gravado e teclas de maquina de escrever
            Steam.frame(g, Steam.PLATE, 0, 2, 98, 28, op); Steam.dial(g, 82, 0, 30, op); icon(g, ClientEvents.icon(k), 88, 6, 18, on || flash > 0 ? 0xC04A10 : Steam.INK, op);
            Item cd = wait(t, k); float w = cd == null ? 0 : p.getCooldowns().getCooldownPercent(cd, pt); if (w > 0) Steam.needle(g, 97, 15, 12, 360 * w, op);
            String nm = Component.translatable(ClientEvents.keyId(k, t)).getString(); float fit = Math.min(1, 72f / font.width(nm)); g.pose().pushPose(); g.pose().translate(8, 6 + (1 - fit) * 4, 0); g.pose().scale(fit, fit, 1); text(g, nm, 0, 0, flash > 0 ? 0xFFFFFF : Steam.CREAM, a); g.pose().popPose();
            cap(g, 7, 15, ClientEvents.USE, "use", a); cap(g, 44, 15, ClientEvents.MENU, "menu", a); return;
        }
        if (neon()) { arsenal(g, p, can, k, t, c, a, pt); return; }
        panel(g, 0, 0, 112, 30, c, a);
        g.fill(4, 4, 26, 26, alpha(on ? c : 0x05070B, a * (on ? .35f : .5f)));
        icon(g, ClientEvents.icon(k), 6, 6, 18, on || flash > 0 ? 0xFFFFFF : c, op);
        Item cd = wait(t, k);
        float w = cd == null ? 0 : p.getCooldowns().getCooldownPercent(cd, pt);
        if (w > 0) g.fill(4, 4, 26, 4 + Math.round(22 * w), alpha(0x000000, a * .65f));
        String nm = Component.translatable(ClientEvents.keyId(k, t)).getString(); float fit = Math.min(1, 79f / font.width(nm));
        g.pose().pushPose(); g.pose().translate(30, 5 + (1 - fit) * 4, 0); g.pose().scale(fit, fit, 1); text(g, nm, 0, 0, flash > 0 ? 0xFFFFFF : c, a); g.pose().popPose();
        String keys = "[" + ClientEvents.USE.getTranslatedKeyMessage().getString() + "] " + tr("use") + "   [" + ClientEvents.MENU.getTranslatedKeyMessage().getString() + "] " + tr("menu"); float kf = Math.min(1, 79f / (font.width(keys) * sm()));
        g.pose().pushPose(); g.pose().translate(30, 17, 0); g.pose().scale(kf, kf, 1); small(g, keys, 0, 0, 0xB8C4D0, a); g.pose().popPose();
        if (t != null && ExoConfig.of(t).callable.get() && Research.feature(p, Research.RECALL) && !Research.of(p).docks.isEmpty()) small(g, "[" + ClientEvents.CALL.getTranslatedKeyMessage().getString() + "] " + tr("return"), 2, -8, 0xB8C4D0, a);
        int x = 108; // o que esta ligado agora
        for (Net.Key q : new Net.Key[]{Net.Key.SHIELD, Net.Key.NIGHT_VISION, Net.Key.MINING, Net.Key.FLIGHT}) if (q != k && ClientEvents.active(p, q)) { x -= 11; g.fill(x, -11, x + 10, -1, alpha(0x070A10, a * .5f)); icon(g, ClientEvents.icon(q), x + 1, -10, 8, c, op); }
    }

    /** Item cuja espera vale para a habilidade. */
    private static Item wait(SuitType t, Net.Key k) { return t == null ? null : k == Net.Key.BEAM ? SuitServer.beamKey(t) : k == Net.Key.SECONDARY ? Reg.SUITS.get(t).get(ArmorItem.Type.CHESTPLATE).get() : k == Net.Key.ZIPLINE || k == Net.Key.HARPOON ? Reg.SUITS.get(t).get(ArmorItem.Type.LEGGINGS).get() : null; }
    private static float ready(LocalPlayer p, SuitType t, Net.Key k, float pt) { Item i = wait(t, k); return i == null ? 1 : 1 - p.getCooldowns().getCooldownPercent(i, pt); }
    /** MK3: habilidade escolhida, zangoes voltando ao encaixe, recarga do feixe e o que esta ligado. */
    private static void arsenal(GuiGraphics g, LocalPlayer p, List<Net.Key> can, Net.Key k, SuitType t, int c, float a, float pt) {
        var font = Minecraft.getInstance().font; int c2 = Neon.second(c); float o = fade(a), r = ready(p, t, k, pt); boolean on = ClientEvents.active(p, k); Neon.plate(g, 0, 0, 148, 46, c, o);
        Neon.plate(g, 6, 6, 24, 24, 5, on ? c2 : c, on ? c2 : c, o); if (r < 1) g.fill(8, 8, 28, 8 + Math.round(20 * (1 - r)), alpha(c, a * .35f)); icon(g, ClientEvents.icon(k), 9, 9, 18, r < 1 ? Neon.DIM : on || flash > 0 ? 0xFFFFFF : mix(c, 0xFFFFFF, .35f), o);
        String nm = Component.translatable(ClientEvents.keyId(k, t)).getString(); float w = Math.min(1, 100f / font.width(nm)); g.pose().pushPose(); g.pose().translate(36, 7 + (1 - w) * 4, 0); g.pose().scale(w, w, 1); Neon.title(g, nm, 0, 0, flash > 0 ? 0xFFFFFF : c, o); g.pose().popPose();
        fit(g, "[" + ClientEvents.USE.getTranslatedKeyMessage().getString() + "] " + tr("use") + "   [" + ClientEvents.MENU.getTranslatedKeyMessage().getString() + "] " + tr("menu"), 36, 20, 102, Neon.TEXT, a * .85f);
        int x = 8;
        if (can.contains(Net.Key.SECONDARY) && t != SuitType.MK36) { float d = ready(p, t, Net.Key.SECONDARY, pt); icon(g, ClientEvents.icon(Net.Key.SECONDARY), x, 33, 8, Neon.DIM, o); for (int i = 0; i < 6; i++) { float f = Mth.clamp(d * 6 - i, 0, 1); Neon.slash(g, x + 11 + i * 7, 34, 4, 6, f >= 1 ? c2 : c, fade(a * (f >= 1 ? 1 : .15f + .4f * f))); } x += 62; }
        if (can.contains(Net.Key.BEAM)) { float d = ready(p, t, Net.Key.BEAM, pt); icon(g, ClientEvents.icon(Net.Key.BEAM), x, 33, 8, Neon.DIM, o); Neon.bar(g, x + 11, 34, 58, 6, d, 9, d >= 1 ? c2 : c, o); }
        if (t != null && ExoConfig.of(t).callable.get() && Research.feature(p, Research.RECALL) && !Research.of(p).docks.isEmpty()) small(g, "[" + ClientEvents.CALL.getTranslatedKeyMessage().getString() + "] " + tr("return"), 2, -9, Neon.DIM, a);
        int q = 148; for (Net.Key i : new Net.Key[]{Net.Key.SHIELD, Net.Key.DOME, Net.Key.CLOAK, Net.Key.THERMAL, Net.Key.NIGHT_VISION, Net.Key.MINING, Net.Key.FLIGHT}) if (i != k && ClientEvents.active(p, i)) { q -= 13; Neon.plate(g, q, -14, 12, 12, 3, c2, c2, o); icon(g, ClientEvents.icon(i), q + 2, -12, 8, 0xFFFFFF, o); }
    }

    private static void cap(GuiGraphics g, int x, int y, KeyMapping k, String what, float a) {
        String s = k.getTranslatedKeyMessage().getString(); var f = Minecraft.getInstance().font;
        if (s.length() == 1) { Steam.key(g, x, y, 12, fade(a)); int c = alpha(Steam.INK, a); if (c >>> 24 > 8) g.drawString(f, s, x + 6.3f - f.width(s) / 2f + .5f, y + 2, c, false); small(g, tr(what), x + 14, y + 4, Steam.DIM, a); }
        else small(g, f.plainSubstrByWidth("[" + s + "] " + tr(what), (int) (36 / sm())), x, y + 4, Steam.DIM, a);
    }

    // ------------------------------------------------------------------ avisos de dados
    private static final class Pop { int tier, amount, age; String why; }
    private static final List<Pop> POPS = new ArrayList<>();
    static void gain(Net.Gain n) {
        if (!ExoConfig.get(ExoConfig.DATA_POPUPS)) return;
        for (Pop q : POPS) if (q.tier == n.tier() && q.why.equals(n.reason()) && q.age < 50) { q.amount += n.amount(); q.age = Math.min(q.age, 6); return; }
        Pop q = new Pop(); q.tier = n.tier(); q.amount = n.amount(); q.why = n.reason(); POPS.add(q); if (POPS.size() > 4) POPS.remove(0);
    }
    public static final int[] TIER = {0xE8D27A, 0xFF962C, 0x54E8FF, 0xB862FF};
    private static void pops(GuiGraphics g, Minecraft mc, float pt) {
        int y = neon() ? Math.max(92, g.guiHeight() / 3) : g.guiHeight() / 3; // abaixo do radar
        for (Pop q : POPS) {
            float t = q.age + pt, a = Math.min(1, t / 5) * Mth.clamp((70 - t) / 14, 0, 1); int c = TIER[q.tier];
            String s = "+" + q.amount + "  " + Component.translatable("screen.exoarmors.tier.long." + q.tier).getString(), w = Component.translatable("data.exoarmors." + q.why).getString();
            int wd = Math.max(mc.font.width(s), (int) (mc.font.width(w) * sm())) + 14, x = 6 - Math.round(wd * (1 - Math.min(1, t / 5)));
            g.fill(x, y, x + wd, y + 20, alpha(0x070A10, a * .6f)); g.fill(x, y, x + 2, y + 20, alpha(c, a));
            text(g, s, x + 7, y + 2, c, a); small(g, w, x + 7, y + 12, 0xB8C4D0, a); y += 23;
        }
    }
    /** Anel de carga do feixe em volta da mira. */
    private static void charge(GuiGraphics g, LocalPlayer p, float pt) {
        SuitAnim m = SuitAnim.of(p); float k = SuitAnim.l(pt, m.chargeO, m.charge); if (k <= .01f) return;
        int c = accent(p); boolean full = k >= .999f; float pulse = full ? .7f + .3f * Mth.sin((p.tickCount + pt) * .9f) : .9f;
        g.flush(); RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc(); RenderSystem.disableCull(); RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionColorShader);
        float cx = g.guiWidth() / 2f, cy = g.guiHeight() / 2f;
        dev.exoarmors.client.screen.RadialScreen.ring(g, cx, cy, 11, 13, 0, Math.PI * 2, alpha(0x05070B, .5f), alpha(0x05070B, .5f));
        dev.exoarmors.client.screen.RadialScreen.ring(g, cx, cy, 11, full ? 14 : 13, 0, Math.PI * 2 * k, alpha(full ? 0xFFFFFF : c, pulse), alpha(c, pulse));
        RenderSystem.enableCull();
        if (full) small(g, tr("release"), cx - Minecraft.getInstance().font.width(tr("release")) * sm() / 2, cy + 18, 0xFFFFFF, pulse);
    }

    private static void alerts(GuiGraphics g, LocalPlayer p, float a) {
        String s = null;
        if (helmet == null) s = tr("alert.sample");
        else if (Suit.state(p).has(SuitState.BROKEN)) s = tr("alert.shield", back());
        else if (Suit.energy(p) <= 0) s = tr("alert.empty");
        else if (Suit.energy(p) < Suit.capacity(p) * .15) s = tr("alert.low");
        else if (p.getHealth() < p.getMaxHealth() * .3f) s = tr("alert.health");
        else for (LivingEntity e : THREATS) if (e instanceof net.minecraft.world.entity.monster.Creeper cr && cr.getSwellDir() > 0 && cr.distanceTo(p) < 8) s = tr("alert.creeper");
        if (s == null) return;
        float f = .6f + .4f * Mth.sin(p.tickCount * .35f);
        int w = Minecraft.getInstance().font.width(s);
        if (steam()) { // placa esmaltada com lampadas alternadas
            Steam.frame(g, Steam.ENAMEL, 65 - w / 2f - 14, -2, w + 28, 16, fade(a)); boolean q = p.tickCount / 8 % 2 == 0; Steam.bulb(g, 65 - w / 2f - 13, 0, 12, q ? 2 : 0, fade(a)); Steam.bulb(g, 65 + w / 2f + 1, 0, 12, q ? 0 : 2, fade(a)); text(g, s, 65 - w / 2, 2, 0xFFF0D0, a); return;
        }
        if (neon()) { float x = 85 - w / 2f; Neon.plate(g, x - 24, -1, w + 48, 14, 4, Neon.BAD, Neon.WARN, fade(a)); Neon.hazard(g, x - 20, 3, 14, 6, Neon.WARN, fade(a * f)); Neon.hazard(g, x + w + 5, 3, 14, 6, Neon.WARN, fade(a * f)); Neon.title(g, s, x, 2, Neon.BAD, fade(a * (.75f + .25f * f))); return; }
        g.fill(65 - w / 2 - 5, 0, 65 + w / 2 + 5, 12, alpha(0x3A0B08, a * .55f)); text(g, s, 65 - w / 2, 2, 0xFF6B5A, a * f);
    }

    static int shade(int rgb, float a) { return alpha(rgb, a); }
    /** MK4: o reator, seus tanques e a temperatura; embaixo, o salto espacial. */
    private static void reactor(GuiGraphics g, LocalPlayer p, int c, float a, boolean sample) {
        ItemStack q = p.getItemBySlot(EquipmentSlot.CHEST); Modules m = Modules.of(q); boolean fis = m.on(SuitModule.FISSION), fus = m.on(SuitModule.FUSION); GlobalPos to = q.get(Reg.SHIFT_POINT.get()); boolean jump = m.on(SuitModule.SPACE_SHIFT); if (!fis && !fus && !jump && !sample) return; if (sample && !fus) fis = true;
        Reactor r = Reactor.of(q); int k = Reactor.size(p), c2 = Neon.second(c), rows = fis ? 3 : fus ? 1 : 0, h = (rows > 0 ? 15 + rows * 9 : 5) + (jump ? 10 : 0); boolean hot = r.heat() > Reactor.HOT * .6; float left = ReactorGrid.left(q, fis); Neon.plate(g, 0, 0, 110, h, hot || r.lock() > 0 ? Neon.BAD : c, fade(a)); int y = 5;
        if (rows > 0) { head(g, tr(fis ? "reactor.fission" : "reactor.fusion"), 7, 4, r.lock() > 0 ? Neon.BAD : c, a); boolean run = left > 0 && r.lock() == 0 && !r.has(Reactor.OFF); String s = r.lock() > 0 ? tr("reactor.scram", r.lock() / 20) : run ? shownEnergy > .999f ? tr("idle") : "+" + fmt(r.out()) + " FE/t" : tr(r.has(Reactor.OFF) ? "off" : "reactor.empty"); right(g, s, 103, 6, r.lock() > 0 || !run ? Neon.BAD : c2, a); y = 16; }
        if (fis) { row(g, tr("reactor.fuel"), left, y, 0x9BE84A, a, false); row(g, tr("reactor.coolant"), r.coolant() / (float) (Reactor.COOLANT * k), y + 9, 0x4AA8FF, a, false); row(g, tr("reactor.heat"), r.heat() / (float) Reactor.HOT, y + 18, hot ? Neon.BAD : 0xFFB04A, a, true); y += 28; } else if (fus) { row(g, tr("reactor.water"), left, y, 0x4AA8FF, a, false); y += 10; }
        if (jump) { String s = to == null ? tr("shift.none") : to.dimension() != p.level().dimension() ? to.dimension().location().getPath() : dev.exoarmors.compat.Ships.away(p.level(), to.pos()) ? tr("shift.ship") : (int) Math.sqrt(dev.exoarmors.compat.Ships.distanceSqr(p.level(), to.pos(), p.position())) + " m"; small(g, tr("shift"), 7, y, Neon.DIM, a); right(g, s, 103, y, c2, a); }
    }
    private static void row(GuiGraphics g, String n, float v, int y, int c, float a, boolean heat) { fit(g, n, 7, y, 30, Neon.DIM, a); Neon.bar(g, 39, y, 42, 5, v, 8, !heat && v < .15f ? Neon.BAD : c, fade(a)); right(g, Math.round(v * 100) + "%", 103, y, !heat && v < .15f ? Neon.BAD : Neon.TEXT, a); }
    /** Retangulo de uma caixa do mundo na tela, ou nulo se estiver atras da camera. */
    static float[] rect(AABB b, GuiGraphics g) {
        float x0 = 1e9f, y0 = 1e9f, x1 = -1e9f, y1 = -1e9f;
        for (int i = 0; i < 8; i++) { Vector4f v = new Vector4f((float) ((i & 1) == 0 ? b.minX : b.maxX) - (float) cam.x, (float) ((i & 2) == 0 ? b.minY : b.maxY) - (float) cam.y, (float) ((i & 4) == 0 ? b.minZ : b.maxZ) - (float) cam.z, 1).mul(VIEW); if (v.w <= .05f) return null; float sx = (v.x / v.w * .5f + .5f) * g.guiWidth(), sy = (.5f - v.y / v.w * .5f) * g.guiHeight(); x0 = Math.min(x0, sx); x1 = Math.max(x1, sx); y0 = Math.min(y0, sy); y1 = Math.max(y1, sy); }
        return x1 < 0 || y1 < 0 || x0 > g.guiWidth() || y0 > g.guiHeight() ? null : new float[]{x0, y0, x1, y1};
    }
    private static void bracket(GuiGraphics g, Minecraft mc, LivingEntity e, float pt, float a) {
        AABB b = e.getBoundingBox().move(e.getPosition(pt).subtract(e.position()));
        float[] q = rect(b, g); if (q == null || q[2] - q[0] > g.guiWidth() * .8f) return; float x0 = q[0], y0 = q[1], x1 = q[2], y1 = q[3];
        int X0 = (int) x0 - 2, Y0 = (int) y0 - 2, X1 = (int) x1 + 2, Y1 = (int) y1 + 2, l = Mth.clamp((X1 - X0) / 4, 2, 8);
        int c = alpha(0xFF6B4A, a * (e == entity ? 1 : .55f));
        if (neon()) { // moldura cortada com a vida do alvo embaixo
            float o = fade(a * (e == entity ? 1 : .6f)); Neon.frame(g, X0, Y0, X1 - X0, Y1 - Y0, l, Neon.BAD, o); if (X1 - X0 > 14) Neon.bar(g, X0, Y1 + 2, X1 - X0, 2.5f, e.getHealth() / e.getMaxHealth(), Math.max(3, (X1 - X0) / 8), Neon.WARN, o);
            small(g, String.format(Locale.ROOT, "%.0fm", e.distanceTo(mc.player)), X1 + 3, Y0 + 2, 0xFFB0BC, a * .9f); return;
        }
        g.fill(X0, Y0, X0 + l, Y0 + 1, c); g.fill(X0, Y0, X0 + 1, Y0 + l, c); g.fill(X1 - l, Y0, X1, Y0 + 1, c); g.fill(X1 - 1, Y0, X1, Y0 + l, c);
        g.fill(X0, Y1 - 1, X0 + l, Y1, c); g.fill(X0, Y1 - l, X0 + 1, Y1, c); g.fill(X1 - l, Y1 - 1, X1, Y1, c); g.fill(X1 - 1, Y1 - l, X1, Y1, c);
        small(g, String.format(Locale.ROOT, "%.0fm", e.distanceTo(mc.player)), X1 + 2, Y0, 0xFFB09A, a * .85f);
    }

    private static void boot(GuiGraphics g, Minecraft mc, float t) {
        int c = accent(mc.player), cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        float out = Mth.clamp((46 - t) / (neon() ? 7 : 12), 0, 1), k = Mth.clamp(t / 22, 0, 1);
        if (steam()) { // a pressao sobe: ponteiro varre o mostrador e as valvulas contam ate a carga
            float f = fade(out), sweep = k < .6f ? k / .6f : Mth.lerp((k - .6f) / .4f, 1, shownEnergy); Steam.frame(g, Steam.PLATE, cx - 84, cy + 16, 168, 48, f); Steam.gauge(g, cx - 80, cy + 18, 44, sweep, f);
            text(g, helmet.title().getString(), cx - 30, cy + 22, Steam.CREAM, out); String[] l = {"valves", "boiler", "pressure"};
            for (int i = 0; i < 3; i++) { boolean ok = t > 6 + i * 6; Steam.bulb(g, cx - 32, cy + 32 + i * 9, 9, ok ? 1 : 0, f); small(g, tr("boot." + l[i]), cx - 21, cy + 34 + i * 9, ok ? Steam.CREAM : Steam.DIM, out); }
            Steam.nixie(g, cx + 32, cy + 34, 24, Math.round(sweep * 100), 3, f); return;
        }
        if (neon()) { // placa que se abre, seis zangoes entrando em linha e os sistemas respondendo
            int c2 = Neon.second(c); float o = fade(out), w = 196 * (1 - (1 - k) * (1 - k)); if (w > 12) Neon.plate(g, cx - w / 2, cy + 14, w, 50, c, o); if (k < .45f) return;
            String nm = "EXOARMORS // " + helmet.title().getString(); Neon.title(g, nm.substring(0, (int) (nm.length() * Mth.clamp((k - .4f) / .4f, 0, 1))), cx - 88, cy + 19, c, o); String[] l = {"link", "swarm", helmet == SuitType.MK36 ? "hive" : "shield"};
            for (int i = 0; i < 3; i++) if (t > 11 + i * 5) { small(g, tr("boot." + l[i]), cx - 88, cy + 33 + i * 9, Neon.TEXT, out); small(g, "OK", cx - 40, cy + 33 + i * 9, c2, out); }
            for (int i = 0; i < 6; i++) { float q = Mth.clamp((t - 10 - i * 2) / 5, 0, 1); Neon.slash(g, cx - 10 + i * 15, cy + 34 - (1 - q) * 10, 9, 10, c2, o * q); } Neon.bar(g, cx - 12, cy + 51, 98, 6, Mth.lerp(k, 0, shownEnergy), 18, c, o); return;
        }
        int half = (int) (90 * (1 - (1 - k) * (1 - k)));
        g.fill(cx - half, cy + 26, cx + half, cy + 27, alpha(c, out)); // linha que abre do centro
        String title = "EXOARMORS  //  " + helmet.title().getString();
        text(g, title.substring(0, (int) (title.length() * k)), cx - mc.font.width(title) / 2, cy + 14, c, out);
        String[] l = {"servo", "power", "optics"};
        for (int i = 0; i < 3; i++) if (t > 6 + i * 6) small(g, tr("boot." + l[i]) + "  OK", cx - 88, cy + 31 + i * 8, 0xB8C4D0, out);
        bar(g, cx + 30, cy + 33, 56, 4, k, c, out);
    }
    private Hud() {}
}
