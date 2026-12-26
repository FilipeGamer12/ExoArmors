package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.exoarmors.*;
import dev.exoarmors.item.ExoArmorItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public class ExoSuitLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    public ExoSuitLayer(RenderLayerParent<T, M> p) { super(p); }

    @SuppressWarnings("unchecked")
    @Override public void render(PoseStack ps, MultiBufferSource buf, int light, T e, float limb, float amount, float pt, float age, float yaw, float pitch) {
        SuitType posed = null;
        for (int i = 0; i < 4; i++) {
            ItemStack s = e.getItemBySlot(Suit.SLOTS[i]);
            SuitType t = Suit.type(s);
            if (t == null || i == 0 && CaseFx.inside) continue;
            ExoSuitModel m = ExoSuitModel.get(t);
            if (posed != t) {
                getParentModel().copyPropertiesTo((HumanoidModel<T>) (HumanoidModel<?>) m);
                m.animate(SuitAnim.of(e), pt, age); posed = t; if (t == SuitType.MK26) DeepClient.mark(ps, m, e, SuitAnim.of(e));
            }
            m.wound(s.getDamageValue() / (float) Math.max(1, s.getMaxDamage())); m.draw(ps, buf, light, i, glow(s, age), s.hasFoil(), dev.exoarmors.data.Paint.of(s));
        }
        if (e instanceof net.minecraft.world.entity.player.Player q && Suit.core(e) != null) FlightFx.jets(ps, buf, q, SuitAnim.of(e), getParentModel().rightLeg, getParentModel().leftLeg, pt, age);
        if (e instanceof net.minecraft.world.entity.player.Player q && !e.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(Reg.COMMUNICATOR.get()) && Suit.at(e, net.minecraft.world.entity.EquipmentSlot.HEAD) == null && dev.exoarmors.item.CommunicatorItem.curio(q)) { // no Curios: o jogo so desenha o que esta na cabeca
            ps.pushPose(); getParentModel().head.translateAndRotate(ps); net.minecraft.client.renderer.entity.layers.CustomHeadLayer.translateToHead(ps, false); net.minecraft.client.Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(Reg.COMMUNICATOR.get()), net.minecraft.world.item.ItemDisplayContext.HEAD, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, ps, buf, e.level(), 0); ps.popPose();
        }
        SuitAnim a = SuitAnim.of(e); if (a.foldAge >= 0 && a.foldOff && a.foldPaint != null) { // a MK2.5 voltando para a maleta: as pecas ja nao estao no corpo
            ExoSuitModel m = ExoSuitModel.get(SuitType.MK25); getParentModel().copyPropertiesTo((HumanoidModel<T>) (HumanoidModel<?>) m); m.animate(a, pt, age); m.wound(0); float left = CaseFx.progress(a, pt); if (left < .76f) for (int i = CaseFx.inside ? 1 : 0; i < 4; i++) m.draw(ps, buf, light, i, 1 - left, false, a.foldPaint);
        }
        for (int i = 0; i < 4; i++) if (a.ghost[i] > 0 && ExoSuitModel.get(SuitType.MK4) instanceof NanoSuitModel m) { // nanobos recolhendo: a armadura ja nao esta no corpo
            if (posed != SuitType.MK4) { getParentModel().copyPropertiesTo((HumanoidModel<T>) (HumanoidModel<?>) m); m.animate(a, pt, age); posed = SuitType.MK4; }
            m.cover(i, SuitAnim.l(pt, a.ghostO[i], a.ghost[i]) * SuitAnim.SEALED); m.draw(ps, buf, light, i, 1, false, a.ghostPaint[i]);
        }
    }
    static float glow(ItemStack s, float age) {
        int e = ExoArmorItem.energy(s);
        if (e <= 0) return 0;
        float f = e / (float) ((ExoArmorItem) s.getItem()).capacity(s);
        return f < .1f ? .45f + .35f * Mth.sin(age * .5f) : .88f + .12f * Mth.sin(age * .08f); // pisca com pouca carga
    }
}
