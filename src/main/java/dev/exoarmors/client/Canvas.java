package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.*;
import java.util.*;
import java.util.function.BiConsumer;
import net.minecraft.client.renderer.*;
import net.minecraft.core.BlockPos;
import org.joml.*;

/** Tela de uma maquina: montar os textos custa caro, entao o desenho pronto e guardado e so refeito algumas vezes por segundo, conforme a distancia. Entre uma vez e outra, so muda de lugar. */
final class Canvas implements MultiBufferSource {
    private static final Map<Object, Canvas> ALL = new WeakHashMap<>();
    static void clear() { ALL.clear(); }

    /** Desenha a tela de um dono (o bloco), refazendo-a se ja for hora. draw recebe a origem da tela como origem. */
    static void show(Object owner, BlockPos at, PoseStack ps, MultiBufferSource buf, BiConsumer<PoseStack, MultiBufferSource> draw) {
        if (Meshes.shadow()) return; if (!Meshes.world || Meshes.plain) { draw.accept(ps, buf); return; } // no Ponder e em telas, direto
        Canvas c = ALL.computeIfAbsent(owner, k -> new Canvas()); long now = net.minecraft.Util.getMillis(); int wait = Meshes.near(at, 6) ? 16 : Meshes.near(at, 14) ? 50 : 125;
        if (now - c.born >= wait || now < c.born) { c.born = now; for (Sheet s : c.sheets.values()) s.n = 0; draw.accept(new PoseStack(), c); }
        Matrix4f m = ps.last().pose(); for (var e : c.sheets.entrySet()) if (e.getValue().n > 0) e.getValue().replay(m, buf.getBuffer(e.getKey()));
    }
    private long born = -1000; private final Map<RenderType, Sheet> sheets = new LinkedHashMap<>();
    @Override public VertexConsumer getBuffer(RenderType t) { return sheets.computeIfAbsent(t, k -> new Sheet()); }

    /** Os vertices de um tipo de desenho: posicao e textura, cor e luz. */
    private static final class Sheet implements VertexConsumer {
        private int n; private float[] f = new float[5 * 256]; private int[] i = new int[3 * 256];
        @Override public VertexConsumer addVertex(float x, float y, float z) { if (n * 5 == f.length) { f = Arrays.copyOf(f, f.length * 2); i = Arrays.copyOf(i, i.length * 2); } int k = n * 5; f[k] = x; f[k + 1] = y; f[k + 2] = z; f[k + 3] = f[k + 4] = 0; i[n * 3] = -1; i[n * 3 + 1] = i[n * 3 + 2] = 0; n++; return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { i[n * 3 - 3] = a << 24 | r << 16 | g << 8 | b; return this; }
        @Override public VertexConsumer setUv(float u, float v) { f[n * 5 - 2] = u; f[n * 5 - 1] = v; return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { i[n * 3 - 2] = u; i[n * 3 - 1] = v; return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
        private static final Vector3f P = new Vector3f();
        void replay(Matrix4f m, VertexConsumer v) { for (int k = 0; k < n; k++) { int q = k * 5, c = k * 3; m.transformPosition(f[q], f[q + 1], f[q + 2], P); v.addVertex(P.x, P.y, P.z).setColor(i[c]).setUv(f[q + 3], f[q + 4]).setUv2(i[c + 1], i[c + 2]); } }
    }
    private Canvas() {}
}
