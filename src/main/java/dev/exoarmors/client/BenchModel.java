package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.data.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;

/** Tela da bancada: planta da armadura, mapa da pesquisa e desenho das tecnologias que quem olha ja desbloqueou. Ao lado, a peca em montagem. */
public final class BenchModel implements BlockEntityRenderer<BenchBlockEntity> {
    private static final RenderType ART = RenderType.text(ExoArmors.id("textures/gui/blueprint.png"));
    /** Ordem dos desenhos em blueprint.png (tools/blueprint.py). */
    private static final List<String> NODES = List.of("foundations", "mk1_frame", "mk1_piston", "mk1_overpressure", "ion_theory", "mk2_frame", "mk2_afterburner", "mk2_optics", "mk2_excavation", "swarm_theory", "mk3_frame", "mk3_recall", "mk3_drones", "mk3_shield", "module_field", "module_tactical", "module_sealed", "ai_theory", "nano_theory", "mk4_frame", "mk4_fission", "mk4_fusion", "mk4_shift", "mk4_king", "mk4_godus", "mk25_frame", "mk15_frame", "mk26_frame", "mk36_frame");
    private static final int[] COLORS = {0xE8D27A, 0xFF9E3C, 0x54E8FF, 0xC07CFF, 0x3CFFB4};

    @Override public void render(BenchBlockEntity b, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        var l = b.getLevel(); if (l == null) return;
        float clock = SuitAnim.now(l) % 72000 + SuitAnim.part(l, pt); boolean whole = BenchBlock.whole(l, b.getBlockPos(), b.getBlockState()), demo = !(l instanceof net.minecraft.client.multiplayer.ClientLevel);
        ps.pushPose(); ps.translate(.5, 0, .5); ps.mulPose(Axis.YP.rotationDegrees(180 - b.getBlockState().getValue(MachineBlock.FACING).toYRot())); ps.scale(-1, -1, 1); ps.translate(0, -3 / 16f, 0); // LIFT do gen_data.py
        // a partir daqui x cresce para a direita de quem olha e y para baixo, em blocos, com a origem 3 pixels acima do chao do bloco principal
        float k = .1f / 16, done = b.shown.isEmpty() ? 0 : Math.min(1, b.done + Math.max(0, l.getGameTime() - b.shownAt + pt) / Math.max(1, b.shownTime));
        if (whole) {
            ps.pushPose(); ps.translate((8 - 10.4f) / 16, -23.1f / 16, (11.66f - 8) / 16); ps.scale(k, k, k); // 208 x 102
            Canvas.show(b, b.getBlockPos(), ps, buf, (ps2, buf2) -> { Panel q = new Panel(ps2, buf2); if (b.fill > 0 || demo) screen(q, ps2, buf2, b, done, clock, demo); else q.right(tr("bench.exoarmors.off"), 104 + q.font.width(tr("bench.exoarmors.off")) / 2f, 46, 1, 0xFF5A4640); });
            ps.popPose();
            ps.pushPose(); ps.translate((8 + 12.9f) / 16, -19.4f / 16, (9.96f - 8) / 16); ps.scale(k, k, k); // medidor de energia, 18 x 68
            Panel e = new Panel(ps, buf); int n = 11; for (int i = 0; i < n; i++) e.fill(0, 68 - i * 6 - 4.5f, 18, 68 - i * 6, i < Math.ceil(b.fill * n - .01f) ? b.fill < .15f ? 0xFFFF6A4A : 0xFF46D6C4 : 0xFF14201F); ps.popPose();
        }
        if (!b.shown.isEmpty()) { // a peca se forma na impressora; o bico corre por cima dela
            float grow = .15f + .85f * done; int lit = LightTexture.FULL_BRIGHT;
            ps.pushPose(); ps.translate((8 - 13f) / 16, -(12.4f + 1.5f * grow) / 16, (5.2f - 8) / 16); ps.mulPose(Axis.YP.rotationDegrees(clock * 2.2f)); ps.scale(-.2f, -.2f, .2f); ps.scale(1, grow, 1);
            Minecraft.getInstance().getItemRenderer().renderStatic(b.shown, ItemDisplayContext.FIXED, lit, OverlayTexture.NO_OVERLAY, ps, buf, l, 0); ps.popPose();
            ps.pushPose(); ps.translate((8 - 13f + Mth.sin(clock * .5f) * .5f) / 16, -15.5f / 16, (5.2f - 8 + Mth.cos(clock * .37f) * .5f) / 16); ShieldFx.orb(ps, buf, .035f + .01f * Mth.sin(clock * 3), 0x7FEFFF, .9f); ps.popPose();
        }
        ps.popPose();
    }

