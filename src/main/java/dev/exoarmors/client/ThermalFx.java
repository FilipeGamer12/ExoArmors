package dev.exoarmors.client;

import com.mojang.blaze3d.pipeline.*;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import dev.exoarmors.*;
import dev.exoarmors.data.SuitState;
import java.lang.reflect.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.*;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/** Visao termica: os seres vivos, os blocos e os liquidos quentes sao redesenhados num quadro so de calor, e a tela inteira passa por uma paleta termica. */
public final class ThermalFx {
    public static final TagKey<Block> HOT = TagKey.create(Registries.BLOCK, ExoArmors.id("hot_blocks")), COLD = TagKey.create(Registries.BLOCK, ExoArmors.id("cold_blocks"));
    private static final int RANGE = 24, LIMIT = 900; private static ShaderInstance heat, view; private static TextureTarget mask, scene; private static boolean broken;
    private static final MultiBufferSource.BufferSource BUF = MultiBufferSource.immediate(new ByteBufferBuilder(1 << 18));
    private record Spot(BlockPos pos, BlockState state, float heat) {}
    private static List<Spot> spots = List.of();
    /** Para testes: quantas fontes de calor o ultimo quadro desenhou. */
    public static int creatures, blocks, shots; public static float sun;

    static void shaders(RegisterShadersEvent e) { try { e.registerShader(new ShaderInstance(e.getResourceProvider(), ExoArmors.id("light"), DefaultVertexFormat.POSITION_COLOR), s -> Energy.shader = s); e.registerShader(new ShaderInstance(e.getResourceProvider(), ExoArmors.id("heat"), DefaultVertexFormat.NEW_ENTITY), s -> heat = s); e.registerShader(new ShaderInstance(e.getResourceProvider(), ExoArmors.id("thermal"), DefaultVertexFormat.POSITION), s -> view = s); } catch (java.io.IOException x) { ExoArmors.LOG.error("Visao termica sem shader", x); } }
    public static boolean on() { var p = Minecraft.getInstance().player; return p != null && !broken && heat != null && view != null && Suit.state(p).has(SuitState.THERMAL); }

