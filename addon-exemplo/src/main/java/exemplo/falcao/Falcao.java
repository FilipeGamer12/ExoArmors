package exemplo.falcao;

import dev.exoarmors.*;
import dev.exoarmors.api.ExoAddon;
import dev.exoarmors.data.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredItem;

@Mod("exofalcao")
public class Falcao {
    public static DeferredItem<Item> LIGA;
    public static SuitType FALCAO;
    public static SuitModule ALCANCE, REPARO;

    public Falcao(IEventBus bus, ModContainer container) {
        ExoAddon exo = ExoAddon.create(container, bus);
        // Item: textura em assets/exofalcao/textures/item, receita em data/exofalcao/recipe/assembly
        LIGA = exo.item("aero_alloy");
        // Armadura: herda voo, HUD e animacoes da MK2; so o que muda aparece aqui
        FALCAO = exo.suit("falcon", SuitType.MK2, s -> s.color(0xFFB338)
                .paint(new Paint(0x3A4048, 0xD9772B, 0xFFC94A)).repair(() -> LIGA.get())
                .stats(v -> { v.flightSpeed = 1.75; v.capacity = 650_000; v.primaryDamage = 6; v.primaryCooldown = 6; v.secondaryDamage = 10; v.secondaryCost = 9_000; v.secondaryCooldown = 100; })
                .secondary(Falcao::rajada));
        // Upgrades: um so com atributo, outro com efeito a cada tick
        ALCANCE = exo.module("reach", m -> m.slots(SuitModule.CHESTPLATE).tier(1).max(3).power(1).color(0xFFB338).attribute(Attributes.BLOCK_INTERACTION_RANGE, AttributeModifier.Operation.ADD_VALUE));
        REPARO = exo.module("self_repair", m -> m.slots(SuitModule.CHESTPLATE).tier(2).max(2).cost(400).power(1).color(0x7CE0A0).tick(Falcao::reparar));
        exo.register();
    }

    /** Especial: empurra tudo que estiver na frente. A energia e a espera ja foram cobradas pelo ExoArmors. */
    private static void rajada(ServerPlayer p, SuitType suit) {
        ServerLevel l = p.serverLevel(); Vec3 look = p.getLookAngle(), eye = p.getEyePosition();
        for (int i = 4; i < 13; i += 2) { Vec3 v = eye.add(look.scale(i)); l.sendParticles(ParticleTypes.SMALL_GUST, v.x, v.y, v.z, 4, i * .08, i * .08, i * .08, 0); }
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(12), e -> e instanceof Enemy && e.isAlive())) {
            Vec3 d = e.getBoundingBox().getCenter().subtract(eye); if (d.length() > 12 || d.normalize().dot(look) < .7) continue;
            e.hurt(l.damageSources().playerAttack(p), suit.config().secondaryDamage.get().floatValue()); e.push(look.x * 1.8, .45, look.z * 1.8); e.hurtMarked = true;
        }
        l.playSound(null, p.blockPosition(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1, .8f);
    }
    /** A cada 2 segundos recupera um pouco da peca mais gasta. */
    private static void reparar(ServerPlayer p, SuitModule m, int level) {
        if (p.tickCount % 40 != 0) return; ItemStack worst = ItemStack.EMPTY;
        for (EquipmentSlot s : Suit.SLOTS) { ItemStack i = p.getItemBySlot(s); if (Suit.type(i) != null && i.getDamageValue() > worst.getDamageValue()) worst = i; }
        if (!worst.isEmpty() && m.pay(p)) worst.setDamageValue(Math.max(0, worst.getDamageValue() - (int) m.force(level)));
    }
}