    private static String tr(String k, Object... a) { return Component.translatable(k, a).getString(); }
    private static int c(int rgb, float a) { return (int) (255 * Mth.clamp(a, 0, 1)) << 24 | rgb & 0xFFFFFF; }
    private static void art(PoseStack ps, MultiBufferSource buf, float x, float y, float w, float h, float u, float v, float uw, float vh, int argb) {
        var b = buf.getBuffer(ART); var m = ps.last().pose(); float z = -.3f, s = 1 / 512f;
        b.addVertex(m, x, y, z).setColor(argb).setUv(u * s, v * s).setLight(LightTexture.FULL_BRIGHT); b.addVertex(m, x, y + h, z).setColor(argb).setUv(u * s, (v + vh) * s).setLight(LightTexture.FULL_BRIGHT);
        b.addVertex(m, x + w, y + h, z).setColor(argb).setUv((u + uw) * s, (v + vh) * s).setLight(LightTexture.FULL_BRIGHT); b.addVertex(m, x + w, y, z).setColor(argb).setUv((u + uw) * s, v * s).setLight(LightTexture.FULL_BRIGHT);
    }

    private static void screen(Panel q, PoseStack ps, MultiBufferSource buf, BenchBlockEntity b, float done, float clock, boolean demo) {
        var p = Minecraft.getInstance().player; if (p == null) return;
        var tree = Research.tree(p.level().registryAccess()); Set<ResourceLocation> have = demo ? tree.keySet() : Research.of(p).unlocked;
        List<SuitType> suits = new ArrayList<>(); for (SuitType t : SuitType.values()) if (have.contains(t.research)) suits.add(t);
        int c = COLORS[suits.stream().mapToInt(t -> t.tier).max().orElse(0)];
        q.fill(0, 0, 208, 102, 0xFF070D13); for (int i = 1; i < 13; i++) q.fill(i * 16, 0, i * 16 + .5f, 102, c(c, .07f), .02f); for (int i = 1; i < 7; i++) q.fill(0, i * 16, 208, i * 16 + .5f, c(c, .07f), .02f);
        float scan = clock * .7f % 130; if (scan < 102) q.fill(0, scan, 208, scan + 1.2f, c(c, .16f), .05f);
        q.fill(0, 0, 208, 11, c(c, .16f), .06f); q.text("EXOARMORS", 3, 2, 1, c(c, 1)); int all = tree.size(), n = 0; for (var id : tree.keySet()) if (have.contains(id)) n++;
        q.right(tr("bench.exoarmors.idle") + "  " + n + "/" + all, 205, 2.6f, .75f, c(c, .85f));
        // esquerda: planta da armadura, uma de cada vez
        q.fill(58, 14, 58.6f, 99, c(c, .35f), .06f);
        if (suits.isEmpty()) { art(ps, buf, 8, 32, 42, 42, 0, 192, 48, 48, c(c, have.isEmpty() ? .25f : .8f)); String s = tr("bench.exoarmors.none"); q.fit(s, 29 - Math.min(50, q.font.width(s) * .75f) / 2, 84, .75f, 50, c(c, .6f)); }
        else {
            float turn = clock / 120; SuitType t = suits.get((int) turn % suits.size()); float in = suits.size() == 1 ? 1 : fade(turn % 1);
            art(ps, buf, 3.5f, 13, 50, 75, t.index() * 128, 0, 128, 192, c(COLORS[t.tier], .95f * in)); String s = t.title().getString(); float k = Math.min(.75f, 52f / q.font.width(s)); q.text(s, 29 - q.font.width(s) * k / 2, 91, k, c(COLORS[t.tier], in));
        }
        // meio: mapa da arvore de pesquisa
        int x0n = 0, x1n = 0, y0n = 0, y1n = 0; for (ResearchNode r : tree.values()) { x0n = Math.min(x0n, r.x()); x1n = Math.max(x1n, r.x()); y0n = Math.min(y0n, r.y()); y1n = Math.max(y1n, r.y()); }
        final float dx = Math.min(9.4f, 80f / Math.max(1, x1n - x0n)), dy = Math.min(15, 60f / Math.max(1, y1n - y0n)), z = Math.min(1, dx * .72f / 6), mx = 64 - x0n * dx, my = y1n - y0n > 4 ? 14 - y0n * dy : 47;
        for (var e : tree.entrySet()) { ResearchNode r = e.getValue(); boolean on = have.contains(e.getKey()); for (ResourceLocation pa : r.parents()) { ResearchNode f = tree.get(pa); if (f == null) continue; float x0 = mx + f.x() * dx + 3 * z, y0 = my + f.y() * dy + 3 * z, x1 = mx + r.x() * dx + 3 * z, y1 = my + r.y() * dy + 3 * z, m = x1 - 4.6f * z; int col = c(on ? c : 0x3A4A58, on ? .8f : .6f);
            q.fill(x0, y0 - .4f, m + .4f, y0 + .4f, col, .08f); q.fill(m - .4f, Math.min(y0, y1) - .4f, m + .4f, Math.max(y0, y1) + .4f, col, .08f); q.fill(m, y1 - .4f, x1, y1 + .4f, col, .08f); } }
        List<ResourceLocation> got = new ArrayList<>();
        for (var e : tree.entrySet()) {
            ResearchNode r = e.getValue(); ResourceLocation id = e.getKey(); boolean on = have.contains(id), next = !on && have.containsAll(r.parents()); float x = mx + r.x() * dx, y = my + r.y() * dy; if (on) got.add(id);
            float beat = .45f + .4f * Mth.sin(clock * .18f); q.fill(x, y, x + 6 * z, y + 6 * z, on ? c(c, 1) : c(0x223040, 1), .12f); if (!on) q.fill(x + z, y + z, x + 5 * z, y + 5 * z, next ? c(c, beat) : 0xFF0A1118, .16f);
        }
        // direita: desenho de uma tecnologia por vez
        q.fill(153, 14, 153.6f, 80, c(c, .35f), .06f); got.sort(Comparator.comparingInt((ResourceLocation id) -> tree.get(id).x()).thenComparing(ResourceLocation::toString));
        if (!got.isEmpty()) {
            float turn = clock / 80; ResourceLocation id = got.get((int) turn % got.size()); float in = got.size() == 1 ? 1 : fade(turn % 1); int i = id.getNamespace().equals(ExoArmors.ID) ? NODES.indexOf(id.getPath()) : -1; ResourceLocation own = i < 0 ? drawing(id) : null; if (i < 0) i = 14;
            if (own != null) { var v = buf.getBuffer(RenderType.text(own)); var m = ps.last().pose(); int w = c(0xF2FBFF, in), l = LightTexture.FULL_BRIGHT; v.addVertex(m, 162, 15, -.3f).setColor(w).setUv(0, 0).setLight(l); v.addVertex(m, 162, 53, -.3f).setColor(w).setUv(0, 1).setLight(l); v.addVertex(m, 200, 53, -.3f).setColor(w).setUv(1, 1).setLight(l); v.addVertex(m, 200, 15, -.3f).setColor(w).setUv(1, 0).setLight(l); }
            else art(ps, buf, 162, 15, 38, 38, i % 10 * 48, 192 + i / 10 * 48, 48, 48, c(0xF2FBFF, in)); int wide = 68; for (String w : ResearchNode.title(id).getString().split(" ")) wide = Math.max(wide, q.font.width(w) + 1); var lines = q.font.getSplitter().splitLines(ResearchNode.title(id), wide, net.minecraft.network.chat.Style.EMPTY);
            for (int j = 0; j < Math.min(2, lines.size()); j++) { String s = lines.get(j).getString(); float k = Math.min(.75f, 50f / q.font.width(s)); q.text(s, 181 - q.font.width(s) * k / 2, 58 + j * 8, k, c(c, in)); }
        }
        // embaixo: montagem em andamento
        q.fill(62, 82, 205, 82.6f, c(c, .35f), .06f);
        if (!b.shown.isEmpty()) { q.fit(b.shown.getHoverName().getString(), 64, 85, .75f, 112, 0xFFFFFFFF); q.right(Math.round(done * 100) + "%", 205, 85, .75f, c(c, 1)); q.bar(64, 94, 141, 4, done, c(c, 1), 0xFF16222C); }
        else for (int i = 0; i < 28; i++) { float h = 1.5f + 5 * Math.abs(Mth.sin(clock * .06f + i * .7f) * Mth.sin(clock * .023f + i * .31f)); q.fill(64 + i * 5, 98 - h, 67.5f + i * 5, 98, c(c, .5f), .08f); }
    }
    /** Desenho de uma pesquisa de addon: assets/(addon)/textures/gui/research/(pesquisa).png, branco sobre transparente. */
    private static final Map<ResourceLocation, Optional<ResourceLocation>> DRAWINGS = new HashMap<>();
    private static ResourceLocation drawing(ResourceLocation id) { return DRAWINGS.computeIfAbsent(id, k -> { ResourceLocation t = k.withPath(q -> "textures/gui/research/" + q + ".png"); return Minecraft.getInstance().getResourceManager().getResource(t).map(q -> t); }).orElse(null); }
    private static float fade(float f) { return Mth.clamp(Math.min(f, 1 - f) * 9, 0, 1); }
    @Override public AABB getRenderBoundingBox(BenchBlockEntity b) { return new AABB(b.getBlockPos()).inflate(1, 0, 1).expandTowards(0, .8, 0); }
    @Override public int getViewDistance() { return 40; }
}
