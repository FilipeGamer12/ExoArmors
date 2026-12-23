package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.exoarmors.*;
import dev.exoarmors.data.Paint;
import dev.exoarmors.item.NanoToolItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;

/** A ferramenta nano na mao, na cor da armadura de quem segura, crescendo bloco a bloco quando se forma. */
final class NanoToolRenderer extends BlockEntityWithoutLevelRenderer {
    private static NanoToolRenderer it; static NanoToolRenderer get() { return it == null ? it = new NanoToolRenderer() : it; }
    private NanoToolRenderer() { super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels()); }
    private static int shown = -1; private static long born; private final NanoModel.Look look = new NanoModel.Look();
    /** Quem esta sendo desenhado agora; a camada da armadura avisa. */
    static LivingEntity holder;
    @Override public void renderByItem(ItemStack s, ItemDisplayContext c, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        var me = Minecraft.getInstance().player; boolean mine = c.firstPerson() || holder == null || holder == me; LivingEntity who = mine ? me : holder; Paint p = who == null ? Paint.standard(SuitType.MK4) : Paint.of(who.getItemBySlot(EquipmentSlot.CHEST)); int k = NanoToolItem.kind(s);
        if (mine && c != ItemDisplayContext.GUI) { long now = net.minecraft.Util.getMillis(); if (k != shown || now - last > 250) { shown = k; born = now; } last = now; look.cover = Math.min(1, (now - born) / 380f); } else look.cover = 1;
        ps.pushPose(); ps.translate(.5, .5, .5); ps.mulPose(Axis.ZP.rotationDegrees(-45)); ps.scale(-.92f, -.92f, .92f);
        NanoModel m = NanoModel.tool(k, new Paint(p.primary(), p.secondary(), p.light())); m.draw(ps, buf, 0, light, 1, look); if (look.cover < 1) m.forming(ps, buf, 0, p.light(), look); ps.popPose();
    }
    private static long last;
}
