package dev.exoarmors.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.exoarmors.*;
import dev.exoarmors.compat.CuriosBridge;
import net.minecraft.client.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.*;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Voo que nao e das nossas armaduras: itens que dao o voo do criativo (Angel Ring e aneis) e jetpacks de outros mods, que o Jervis pilota pelas teclas, gastando o combustivel deles. */
final class OtherFlight {
    static final int NONE = 0, WINGS = 1, JETPACK = 2, /** Nao e voo: a MK1 vai a pe (Walker), haja ou nao outro voo por perto. */ WALK = 3;
    /** Datapacks podem incluir jetpacks que o nome do item nao denuncia. */
    private static final TagKey<Item> JETPACKS = TagKey.create(Registries.ITEM, ExoArmors.id("jetpacks"));
    private static boolean jetpack(ItemStack s) { return !s.isEmpty() && (s.is(JETPACKS) || BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().contains("jetpack")); }
    static ItemStack pack(LocalPlayer p) { ItemStack c = p.getItemBySlot(EquipmentSlot.CHEST); if (jetpack(c)) return c; ItemStack[] f = {ItemStack.EMPTY}; CuriosBridge.each(p, OtherFlight::jetpack, (s, q) -> f[0] = s); return f[0]; }
    static int kind(LocalPlayer p) { return SuitType.like(Suit.core(p), SuitType.MK1) || Suit.core(p) == SuitType.MK26 ? WALK : Suit.canFly(p) ? NONE : p.mayFly() ? WINGS : !pack(p).isEmpty() ? JETPACK : NONE; }

    // ------------------------------------------------------------------ teclas
    private static boolean held; private static int still, low;
    /** A tecla de verdade, no teclado ou no mouse; o piloto finge apertar as do jogo. */
    static boolean real(KeyMapping k) {
        long w = Minecraft.getInstance().getWindow().getWindow(); InputConstants.Key q = k.getKey(); if (q.getValue() < 0) return false;
        return q.getType() == InputConstants.Type.MOUSE ? org.lwjgl.glfw.GLFW.glfwGetMouseButton(w, q.getValue()) == 1 : q.getType() == InputConstants.Type.KEYSYM && InputConstants.isKeyDown(w, q.getValue());
    }
    private static KeyMapping[] keys(Options o) { return new KeyMapping[]{o.keyJump, o.keyUp, o.keyShift, o.keySprint}; }
    /** O jogador quer os controles de volta. */
    static boolean touched(Options o) { for (KeyMapping k : new KeyMapping[]{o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump, o.keyShift}) if (real(k)) return true; return false; }
    static void release() { if (!held) return; held = false; still = low = 0; for (KeyMapping k : keys(Minecraft.getInstance().options)) k.setDown(real(k)); }
    /** Um tick de jetpack: empurra quando falta altura, solta para descer, e anda para a frente. Falso se ele nao tira o jogador do chao. */
    static boolean fly(Minecraft mc, LocalPlayer p, Vec3 dir, double far, boolean landing) {
        Options o = mc.options; held = true; if (still == 0 && low == 0) engine(p); double vy = p.getDeltaMovement().y, want = landing ? -.28 : Mth.clamp(dir.y * .55, -.4, .5); boolean up = p.onGround() && !landing || vy < want - .02, down = !up && want < -.08 && vy > -.06; low = down ? low + 1 : 0;
        o.keyJump.setDown(up); o.keyShift.setDown(low > 4 && !p.onGround()); // pairando, so desce agachado
        boolean go = !landing && dir.horizontalDistance() > .25 && !p.onGround() && p.getDeltaMovement().horizontalDistance() < Math.max(.12, far * .11); o.keyUp.setDown(go); o.keySprint.setDown(go && far > 24);
        still = up && vy < .02 ? still + 1 : Math.max(1, still - 2); return still < 60;
    }
    /** O Iron Jetpacks sai de fabrica com o motor desligado. */
    private static void engine(LocalPlayer p) { if (ModList.get().isLoaded("ironjetpacks")) try { Iron.start(p); } catch (LinkageError e) { ExoArmors.LOG.warn("Iron Jetpacks de versao desconhecida", e); } }
    private static final class Iron { static void start(LocalPlayer p) { ItemStack s = com.blakebr0.ironjetpacks.util.JetpackUtils.getEquippedJetpack(p); if (!s.isEmpty() && !com.blakebr0.ironjetpacks.util.JetpackUtils.isEngineOn(s)) net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.blakebr0.ironjetpacks.network.payloads.ToggleEnginePayload()); } }
    private OtherFlight() {}
}
