package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.exoarmors.*;
import dev.exoarmors.data.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;

/** A MK4 no corpo: mesmas juntas das outras armaduras, mas a forma vem do desenho de cada jogador. */
final class NanoSuitModel extends ExoSuitModel {
    private final NanoModel.Look look = new NanoModel.Look(); private final float[] cover = {1, 1, 1, 1}; private float bendR, bendL;
    NanoSuitModel(SuitType t, ModelPart root) { super(t, root); }

    @Override public void neutral() { super.neutral(); look.cloak = look.wound = 0; }
    @Override public void animate(SuitAnim a, float pt, float age) {
        for (int i = 0; i < 4; i++) cover[i] = SuitAnim.l(pt, a.assembleO[i], a.assemble[i]);
        look.fly = SuitAnim.l(pt, a.wingsO, a.wings); look.fight = SuitAnim.l(pt, a.fightO, a.fight); look.cloak = SuitAnim.l(pt, a.cloakO, a.cloak) * (.94f + .06f * Mth.sin(age * .3f)); look.wound = 0;
        float k = a.landing(pt); bendR = k > 0 ? k * .72f : a.knee(true, pt); bendL = k > 0 ? k * 1.42f : a.knee(false, pt); head.xScale = head.yScale = head.zScale = 1;
    }
    /** Forma parcial de um conjunto que ja saiu do corpo. */
    void cover(int slot, float v) { cover[slot] = v; }
    @Override public void wound(float part) { look.wound = Mth.clamp(part, 0, 1); }
    @Override public void draw(PoseStack ps, MultiBufferSource buf, int light, int slot, float glow, boolean foil, Paint paint) {
        NanoModel m = NanoModel.of(paint); look.cover = cover[slot]; int[] r = SLOT[slot]; for (int phase = 0; phase < 3; phase++) for (int k : r) part(m, ps, buf, light, glow, paint, bone(k), k, phase);
    }
    private static final int[][] SLOT = {{0}, {1, 3, 4}, {2, 5, 6}, {7, 8}};
    private ModelPart bone(int r) { return r == 0 ? head : r <= 2 ? body : r == 3 ? rightArm : r == 4 ? leftArm : r % 2 == 1 ? rightLeg : leftLeg; }
    @Override void drawOnly(PoseStack ps, MultiBufferSource buf, int light, String part, Paint paint, float glow) {
        int r = switch (part) { case "head" -> 0; case "chest" -> 1; case "waist" -> 2; case "right_arm" -> 3; case "left_arm" -> 4; case "right_thigh" -> 5; case "left_thigh" -> 6; case "right_boot" -> 7; default -> 8; };
        look.cover = 1; part(NanoModel.of(paint), ps, buf, light, glow, paint, r == 0 ? head : r <= 2 ? body : r == 3 ? rightArm : r == 4 ? leftArm : r % 2 == 1 ? rightLeg : leftLeg, r);
    }
    @Override public void drawArm(PoseStack ps, MultiBufferSource buf, int light, boolean right, float glow, Paint paint) { look.cover = cover[1]; part(NanoModel.of(paint), ps, buf, light, glow, paint, right ? rightArm : leftArm, right ? 3 : 4); }
    private void part(NanoModel m, PoseStack ps, MultiBufferSource buf, int light, float glow, Paint paint, ModelPart bone, int region) { for (int i = 0; i < 3; i++) part(m, ps, buf, light, glow, paint, bone, region, i); }
    /** phase: 0 corpo, 1 luzes, 2 blocos ainda se formando. */
    private void part(NanoModel m, PoseStack ps, MultiBufferSource buf, int light, float glow, Paint paint, ModelPart bone, int region, int phase) {
        if (phase == 2 && !(look.cover < 1 || look.fly > .01f && look.fly < .99f || look.fight > .01f && look.fight < .99f)) return; ps.pushPose(); bone.translateAndRotate(ps); float b = region == 7 ? bendR : region == 8 ? bendL : 0;
        if (b != 0) { ps.translate(0, 6.5f / 16, 0); ps.mulPose(Axis.XP.rotation(b)); ps.translate(0, -6.5f / 16, 0); } // a canela dobra no joelho
        if (phase == 0) m.body(ps, buf, region, light, look); else if (phase == 1) m.shine(ps, buf, region, glow, look); else m.forming(ps, buf, region, paint.light(), look); ps.popPose();
    }
}
