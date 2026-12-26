package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.entity.*;
import dev.exoarmors.item.ExoArmorItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

public final class Renderers {
    static void box(PoseStack ps, VertexConsumer v, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, float a) {
        var m = ps.last().pose();
        int c = (int) (Mth.clamp(a, 0, 1) * 255) << 24 | rgb;
        float[][] q = {{x0,y0,z0, x0,y1,z0, x1,y1,z0, x1,y0,z0}, {x0,y0,z1, x1,y0,z1, x1,y1,z1, x0,y1,z1}, {x0,y0,z0, x0,y0,z1, x0,y1,z1, x0,y1,z0},
                {x1,y0,z0, x1,y1,z0, x1,y1,z1, x1,y0,z1}, {x0,y0,z0, x1,y0,z0, x1,y0,z1, x0,y0,z1}, {x0,y1,z0, x0,y1,z1, x1,y1,z1, x1,y1,z0}};
        for (float[] f : q) for (int i = 0; i < 12; i += 3) v.addVertex(m, f[i], f[i + 1], f[i + 2]).setColor(c);
    }

    static final class Bolt extends EntityRenderer<ExoBolt> {
        Bolt(EntityRendererProvider.Context c) { super(c); }
        @Override public ResourceLocation getTextureLocation(ExoBolt e) { return TextureAtlas.LOCATION_BLOCKS; }
        @Override public void render(ExoBolt e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
            ps.pushPose();
            ps.translate(0, .17, 0);
            var v = e.getDeltaMovement(); var dir = v.lengthSqr() > 1e-4 ? v.normalize() : e.getLookAngle();
            switch (e.kind()) {
                case ExoBolt.DRONE -> { ShieldFx.trail(ps, buf, dir.scale(-1.3), .07f, e.color(), .9f); ShieldFx.orb(ps, buf, .1f, e.color(), 1); }
                case ExoBolt.ION -> ShieldFx.bolt(ps, buf, dir, .85f, .04f, e.color());
                default -> { ShieldFx.trail(ps, buf, dir.scale(-2), .08f, e.color(), .7f); ShieldFx.bolt(ps, buf, dir, .55f, .06f, e.color()); }
            }
            ps.popPose();
        }
    }

    static final class Piece extends EntityRenderer<SuitPieceEntity> {
        Piece(EntityRendererProvider.Context c) { super(c); }
        @Override public ResourceLocation getTextureLocation(SuitPieceEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
        @Override public void render(SuitPieceEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
            if (!(e.item().getItem() instanceof ExoArmorItem a)) return;
            int slot = DockBlockEntity.slot(a.getEquipmentSlot());
            float t = e.tickCount + pt;
            ps.pushPose();
            if (e.swarm()) { var d = e.getDeltaMovement(); int c = dev.exoarmors.data.Paint.of(e.item()).light(); if (d.lengthSqr() > .02) ShieldFx.trail(ps, buf, d.scale(-3.5), .2f, c, .6f); NanoFx.cloud(ps, buf, d.scale(-3.2), t, c); ps.popPose(); return; }
            ps.translate(0, .3, 0);
            var v = e.getDeltaMovement(); int light2 = dev.exoarmors.data.Paint.of(e.item()).light();
            if (v.lengthSqr() > .01) { ShieldFx.trail(ps, buf, v.scale(-3), .13f, light2, .9f); ShieldFx.orb(ps, buf, .09f, light2, .8f); } // propulsor
            if (v.horizontalDistanceSqr() > .001) ps.mulPose(Axis.YP.rotation((float) Mth.atan2(-v.x, -v.z)));
            ps.mulPose(Axis.XP.rotationDegrees((float) Mth.clamp(v.length() * -35, -60, 0)));
            ps.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t * .25f) * 25));
            ps.scale(-1, -1, 1);
            ps.translate(0, new float[]{.25f, -.35f, -1f, -1.3f}[slot], 0);
            ExoSuitModel m = ExoSuitModel.get(a.suit);
            m.neutral();
            m.draw(ps, buf, light, slot, 1, false, dev.exoarmors.data.Paint.of(e.item()));
            ps.popPose();
        }
    }

    /** MK1 parada, aberta. */
    static final class OpenSuit extends EntityRenderer<OpenSuitEntity> {
        private final RackModel.Shell suit, mole;
        OpenSuit(EntityRendererProvider.Context c) { super(c); suit = RackModel.Shell.of(c.bakeLayer(RackModel.OPEN), "mk1"); mole = RackModel.Shell.of(c.bakeLayer(RackModel.OPEN_MOLE), "mk15"); shadowRadius = .5f; }
        @Override public ResourceLocation getTextureLocation(OpenSuitEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
        @Override public void render(OpenSuitEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
            super.render(e, yaw, pt, ps, buf, light); float k = e.shake(pt); ps.pushPose(); ps.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(pt, e.yRotO, e.getYRot()))); if (k > 0) ps.mulPose(Axis.ZP.rotationDegrees(Mth.sin(k * 2.2f) * k * .5f)); ps.scale(-RackModel.K, -RackModel.K, RackModel.K); ps.translate(0, -1.501, 0);
            RackModel.shells(e.mole() ? mole : suit, e::has, e.open(pt), ps, buf, light); ps.popPose();
        }
    }

    private Renderers() {}
}