    // ------------------------------------------------------------------ o que e quente
    /** 0 frio; vivos de sangue quente perto de 0,8 e o que pega fogo no maximo. */
    public static float heat(Entity e) {
        if (e instanceof dev.exoarmors.entity.ExoBolt || e instanceof net.minecraft.world.entity.projectile.Fireball) return 1; // plasma e fogo
        if (!(e instanceof LivingEntity l) || e instanceof ArmorStand || !l.isAlive()) return 0;
        return e.isOnFire() || e.getType().fireImmune() && !(e instanceof Player) ? 1 : e.getType().is(EntityTypeTags.UNDEAD) ? .52f : e.getType().is(EntityTypeTags.ARTHROPOD) || e.getType().is(EntityTypeTags.AQUATIC) ? .62f : .8f;
    }
    public static float heat(BlockState s) {
        if (s.isAir() || s.is(COLD)) return 0; if (!s.getFluidState().isEmpty() && s.getFluidState().getFluidType().getTemperature() >= 500) return 1;
        if (s.hasProperty(BlockStateProperties.LIT) && !s.getValue(BlockStateProperties.LIT)) return 0; return s.is(HOT) ? 1 : s.hasProperty(BlockStateProperties.LIT) ? .82f : 0;
    }
    static void tick(Minecraft mc, Player p) {
        if (!Suit.state(p).has(SuitState.THERMAL)) { spots = List.of(); return; } if (p.tickCount % 10 != 0) return; var l = mc.level; BlockPos c = p.blockPosition(); List<Spot> o = new ArrayList<>();
        for (int cx = c.getX() - RANGE >> 4; cx <= c.getX() + RANGE >> 4; cx++) for (int cz = c.getZ() - RANGE >> 4; cz <= c.getZ() + RANGE >> 4; cz++) {
            var k = l.getChunk(cx, cz); LevelChunkSection[] ss = k.getSections();
            for (int q = 0; q < ss.length; q++) {
                int y0 = SectionPos.sectionToBlockCoord(k.getSectionYFromSectionIndex(q)); if (y0 > c.getY() + RANGE || y0 + 15 < c.getY() - RANGE || ss[q].hasOnlyAir() || !ss[q].maybeHas(s -> heat(s) > 0)) continue;
                for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) { BlockState s = ss[q].getBlockState(x, y, z); float h = heat(s); if (h <= 0) continue; BlockPos at = new BlockPos((cx << 4) + x, y0 + y, (cz << 4) + z); if (at.distSqr(c) <= RANGE * RANGE && open(l, at, s)) o.add(new Spot(at, s, h)); }
            }
        }
        o.sort(Comparator.comparingDouble(s -> s.pos.distSqr(c))); spots = o.size() > LIMIT ? List.copyOf(o.subList(0, LIMIT)) : o;
    }
    /** Lava enterrada em lava nao aparece: poupa o desenho. */
    private static boolean open(net.minecraft.world.level.Level l, BlockPos p, BlockState s) { for (Direction d : Direction.values()) { BlockState n = l.getBlockState(p.relative(d)); if (n.getBlock() != s.getBlock() && !n.isSolidRender(l, p.relative(d))) return true; } return false; }

    // ------------------------------------------------------------------ desenho
    private static final Map<ResourceLocation, RenderType> TYPES = new HashMap<>(); private static final Map<RenderType, Optional<ResourceLocation>> TEXTURES = new WeakHashMap<>();
    private static RenderType type(ResourceLocation tex) { return TYPES.computeIfAbsent(tex, t -> RenderType.create("exoarmors_heat", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, false, RenderType.CompositeState.builder().setShaderState(new RenderStateShard.ShaderStateShard(() -> heat)).setTextureState(new RenderStateShard.TextureStateShard(t, false, false)).setCullState(RenderStateShard.NO_CULL).setLayeringState(RenderStateShard.VIEW_OFFSET_Z_LAYERING).createCompositeState(false))); }
    /** O jogo nao diz qual textura um tipo usa; so para recortar as partes transparentes. */
    private static Optional<ResourceLocation> texture(RenderType t) {
        return TEXTURES.computeIfAbsent(t, k -> { try {
            Method m = null; for (Class<?> c = k.getClass(); c != null && m == null; c = c.getSuperclass()) try { m = c.getDeclaredMethod("state"); } catch (NoSuchMethodException x) { /* sobe na hierarquia */ } if (m == null) return Optional.empty(); m.setAccessible(true); Object st = m.invoke(k); Field f = st.getClass().getDeclaredField("textureState"); f.setAccessible(true); Object tx = f.get(st);
            Method c = null; for (Class<?> q = tx.getClass(); q != null && c == null; q = q.getSuperclass()) try { c = q.getDeclaredMethod("cutoutTexture"); } catch (NoSuchMethodException x) { /* idem */ } c.setAccessible(true); @SuppressWarnings("unchecked") var r = (Optional<ResourceLocation>) c.invoke(tx); return r;
        } catch (ReflectiveOperationException | RuntimeException x) { return Optional.empty(); } });
    }
    private static final VertexConsumer NONE = new VertexConsumer() { public VertexConsumer addVertex(float x, float y, float z) { return this; } public VertexConsumer setColor(int r, int g, int b, int a) { return this; } public VertexConsumer setUv(float u, float v) { return this; } public VertexConsumer setUv1(int u, int v) { return this; } public VertexConsumer setUv2(int u, int v) { return this; } public VertexConsumer setNormal(float x, float y, float z) { return this; } };
    private record Tint(VertexConsumer to, int v) implements VertexConsumer {
        public VertexConsumer addVertex(float x, float y, float z) { to.addVertex(x, y, z); return this; } public VertexConsumer setColor(int r, int g, int b, int a) { to.setColor(v, 0, 0, 255); return this; } public VertexConsumer setUv(float a, float b) { to.setUv(a, b); return this; }
        public VertexConsumer setUv1(int a, int b) { to.setUv1(a, b); return this; } public VertexConsumer setUv2(int a, int b) { to.setUv2(a, b); return this; } public VertexConsumer setNormal(float x, float y, float z) { to.setNormal(x, y, z); return this; }
    }
    private static MultiBufferSource hot(float h) { int v = Math.round(255 * h); return t -> t.format() != DefaultVertexFormat.NEW_ENTITY || t.mode() != VertexFormat.Mode.QUADS ? NONE : texture(t).<VertexConsumer>map(x -> new Tint(BUF.getBuffer(type(x)), v)).orElse(NONE); }

    static void render(RenderLevelStageEvent e) {
        if (!on()) return; Minecraft mc = Minecraft.getInstance(); RenderTarget main = mc.getMainRenderTarget();
        try {
            if (mask == null || mask.width != main.width || mask.height != main.height) { if (mask != null) { mask.destroyBuffers(); scene.destroyBuffers(); } mask = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX); scene = new TextureTarget(main.width, main.height, false, Minecraft.ON_OSX); mask.setClearColor(0, 0, 0, 0); if (main.isStencilEnabled()) mask.enableStencil(); }
            var mv = RenderSystem.getModelViewStack(); mv.pushMatrix(); mv.mul(e.getModelViewMatrix()); RenderSystem.applyModelViewMatrix();
            try {
                mask.clear(Minecraft.ON_OSX); mask.bindWrite(true); ready(); sky(mc, e); // o sol vem antes da profundidade: o relevo o encobre no shader
                mask.copyDepthFrom(main); mask.bindWrite(true); ready(); warm(mc, e);
            } finally { mv.popMatrix(); RenderSystem.applyModelViewMatrix(); }
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId); GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, scene.frameBufferId); GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, main.width, main.height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
            main.bindWrite(true); RenderSystem.disableDepthTest(); RenderSystem.depthMask(false); RenderSystem.disableCull(); RenderSystem.setShader(() -> view); RenderSystem.setShaderTexture(0, scene.getColorTextureId()); RenderSystem.setShaderTexture(1, mask.getColorTextureId()); RenderSystem.setShaderTexture(2, mask.getDepthTextureId());
            BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION); b.addVertex(-1, -1, 0); b.addVertex(1, -1, 0); b.addVertex(1, 1, 0); b.addVertex(-1, 1, 0); BufferUploader.drawWithShader(b.buildOrThrow());
        } catch (RuntimeException x) { broken = true; ExoArmors.LOG.error("Visao termica desligada: outro mod mudou o desenho do mundo", x); }
        finally { main.bindWrite(true); RenderSystem.depthMask(true); RenderSystem.enableDepthTest(); RenderSystem.enableCull(); RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc(); }
    }
    private static void ready() { RenderSystem.enableDepthTest(); RenderSystem.disableBlend(); RenderSystem.depthMask(true); RenderSystem.colorMask(true, true, true, true); }
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    /** Recebe os tracos de luz do ShieldFx e guarda so o calor: o alfa deles vira temperatura. sky: canal do sol. */
    private record Glow(VertexConsumer to, float h, boolean sky) implements VertexConsumer {
        public VertexConsumer addVertex(float x, float y, float z) { to.addVertex(x, y, z); return this; } public VertexConsumer setColor(int r, int g, int b, int a) { int v = Math.round(h * a); to.setColor(sky ? 0 : v, sky ? v : 0, 0, 255).setUv(.5f, .5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 0); return this; }
        public VertexConsumer setUv(float a, float b) { return this; } public VertexConsumer setUv1(int a, int b) { return this; } public VertexConsumer setUv2(int a, int b) { return this; } public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
    /** Onde dois claroes se cruzam vale o mais quente; nao mexe na profundidade. */
    private static RenderType light;
    private static VertexConsumer glow(float h, boolean sky) {
        if (light == null) light = RenderType.create("exoarmors_heat_light", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, false, RenderType.CompositeState.builder().setShaderState(new RenderStateShard.ShaderStateShard(() -> heat)).setTextureState(new RenderStateShard.TextureStateShard(WHITE, false, false)).setCullState(RenderStateShard.NO_CULL).setWriteMaskState(RenderStateShard.COLOR_WRITE)
                .setTransparencyState(new RenderStateShard.TransparencyStateShard("exoarmors_hottest", () -> { RenderSystem.enableBlend(); RenderSystem.blendFunc(GL11.GL_ONE, GL11.GL_ONE); RenderSystem.blendEquation(org.lwjgl.opengl.GL14.GL_MAX); }, () -> { RenderSystem.blendEquation(org.lwjgl.opengl.GL14.GL_FUNC_ADD); RenderSystem.disableBlend(); RenderSystem.defaultBlendFunc(); })).createCompositeState(false));
        return new Glow(BUF.getBuffer(light), h, sky);
    }
    /** O sol na mesma posicao em que o jogo, ou o pacote de shaders, o desenha; a chuva o esfria ate sumir. */
    private static void sky(Minecraft mc, RenderLevelStageEvent e) {
        var l = mc.level; float pt = mc.getTimer().getGameTimeDeltaPartialTick(false); sun = 0; if (l.effects().skyType() != DimensionSpecialEffects.SkyType.NORMAL) return;
        PoseStack ps = new PoseStack(); ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-90)); ps.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(dev.exoarmors.compat.ShaderSun.tilt())); ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(l.getTimeOfDay(pt) * 360)); var m = ps.last().pose(); var at = m.transformPosition(0, 100, 0, new org.joml.Vector3f()); float k = (1 - l.getRainLevel(pt)) * Mth.clamp((at.y + 18) / 14, 0, 1); if (k <= .02f) return; sun = k;
        VertexConsumer v = glow(k, true); for (int i = 0; i < 3; i++) ShieldFx.disc(v, new Vec3(at), 34 - i * 8, 0, .34f + i * .16f); // halo em tres camadas
        if (dev.exoarmors.compat.ShaderSun.active()) { // nos shaders o sol e redondo e menor
            for (int i = 0; i < 16; i++) { double a = i * Math.PI / 8, b = a + Math.PI / 8; float r = 5; v.addVertex(m, 0, 100, 0).setColor(-1); v.addVertex(m, (float) Math.cos(a) * r, 100, (float) Math.sin(a) * r).setColor(-1); v.addVertex(m, (float) Math.cos((a + b) / 2) * r, 100, (float) Math.sin((a + b) / 2) * r).setColor(-1); v.addVertex(m, (float) Math.cos(b) * r, 100, (float) Math.sin(b) * r).setColor(-1); }
            BUF.endBatch(); return;
        }
        float q = 7.6f; v.addVertex(m, -q, 100, -q).setColor(-1); v.addVertex(m, q, 100, -q).setColor(-1); v.addVertex(m, q, 100, q).setColor(-1); v.addVertex(m, -q, 100, q).setColor(-1); BUF.endBatch();
    }
    /** Plasma em voo, feixe, esfera de carga e o jato das botas. */
    private static void plasma(Minecraft mc, RenderLevelStageEvent e, Vec3 cam, float pt) {
        int n = 0; VertexConsumer v = glow(1, false);
        for (Entity x : mc.level.entitiesForRendering()) if (x instanceof dev.exoarmors.entity.ExoBolt b && x.distanceToSqr(cam) < 96 * 96) {
            Vec3 c = b.getPosition(pt).add(0, .17, 0).subtract(cam), d = b.getDeltaMovement(); d = d.lengthSqr() > 1e-4 ? d.normalize() : b.getLookAngle(); boolean drone = b.kind() == dev.exoarmors.entity.ExoBolt.DRONE; n++;
            ShieldFx.ribbon(v, c.subtract(d.scale(drone ? 1.1 : 1.7)), c.add(d.scale(drone ? .1 : .5)), .03f, drone ? .16f : .2f, 0, .15f, 1); ShieldFx.disc(v, c, drone ? .3f : .34f, 0, 1);
        }
        for (Player p : mc.level.players()) {
            SuitAnim a = SuitAnim.of(p); boolean self = p == mc.getCameraEntity() && !e.getCamera().isDetached(); float ch = SuitAnim.l(pt, a.chargeO, a.charge);
            if (ch > .01f) { Vec3 c = p.getEyePosition(pt).add(p.getViewVector(pt).scale(self ? 1.5 : 1.05)).add(0, self ? -.42 : -.3, 0).subtract(cam); ShieldFx.disc(v, c, .12f + .4f * ch, 0, .5f + .5f * ch); }
            if (!self && Suit.state(p).has(SuitState.FLIGHT) && !p.onGround()) { Vec3 dir = new Vec3(0, 1, 0).lerp(p.getViewVector(pt), a.boost).normalize(), side = Vec3.directionFromRotation(0, p.yBodyRot + 90).scale(.13), f = p.getPosition(pt).add(0, .9, 0).subtract(dir.scale(.95)).subtract(cam); for (int i = -1; i <= 1; i += 2) ShieldFx.ribbon(v, f.add(side.scale(i)), f.add(side.scale(i)).subtract(dir.scale(.5 + a.boost)), .12f, .04f, 0, .95f, .1f); }
        }
        ClientEvents.heat(v, cam); shots = n; BUF.endBatch();
    }
    private static void warm(Minecraft mc, RenderLevelStageEvent e) {
        Vec3 cam = e.getCamera().getPosition(); float pt = e.getPartialTick() == null ? 1 : e.getPartialTick().getGameTimeDeltaPartialTick(false); PoseStack ps = new PoseStack(); var d = mc.getEntityRenderDispatcher(); int n = 0;
        d.setRenderShadow(false);
        for (Entity x : mc.level.entitiesForRendering()) {
            if (x instanceof dev.exoarmors.entity.ExoBolt) continue; float h = heat(x); if (h <= 0 || x == mc.getCameraEntity() && !e.getCamera().isDetached() || x.distanceToSqr(cam) > 96 * 96 || !e.getFrustum().isVisible(x.getBoundingBoxForCulling().inflate(.5))) continue; n++;
            float t = mc.getTimer().getGameTimeDeltaPartialTick(false); d.render(x, Mth.lerp(t, x.xOld, x.getX()) - cam.x, Mth.lerp(t, x.yOld, x.getY()) - cam.y, Mth.lerp(t, x.zOld, x.getZ()) - cam.z, Mth.lerp(t, x.yRotO, x.getYRot()), t, ps, hot(h), LightTexture.FULL_BRIGHT);
        }
        d.setRenderShadow(mc.options.entityShadows().get()); creatures = n; blocks = spots.size();
        for (Spot s : spots) {
            if (mc.level.getBlockState(s.pos) != s.state) continue; ps.pushPose(); ps.translate(s.pos.getX() - cam.x, s.pos.getY() - cam.y, s.pos.getZ() - cam.z);
            if (!s.state.getFluidState().isEmpty()) fluid(mc, s, ps); if (s.state.getRenderShape() == net.minecraft.world.level.block.RenderShape.MODEL) mc.getBlockRenderer().renderSingleBlock(s.state, ps, hot(s.heat), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY); ps.popPose();
        }
        BUF.endBatch(); plasma(mc, e, cam, mc.getTimer().getGameTimeDeltaPartialTick(false));
    }
    private static void fluid(Minecraft mc, Spot s, PoseStack ps) {
        var f = s.state.getFluidState(); boolean over = mc.level.getFluidState(s.pos.above()).getType().isSame(f.getType()); float h = over ? 1 : f.getHeight(mc.level, s.pos); TextureAtlasSprite t = mc.getBlockRenderer().getBlockModelShaper().getParticleIcon(s.state); VertexConsumer v = hot(s.heat).getBuffer(Sheets.cutoutBlockSheet());
        for (float[] q : CouplerModel.faces(0, 0, 0, 1, h, 1)) { Direction d = Direction.getNearest(q[12], q[13], q[14]); BlockPos n = s.pos.relative(d); if (mc.level.getFluidState(n).getType().isSame(f.getType()) || d != Direction.UP && mc.level.getBlockState(n).isSolidRender(mc.level, n)) continue; CouplerModel.quad(ps.last(), v, LightTexture.FULL_BRIGHT, q, t); }
    }
    private ThermalFx() {}
}
