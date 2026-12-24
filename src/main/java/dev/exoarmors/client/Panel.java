package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.*;

/** Desenho em telas dentro do mundo: 1 unidade = 1 pixel, x para a direita e y para baixo, vistos de frente. */
final class Panel {
    private final PoseStack ps; private final MultiBufferSource buf; final Font font = Minecraft.getInstance().font;
    Panel(PoseStack ps, MultiBufferSource buf) { this.ps = ps; this.buf = buf; }
    /** O mesmo fundo de texto do jogo, num lote so nosso: as letras gravam profundidade e ficam por cima, sem um envio a cada troca. */
    static final RenderType FILL = RenderType.create("exoarmors_panel", DefaultVertexFormat.POSITION_COLOR_LIGHTMAP, VertexFormat.Mode.QUADS, 16384, false, false, RenderType.CompositeState.builder().setShaderState(RenderStateShard.RENDERTYPE_TEXT_BACKGROUND_SHADER).setTextureState(RenderStateShard.NO_TEXTURE).setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY).setLightmapState(RenderStateShard.LIGHTMAP).createCompositeState(false));
    void fill(float x0, float y0, float x1, float y1, int argb) { fill(x0, y0, x1, y1, argb, 0); }
    /** up afasta da tela, em pixels, o que fica por cima de outro preenchimento. */
    void fill(float x0, float y0, float x1, float y1, int argb, float up) {
        var v = buf.getBuffer(FILL); var m = ps.last().pose();
        v.addVertex(m, x0, y0, -up).setColor(argb).setLight(LightTexture.FULL_BRIGHT); v.addVertex(m, x0, y1, -up).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        v.addVertex(m, x1, y1, -up).setColor(argb).setLight(LightTexture.FULL_BRIGHT); v.addVertex(m, x1, y0, -up).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
    }
    void text(String s, float x, float y, float size, int argb) {
        ps.pushPose(); ps.translate(x, y, -.25f); ps.scale(size, size, size); font.drawInBatch(s, 0, 0, argb, false, ps.last().pose(), buf, Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT); ps.popPose();
    }
    void right(String s, float x, float y, float size, int argb) { text(s, x - font.width(s) * size, y, size, argb); }
    /** Encolhe para caber na largura. */
    void fit(String s, float x, float y, float size, float w, int argb) { float k = Math.min(size, w / Math.max(1, font.width(s))); text(s, x, y + (size - k) * 4, k, argb); }
    void bar(float x, float y, float w, float h, float v, int on, int off) { fill(x, y, x + w, y + h, off); float k = Math.max(0, Math.min(1, v)); if (k > 0) fill(x, y, x + w * k, y + h, on, .1f); }
}
