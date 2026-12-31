package dev.exoarmors.client;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.*;
import dev.exoarmors.*;
import dev.exoarmors.data.Paint;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** Modelo 3D articulado, lido do JSON gerado por tools/suits.py. */
public class ExoSuitModel extends HumanoidModel<LivingEntity> {
    public static ModelLayerLocation layer(SuitType t) { return new ModelLayerLocation(t.key, "main"); }
    private static final Map<SuitType, ExoSuitModel> MODELS = new HashMap<>();
    private static final Map<SuitType, List<String[]>> TREE = new HashMap<>();

    public final SuitType suit;
    public final ResourceLocation texture, glow, layerA, layerB, layerC;
    private final Map<ModelPart, Float> rank = new HashMap<>();
    private final Map<String, ModelPart> parts = new HashMap<>();
    private final Map<ModelPart, String> shellOf = new HashMap<>(); private final Map<ModelPart, Float> turn = new HashMap<>();
    private final Map<ModelPart, Integer> slotOf = new LinkedHashMap<>();
    private final ModelPart[][] groups;

    static LayerDefinition build(SuitType t) { List<String[]> tree = new ArrayList<>(); LayerDefinition d = build(owner(t, "exo_models/" + t.id + ".json"), tree); TREE.put(t, tree); return d; }
    /** Um addon pode trazer modelo e texturas proprios; o que faltar vem da base. */
    private static SuitType owner(SuitType t, String file) { return t.addon() && !Files.exists(at(t.key.getNamespace(), file)) ? t.base : t; }
    private static Path at(String mod, String file) { return net.neoforged.fml.ModList.get().getModFileById(mod).getFile().findResource("assets", mod, file); }
    private static LayerDefinition build(SuitType t, List<String[]> tree) { return build(t.key.getNamespace(), t.id, tree); }
    static LayerDefinition build(String file, List<String[]> tree) { return build(ExoArmors.ID, file, tree); }
    private static final net.minecraft.core.Direction[] HIDDEN = {net.minecraft.core.Direction.DOWN, net.minecraft.core.Direction.UP, net.minecraft.core.Direction.WEST, net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.SOUTH};
    private static LayerDefinition build(String mod, String file, List<String[]> tree) {
        try (var in = Files.newBufferedReader(at(mod, "exo_models/" + file + ".json"), StandardCharsets.UTF_8)) {
            JsonObject o = JsonParser.parseReader(in).getAsJsonObject();
            MeshDefinition mesh = new MeshDefinition();
            Map<String, PartDefinition> defs = new HashMap<>();
            mesh.getRoot().addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
            for (JsonElement el : o.getAsJsonArray("parts")) {
                JsonObject p = el.getAsJsonObject();
                CubeListBuilder b = CubeListBuilder.create();
                for (JsonElement ce : p.getAsJsonArray("cubes")) {
                    JsonObject c = ce.getAsJsonObject();
                    float[] q = f(c.getAsJsonArray("o")), s = f(c.getAsJsonArray("s")), uv = f(c.getAsJsonArray("uv"));
                    b.texOffs((int) uv[0], (int) uv[1]); int hide = c.has("hide") ? c.get("hide").getAsInt() : 0; if (hide == 0) b.addBox(q[0], q[1], q[2], s[0], s[1], s[2]); else { var show = EnumSet.allOf(net.minecraft.core.Direction.class); for (int i = 0; i < 6; i++) if ((hide >> i & 1) != 0) show.remove(HIDDEN[i]); b.addBox(q[0], q[1], q[2], s[0], s[1], s[2], show); } // faces que nenhuma camera ve: tools/slim.py
                }
                String name = p.get("name").getAsString(), parent = p.get("parent").isJsonNull() ? null : p.get("parent").getAsString();
                float[] v = f(p.getAsJsonArray("pivot")), r = f(p.getAsJsonArray("rot"));
                defs.put(name, (parent == null ? mesh.getRoot() : defs.get(parent)).addOrReplaceChild(name, b, PartPose.offsetAndRotation(v[0], v[1], v[2], r[0], r[1], r[2])));
                tree.add(new String[]{name, parent});
            }
            int size = o.get("texture").getAsInt();
            return LayerDefinition.create(mesh, size, size);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    private static float[] f(JsonArray a) { float[] r = new float[a.size()]; for (int i = 0; i < r.length; i++) r[i] = a.get(i).getAsFloat(); return r; }

    static void bake(EntityModelSet set) { for (SuitType t : SuitType.values()) MODELS.put(t, t == SuitType.MK4 ? new NanoSuitModel(t, set.bakeLayer(layer(t))) : new ExoSuitModel(t, set.bakeLayer(layer(t)))); }
    public static ExoSuitModel get(SuitType t) { return MODELS.get(t); }

    /** Quanto do casco esta danificado; so a nanotecnologia mostra. */
    public void wound(float part) {}
    ExoSuitModel(SuitType t, ModelPart root) {
        super(root);
        suit = t; texture = skin(t, ""); glow = skin(t, "_glow");
        boolean tint = t.paint != null && Files.exists(at(owner(t, "textures/suit/" + t.id + "_a.png").key.getNamespace(), "textures/suit/" + owner(t, "textures/suit/" + t.id + "_a.png").id + "_a.png")); layerA = tint ? skin(t, "_a") : null; layerB = tint ? skin(t, "_b") : null;
        for (String[] e : TREE.get(t)) parts.put(e[0], (e[1] == null ? root : parts.get(e[1])).getChild(e[0]));
        parts.forEach((k, v) -> name.put(v, k)); int number = 0; for (String[] e : TREE.get(t)) for (ModelPart.Cube c : ((dev.exoarmors.mixin.ModelPartAccess) (Object) parts.get(e[0])).exoarmors$cubes()) ids.put(c, number++); // a ordem do arquivo numera os blocos
        layerC = tint && Files.exists(at(owner(t, "textures/suit/" + t.id + "_c.png").key.getNamespace(), "textures/suit/" + owner(t, "textures/suit/" + t.id + "_c.png").id + "_c.png")) ? skin(t, "_c") : null;
        groups = new ModelPart[][]{g("head"), g("chest", "right_arm", "left_arm"), g("waist", "right_thigh", "left_thigh"), g("right_boot", "left_boot")};
        String[][] roots = {{"head"}, {"chest", "right_gauntlet", "left_gauntlet"}, {"waist", "right_thigh", "left_thigh"}, {"right_boot", "left_boot"}};
        Map<String, String> up = new HashMap<>();
        for (String[] e : TREE.get(t)) up.put(e[0], e[1]);
        for (String[] e : TREE.get(t)) {
            if (e[1] == null) continue;
            String n = e[0]; int slot = -1;
            while (n != null && slot < 0) { for (int i = 0; i < 4; i++) if (List.of(roots[i]).contains(n)) slot = i; n = up.get(n); }
            slotOf.put(parts.get(e[0]), slot); n = e[0]; while (n != null && !SHELLS.contains(n) && !n.equals("head")) n = up.get(n); shellOf.put(parts.get(e[0]), n == null ? "" : n);
        }
        for (String n : new HashSet<>(shellOf.values())) { var l = slotOf.keySet().stream().filter(k -> n.equals(shellOf.get(k)) && !SHELLS.contains(name.get(k))).toList(); for (int j = 0; j < l.size(); j++) turn.put(l.get(j), l.size() < 2 ? 0 : j / (float) (l.size() - 1)); }
        // ordem de encaixe dentro de cada peca, para as placas travarem uma a uma
        for (int i = 0; i < 4; i++) { int k = i; var l = slotOf.entrySet().stream().filter(e -> e.getValue() == k).map(Map.Entry::getKey).toList(); for (int j = 0; j < l.size(); j++) rank.put(l.get(j), l.size() < 2 ? 0 : j / (float) (l.size() - 1)); }
    }
    private static ResourceLocation skin(SuitType t, String part) { return owner(t, "textures/suit/" + t.id + part + ".png").key.withPath(k -> "textures/suit/" + k + part + ".png"); }
    private static final Set<String> SHELLS = Set.of("chest", "waist", "right_gauntlet", "left_gauntlet", "right_thigh", "left_thigh", "right_boot", "left_boot");
    private final Map<ModelPart, String> name = new HashMap<>();
    /** Enquanto monta, a casca fica maior que o corpo e o envolve; so no fim ela aperta ate o tamanho real. */
    private void wrap(ModelPart m, float t, String n) {
        float tight = Mth.clamp((t - SuitAnim.SEALED) / (1 - SuitAnim.SEALED), 0, 1), far = 1 - Mth.clamp(t / .3f, 0, 1);
        boolean limb = !n.equals("head") && !n.equals("chest") && !n.equals("waist");
        float k = 1 + (1 - tight * tight) * (limb ? suit == SuitType.MK25 ? .2f : .34f : .14f) + far * far * .3f;
        float roll = Mth.clamp(t / .4f, 0, 1); // a casca desenrola pelo corpo em vez de surgir pronta
        m.xScale = m.zScale = k; m.yScale = Math.max(.02f, roll * roll * (3 - 2 * roll)) * (1 + (1 - tight) * .05f);
        if (n.endsWith("gauntlet")) m.x += (n.startsWith("right") ? 1 : -1) * (k - 1); // mantem centrado no braco
    }
    /** Da maleta a casca cresce a partir das maos e das botas a partir do tornozelo; antes da vez dela, some. */
    private static void unroll(ModelPart m, float t, String n) { if (t <= 0) { m.xScale = m.yScale = m.zScale = .001f; return; } float s = Math.min(1, m.yScale); if (n.endsWith("gauntlet")) m.y += (1 - s) * 10; else if (n.endsWith("boot")) m.y += (1 - s) * 7; else if (n.equals("waist")) m.y += (1 - s) * 10; }
    private ModelPart[] g(String... n) { return Arrays.stream(n).map(this::p).toArray(ModelPart[]::new); }
    /** Parte pelo nome; se o modelo de um addon nao tiver, uma vazia no lugar. */
    public ModelPart p(String n) { return parts.getOrDefault(n, VOID); }
    private static final ModelPart VOID = new ModelPart(List.of(), Map.of());

    /** Pose neutra em pe, usada na doca, nas telas e nas pecas voando. */
    public void neutral() {
        for (ModelPart m : new ModelPart[]{head, body, rightArm, leftArm, rightLeg, leftLeg}) m.resetPose();
        animate(SuitAnim.IDLE, 0, 0);
    }

    /** Anima todas as subpecas. As seis partes principais ja copiaram a pose do corpo. */
    public void animate(SuitAnim a, float pt, float age) {
        boolean fold = suit == SuitType.MK25 && a.foldAge >= 0; float clock = fold ? CaseFx.progress(a, pt) : 0;
        for (var e : slotOf.entrySet()) {
            ModelPart m = e.getKey();
            m.resetPose();
            m.xScale = m.yScale = m.zScale = 1;
            float all = fold ? CaseFx.part(a, shellOf.get(m), clock) : SuitAnim.l(pt, a.assembleO[e.getValue()], a.assemble[e.getValue()]);
            boolean shell = SHELLS.contains(name.get(m));
            float t = shell ? 1 : fold ? CaseFx.plate(a, shellOf.get(m), turn.getOrDefault(m, 0f), clock) : Mth.clamp((all / SuitAnim.SEALED - rank.get(m) * .55f) / .45f, 0, 1);
            if (fold && t < 1) { // laminas que se desdobram no lugar, sem voar
                if (t <= 0) { m.xScale = m.yScale = m.zScale = .001f; continue; } float k = 1 - t, o = k * k * (1 + 1.4f * t * Mth.sin(t * 6)); m.xScale = m.zScale = .55f + .45f * Math.min(1, t * 2); m.yScale = .3f + .7f * t; m.xRot += o * 1.1f * (m.z >= 0 ? 1 : -1); m.y -= o * ("head".equals(shellOf.get(m)) ? 1.5f : 4.5f);
            } else if (t < 1) { // cada placa vem de fora e trava no lugar, com leve ultrapassagem
                float k = 1 - t, o = k * k * (1 + 1.6f * t * Mth.sin(t * 6));
                float len = Math.max(.6f, Mth.sqrt(m.x * m.x + m.y * m.y + m.z * m.z));
                m.x += m.x / len * o * 8; m.z += (m.z >= 0 ? 1 : -1) * o * 7; m.y -= o * 1.5f;
                m.zRot += o * 1.2f * Math.signum(m.x + .01f); m.xRot += o * .8f;
            }
            if (all < 1 && shell) { wrap(m, all, name.get(m)); if (fold) unroll(m, all, name.get(m)); }
        }
        float top = fold ? CaseFx.part(a, "head", clock) : SuitAnim.l(pt, a.assembleO[0], a.assemble[0]); if (top < 1) { wrap(head, top, "head"); if (fold && top <= 0) head.xScale = head.yScale = head.zScale = .001f; } else head.xScale = head.yScale = head.zScale = 1;
        float wing = SuitAnim.l(pt, a.wingsO, a.wings), boost = SuitAnim.l(pt, a.boostO, a.boost), fire = SuitAnim.l(pt, a.fireO, a.fire);
        float slam = SuitAnim.l(pt, a.slamO, a.slam), kr = SuitAnim.l(pt, a.kickRO, a.kickR), kl = SuitAnim.l(pt, a.kickLO, a.kickL);
        float head0 = top, kneel = a.landing(pt);
        if (kneel > 0) { knee(p("right_boot"), kneel * .72f); knee(p("left_boot"), kneel * 1.42f); } else if (wing > .01f && a != SuitAnim.IDLE) { knee(p("right_boot"), a.knee(true, pt)); knee(p("left_boot"), a.knee(false, pt)); }
        switch (suit.base.id) {
            case "mk1" -> {
                p("needle").zRot = -.9f + Mth.sin(age * .13f) * .12f + Mth.sin(age * .9f) * .04f + fire * 1.6f + slam;
                p("piston").y += Mth.sin(Mth.clamp(slam * 1.4f, 0, 1) * Mth.PI) * 4.5f + Math.abs(Mth.sin(age * .06f)) * .25f;
                p("boiler").x += Mth.sin(age * 2.1f) * (.04f + fire * .12f);
                p("boiler").yScale *= 1 + Mth.sin(age * .18f) * .012f + fire * .02f;
                p("visor").xRot -= (1 - head0) * 1.6f;
            }
            case "mk2" -> {
                float flap = Mth.sin(age * .35f) * .035f * wing, open = wing * wing * (3 - 2 * wing);
                for (int i = 0; i < 2; i++) for (int s = -1; s <= 1; s += 2) {
                    ModelPart w = p((s < 0 ? "right_wing" : "left_wing") + (i == 0 ? "" : "2"));
                    float ang = (i == 0 ? 1.95f : 1.55f) - boost * .75f;
                    w.zRot -= s * (open * ang + flap); w.yRot += s * open * (.14f + boost * .35f);
                    w.yScale *= 1 + open * .8f; w.z += open * .8f;
                }
                p("right_forearm").y -= kr * 1.3f; p("left_forearm").y -= kl * 1.3f;
                p("right_pauldron").zRot += open * .12f; p("left_pauldron").zRot -= open * .12f;
                p("visor").y -= (1 - head0) * 2.6f;
            }
            case "mk3" -> {
                float out = Math.max(wing * .7f + boost * .3f, fire * .5f), br = Mth.sin(age * .09f) * .5f + .5f;
                for (int i = 0; i < 4; i++) for (int s = -1; s <= 1; s += 2) {
                    ModelPart q = p((s < 0 ? "right" : "left") + "_plate" + i); q.x += s * out * .55f; q.z -= out * .5f + br * .08f; q.xRot -= out * .05f;
                }
                for (int s = -1; s <= 1; s += 2) {
                    String n = s < 0 ? "right" : "left";
                    p(n + "_pauldron").y -= out * .9f + br * .12f; p(n + "_pauldron").zRot -= s * out * .2f; p(n + "_pauldron2").x += s * out * .4f;
                    p(n + "_blade").y += fire * 3.4f; p(n + "_blade").x += s * fire * .3f;
                    p(n + "_vambrace").y -= (s < 0 ? kr : kl) * .8f;
                }
                float d = SuitAnim.l(pt, a.dronesO, a.drones);
                for (int i = 0; i < 6; i++) { // orbitam em voo; somem ao serem lancados e se refazem um a um
                    ModelPart q = p("drone" + i);
                    float show = Mth.clamp(d * 6 - i, 0, 1), ph = age * .06f + i * Mth.PI / 3;
                    float tx = Mth.cos(ph) * 7.5f, ty = 3.5f + Mth.sin(ph) * 6f;
                    q.x = Mth.lerp(wing, q.x, tx); q.y = Mth.lerp(wing, q.y, ty); q.z += wing * 2.6f; q.zRot += wing * ph;
                    q.xScale = q.yScale = q.zScale = q.xScale * show;
                }
            }
        }
        Animator extra = EXTRA.get(suit); if (extra != null) extra.animate(this, a, pt, age);
    }

    /** Movimento extra de um addon, somado ao da base: partes pelo nome em model.p(...), estado em anim (voo, disparo, carga). */
    @FunctionalInterface public interface Animator { void animate(ExoSuitModel model, SuitAnim anim, float partialTick, float age); }
    private static final Map<SuitType, Animator> EXTRA = new java.util.concurrent.ConcurrentHashMap<>();
    public static void animator(SuitType t, Animator a) { EXTRA.put(t, a); }

    /** Dobra a canela em volta do joelho, 6,5 unidades abaixo do quadril. */
    private static void knee(ModelPart m, float a) { m.xRot += a; m.y += 6.5f * (1 - Mth.cos(a)); m.z -= 6.5f * Mth.sin(a); }

    /** Desenha so as pecas de um slot (0 cabeca .. 3 pes), com pintura e luzes. */
    public void draw(PoseStack ps, MultiBufferSource buf, int light, int slot, float glowPower, boolean foil, Paint paint) {
        hideAll();
        for (ModelPart m : groups[slot]) m.visible = true;
        if (slot == 1 || slot == 2) body.visible = !CaseFx.inside;
        if (slot >= 2) rightLeg.visible = leftLeg.visible = true;
        passes(ps, buf, light, glowPower, foil, paint);
    }
    /** Desenha uma unica parte (ex.: "right_boot"), usada pelos bracos da doca. */
    void drawOnly(PoseStack ps, MultiBufferSource buf, int light, String part, Paint paint, float glowPower) {
        hideAll(); p(part).visible = true;
        wrap(p(part), SuitAnim.DOCK_FIT, part); // mesma folga que a peca tem no corpo ao ser entregue, para nao saltar
        if (part.equals("chest") || part.equals("waist")) body.visible = true;
        if (part.endsWith("thigh") || part.endsWith("boot")) (part.startsWith("right") ? rightLeg : leftLeg).visible = true;
        passes(ps, buf, light, glowPower, false, paint);
    }
    /** Uma peca ainda na estacao: a casca primeiro, depois cada placa, ate done chegar a 1. */
    void built(PoseStack ps, MultiBufferSource buf, int light, int slot, float done, Paint paint) {
        neutral(); List<ModelPart> off = new ArrayList<>(); for (var e : slotOf.entrySet()) if (e.getValue() == slot && !SHELLS.contains(name.get(e.getKey())) && rank.get(e.getKey()) * .92f + .04f > done && e.getKey().visible) { e.getKey().visible = false; off.add(e.getKey()); }
        draw(ps, buf, light, slot, Math.max(0, done * 4 - 3), false, paint); for (ModelPart m : off) m.visible = true;
    }
    private void hideAll() {
        head.visible = body.visible = rightArm.visible = leftArm.visible = rightLeg.visible = leftLeg.visible = false;
        for (String n : new String[]{"chest", "waist", "right_thigh", "left_thigh", "right_boot", "left_boot"}) p(n).visible = false;
    }
    /** As camadas pintaveis sao tons de cinza relativos a 80% da cor, para sobrar brilho nas quinas. */
    static int tint(int c) { return 0xFF000000 | Math.min(255, (c >> 16 & 255) * 5 / 4) << 16 | Math.min(255, (c >> 8 & 255) * 5 / 4) << 8 | Math.min(255, (c & 255) * 5 / 4); }
    private int glowColor(float p, Paint paint) {
        if (layerA == null) return gray(p);
        float k = Mth.clamp(p, 0, 1); int c = paint.light();
        return 0xFF000000 | (int) ((c >> 16 & 255) * k) << 16 | (int) ((c >> 8 & 255) * k) << 8 | (int) ((c & 255) * k);
    }
    private final Map<ModelPart.Cube, Integer> ids = new IdentityHashMap<>();
    /** Um bloco do modelo, onde ele esta na pose neutra, em blocos. */
    public record Block(int id, String part, org.joml.Matrix4f pose, float x, float y, float z, float w, float h, float d) {
        public org.joml.Vector3f at(float u, float v, float t) { return pose.transformPosition((x + w * u) / 16, (y + h * v) / 16, (z + d * t) / 16, new org.joml.Vector3f()); }
        public org.joml.Vector3f center() { return at(.5f, .5f, .5f); } public float volume() { return w * h * d; }
    }
    /** Esta armadura tem a textura que o editor de cores usa. */
    public boolean blockwise() { return layerC != null; }
    public List<Block> blocks() { List<Block> l = new ArrayList<>(); for (ModelPart m : roots) collect(m, new PoseStack(), "", l); l.sort(Comparator.comparingInt(Block::id)); return l; }
    private final ModelPart[] roots = {head, body, rightArm, leftArm, rightLeg, leftLeg};
    private void collect(ModelPart m, PoseStack ps, String in, List<Block> l) {
        ps.pushPose(); m.translateAndRotate(ps); var a = (dev.exoarmors.mixin.ModelPartAccess) (Object) m; String n = name.getOrDefault(m, in); for (ModelPart.Cube c : a.exoarmors$cubes()) l.add(new Block(ids.get(c), n, new org.joml.Matrix4f(ps.last().pose()), c.minX, c.minY, c.minZ, c.maxX - c.minX, c.maxY - c.minY, c.maxZ - c.minZ)); for (ModelPart k : a.exoarmors$children().values()) if (name.containsKey(k)) collect(k, ps, n, l); ps.popPose();
    }
    private void passes(PoseStack ps, MultiBufferSource buf, int light, float glowPower, boolean foil, Paint paint) {
        int[] skin = layerC == null ? NONE : dev.exoarmors.data.BlockPaint.of(paint.design()); boolean own = skin.length > 0; VertexConsumer v = buf.getBuffer(RenderType.entityCutoutNoCull(texture)); if (foil) v = VertexMultiConsumer.create(buf.getBuffer(RenderType.armorEntityGlint()), buf.getBuffer(RenderType.entityCutoutNoCull(texture)));
        if (layerA == null || foil) layer(ps, v, texture, light, -1, skin, false); else for (ModelPart m : roots) if (m.visible) Meshes.under(m, ps, v, texture, layerA, layerB, light, ids, skin); if (layerA != null) { layer(ps, buf.getBuffer(RenderType.entityCutoutNoCull(layerA)), layerA, light, tint(paint.primary()), skin, false); layer(ps, buf.getBuffer(RenderType.entityCutoutNoCull(layerB)), layerB, light, tint(paint.secondary()), skin, false); }
        if (own) layer(ps, buf.getBuffer(RenderType.entityCutoutNoCull(layerC)), layerC, light, -1, skin, true);
        if (glowPower > 0) { v = buf.getBuffer(RenderType.eyes(glow)); int c = glowColor(glowPower, paint); for (ModelPart m : roots) if (m.visible) Meshes.glow(m, ps, v, glow, LightTexture.FULL_BRIGHT, c); }
    }
    private static final int[] NONE = {};
    private void layer(PoseStack ps, VertexConsumer v, ResourceLocation tex, int light, int color, int[] skin, boolean own) { for (ModelPart m : roots) if (m.visible) { if (skin.length == 0) Meshes.draw(m, ps, v, tex, light, color); else Meshes.painted(m, ps, v, tex, light, color, ids, skin, own); } }
    static int gray(float p) { int v = (int) (255 * Mth.clamp(p, 0, 1)); return 0xFF000000 | v << 16 | v << 8 | v; }
    public void drawArm(PoseStack ps, MultiBufferSource buf, int light, boolean right, float glowPower, Paint paint) {
        hideAll(); (right ? rightArm : leftArm).visible = true;
        passes(ps, buf, light, glowPower, false, paint);
    }
}
