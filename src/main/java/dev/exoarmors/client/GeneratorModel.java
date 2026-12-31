package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.exoarmors.block.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;

/** Partes moveis dos geradores; o corpo de cada um e um modelo de bloco comum, e tudo sai de tools/generator.py. MK1: volante, biela, cruzeta e ponteiro. MK2: ventoinha. MK3: nucleo e seis placas. MK4: nucleo e dois aneis. */
public final class GeneratorModel implements BlockEntityRenderer<GeneratorBlockEntity> {
    private static final String[] SHEET = {"steam_generator", "generator_mk2", "generator_mk3", "generator_mk4"};
    private static final float CRANK = 1.4f, ROD = 5, Y = 6, Z = 10;
    /** Barra de carga na frente: meia largura, base, topo e z, por nivel a partir do MK2. */
    private static final float[][] BAR = {{3.5f, 2.67f, 3.28f, 1.7f}, {2.6f, .81f, 1.34f, .6f}, {2.3f, 1.15f, 1.45f, .72f}}; private static final int[] COLOR = {0x54E8FF, 0xB862FF, 0x3CFFB4};
    GeneratorModel(BlockEntityRendererProvider.Context c) {}
    private PoseStack ps; private MultiBufferSource buf; private TextureAtlasSprite tex; private String file; private int light; private float glow;
    /** Desenha a peca com o pivo no lugar dela mais um desvio, em pixels, depois do giro. */
    private void part(String n, float dx, float dy, float dz, org.joml.Quaternionf turn, float scale) { MeshModel.Part p = MeshModel.part(file, n); ps.pushPose(); ps.translate((p.x + dx) / 16, (p.y + dy) / 16, (p.z + dz) / 16); if (turn != null) ps.mulPose(turn); if (scale != 1) ps.scale(scale, scale, scale); p.draw(ps, buf, tex, light, glow); ps.popPose(); }
    @Override public void render(GeneratorBlockEntity g, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        if (g.getLevel() == null || !(g.getBlockState().getBlock() instanceof GeneratorBlock)) return; float a = Mth.lerp(pt, g.spinOld, g.spin), on = g.speed; boolean near = Meshes.near(g.getBlockPos(), 24);
        if (near) { float want = g.gauge(); g.needle = g.needle < 0 ? want : g.needle + (want - g.needle) * .04f; } this.ps = ps; this.buf = buf; this.light = light; glow = g.tier == 1 ? 0 : on; file = "generator" + g.tier; tex = CouplerModel.tex(SHEET[g.tier - 1]);
        ps.pushPose(); ps.translate(.5, 0, .5); ps.mulPose(Axis.YP.rotationDegrees(180 - g.getBlockState().getValue(MachineBlock.FACING).toYRot())); ps.translate(-.5, 0, -.5); var q = new org.joml.Quaternionf();
        switch (g.tier) {
            case 1 -> {
                float up = CRANK * Mth.cos(a), pin = CRANK * Mth.sin(a), reach = Mth.sqrt(ROD * ROD - up * up), rest = Mth.sqrt(ROD * ROD - CRANK * CRANK); part("wheel", 0, 0, 0, Axis.XP.rotation(a), 1);
                part("rod", 0, up - CRANK, pin, Axis.XP.rotation((float) Math.asin(-up / ROD)), 1); part("cross", 0, 0, pin - reach + rest, null, 1); // a cruzeta so corre para a frente e para tras
                if (near) part("needle", 0, 0, 0, Axis.ZP.rotationDegrees(-135 + 270 * g.needle), 1);
            }
            case 2 -> part("fan", 0, 0, 0, Axis.ZP.rotation(a * 2), 1);
            case 3 -> { // paradas, as placas fecham uma capsula em volta do nucleo; ligadas, abrem e giram
                float open = on * on * (3 - 2 * on); part("core", 0, 0, 0, Axis.YP.rotation(a), (.8f + .2f * open) * (1 + .03f * on * Mth.sin(a * 3)));
                for (int i = 0; i < 6; i++) { q.identity().rotateY(i * Mth.PI / 3 + a * .5f).rotateX(.05f * open * Mth.sin(a + i * 1.7f)); float out = 1.5f * (1 - open), y = i * Mth.PI / 3 + a * .5f; part("plate", Mth.sin(y) * out, .35f * open * Mth.sin(a + i * 2.1f), Mth.cos(y) * out, q, 1); }
            }
            default -> { part("core", 0, 0, 0, q.identity().rotateY(a).rotateX(a * .5f), .75f + .25f * on + .04f * on * Mth.sin(a * 2)); part("outer", 0, 0, 0, q.identity().rotateZ(a * .5f).rotateY(a * .5f), 1); part("inner", 0, 0, 0, q.identity().rotateY(-a * .5f).rotateX(a), 1); }
        }
        if (g.tier > 1 && near && !Meshes.shadow()) { // oito celas, da esquerda de quem olha para a direita; a ultima acende aos poucos
            float[] b = BAR[g.tier - 2]; VertexConsumer v = Energy.to(buf); float w = b[0] / 4; for (int i = 0; i < 8; i++) { float f = Mth.clamp(g.needle * 8 - i, 0, 1), x = 8 + b[0] - i * w; if (f > .02f) Renderers.box(ps, v, (x - w + .07f) / 16, b[1] / 16, (b[3] - .03f) / 16, (x - .07f) / 16, b[2] / 16, b[3] / 16, COLOR[g.tier - 2], .25f + .7f * f); }
        }
        ps.popPose();
    }
    @Override public int getViewDistance() { return 96; }
}
