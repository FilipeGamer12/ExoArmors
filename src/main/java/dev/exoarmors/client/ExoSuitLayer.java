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
            if (t == null) continue;
            ExoSuitModel m = ExoSuitModel.get(t);
            if (posed != t) {
                getParentModel().copyPropertiesTo((HumanoidModel<T>) (HumanoidModel<?>) m);
                m.animate(SuitAnim.of(e), pt, age); posed = t;
            }
            m.draw(ps, buf, light, i, glow(s, age), s.hasFoil(), dev.exoarmors.data.Paint.of(s));
        }
    }
    static float glow(ItemStack s, float age) {
        int e = ExoArmorItem.energy(s);
        if (e <= 0) return 0;
        float f = e / (float) ((ExoArmorItem) s.getItem()).capacity(s);
        return f < .1f ? .45f + .35f * Mth.sin(age * .5f) : .88f + .12f * Mth.sin(age * .08f); // pisca com pouca carga
    }
}
