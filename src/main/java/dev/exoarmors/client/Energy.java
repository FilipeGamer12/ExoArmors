package dev.exoarmors.client;

import com.mojang.blaze3d.pipeline.*;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import dev.exoarmors.ExoArmors;
import dev.exoarmors.compat.ShaderSun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL30;

/** A luz do mod: escudo, chamas, feixes e mostradores. Cada pacote de shaders trata esse tipo de desenho de um jeito, e alguns o deixam opaco ou preto; com eles, ela e guardada durante o quadro e desenhada por cima da imagem pronta, com as cores de sempre. */
final class Energy {
    private static final MultiBufferSource.BufferSource OWN = MultiBufferSource.immediate(new ByteBufferBuilder(65536)); private static final Matrix4f VIEW = new Matrix4f(); private static boolean any, solid, broken; private static final MultiBufferSource.BufferSource HAND = MultiBufferSource.immediate(new ByteBufferBuilder(8192)); private static final Matrix4f HAND_VIEW = new Matrix4f(), HAND_AT = new Matrix4f(); private static boolean hand; private static RenderTarget depth, full; static ShaderInstance shader;
    /** Compara com a profundidade guardada, e nao com a do quadro: o vidro nao tapa a luz de tras dele, mas a mao do jogador tapa. */
    private static final RenderType LIGHT = RenderType.create("exoarmors_light", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 65536, false, true, RenderType.CompositeState.builder().setShaderState(new RenderStateShard.ShaderStateShard(() -> shader)).setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY).setDepthTestState(RenderStateShard.NO_DEPTH_TEST).setCullState(RenderStateShard.NO_CULL).setWriteMaskState(RenderStateShard.COLOR_WRITE).createCompositeState(false));
    private static final VertexConsumer NONE = new VertexConsumer() {
        @Override public VertexConsumer addVertex(float x, float y, float z) { return this; } @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; } @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; } @Override public VertexConsumer setUv2(int u, int v) { return this; } @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    };
    /** Onde desenhar energia agora. */
    static VertexConsumer to(MultiBufferSource buf) {
        if (broken || shader == null || !Meshes.packs || !Meshes.world) return buf.getBuffer(ShieldFx.ENERGY); if (ShaderSun.shadow()) return NONE; if (!RenderSystem.getProjectionMatrix().equals(VIEW, 1e-6f)) { hand = true; HAND_VIEW.set(RenderSystem.getProjectionMatrix()); HAND_AT.set(RenderSystem.getModelViewMatrix()); return HAND.getBuffer(ShieldFx.ENERGY); } // na mao, a perspectiva e outra
        any = true; return OWN.getBuffer(LIGHT);
    }
    /** Comeco do quadro. */
    static void frame() { VIEW.set(RenderSystem.getProjectionMatrix()); solid = false; }
    /** Antes dos blocos transparentes: guarda a profundidade, para o vidro nao esconder a luz que esta atras dele. */
    static void solid() {
        if (!any || broken) return; RenderTarget main = Minecraft.getInstance().getMainRenderTarget(); int draw = GlStateManager._getInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING), read = GlStateManager._getInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        depth = copy(depth, main); solid = true; GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw); GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
    }
    private static RenderTarget copy(RenderTarget to, RenderTarget main) {
        if (to == null || to.width != main.width || to.height != main.height) { if (to != null) to.destroyBuffers(); to = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX); if (main.isStencilEnabled()) to.enableStencil(); } to.copyDepthFrom(main); return to;
    }
    /** O pacote ja terminou a imagem. */
    static void flush(RenderLevelStageEvent e) {
        if (hand) hand(); if (!any) return; any = false; RenderTarget main = Minecraft.getInstance().getMainRenderTarget(); var mv = RenderSystem.getModelViewStack(); mv.pushMatrix(); mv.mul(e.getModelViewMatrix()); RenderSystem.applyModelViewMatrix();
        try { full = copy(full, main); main.bindWrite(true); RenderSystem.setShaderTexture(0, (solid ? depth : full).getDepthTextureId()); RenderSystem.setShaderTexture(1, full.getDepthTextureId()); RenderSystem.disableDepthTest(); OWN.endBatch(); } catch (RuntimeException x) { broken = true; ExoArmors.LOG.error("Energia de volta ao desenho comum: outro mod mudou o desenho do mundo", x); }
        finally { RenderSystem.enableDepthTest(); mv.popMatrix(); RenderSystem.applyModelViewMatrix(); main.bindWrite(true); } // o "sem teste" do jogo so deixa o teste como estava
    }
    /** A luz da mao, com a perspectiva dela e contra a profundidade do quadro, em que a mao ja esta. */
    private static void hand() {
        hand = false; RenderTarget main = Minecraft.getInstance().getMainRenderTarget(); var mv = RenderSystem.getModelViewStack(); RenderSystem.backupProjectionMatrix(); RenderSystem.setProjectionMatrix(HAND_VIEW, VertexSorting.DISTANCE_TO_ORIGIN); mv.pushMatrix(); mv.set(HAND_AT); RenderSystem.applyModelViewMatrix(); main.bindWrite(true); HAND.endBatch(); mv.popMatrix(); RenderSystem.applyModelViewMatrix(); RenderSystem.restoreProjectionMatrix();
    }
    private Energy() {}
}
