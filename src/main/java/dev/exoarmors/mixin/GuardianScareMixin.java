package dev.exoarmors.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.exoarmors.Deep;
import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Quem veste a DeepSea nao leva a fadiga do guardiao anciao, nem o susto na tela. */
@Mixin(MobEffectUtil.class)
public abstract class GuardianScareMixin {
    @ModifyReturnValue(method = "addEffectToPlayersAround", at = @At("RETURN"))
    private static List<ServerPlayer> exoarmors$calm(List<ServerPlayer> l, ServerLevel w, Entity source, Vec3 at, double r, MobEffectInstance e, int n) { if (!(source instanceof ElderGuardian)) return l; List<ServerPlayer> k = new ArrayList<>(l); k.removeIf(Deep::worn); return k; }
}
