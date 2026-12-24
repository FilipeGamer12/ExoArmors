package dev.exoarmors;

import dev.exoarmors.block.*;
import dev.exoarmors.compat.*;
import dev.exoarmors.data.*;
import dev.exoarmors.item.*;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.*;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.items.*;

/** Instalacao e efeitos dos modulos, no servidor. */
@EventBusSubscriber(modid = ExoArmors.ID)
public final class ModuleServer {
    private static final ResourceLocation SPRINT = ExoArmors.id("module_sprint"), GYRO = ExoArmors.id("module_gyro"), HYDRO = ExoArmors.id("module_hydro"), JUMP = ExoArmors.id("module_jump");
    private static int cost(SuitModule m) { return ExoConfig.get(m.config().cost); }
    private static int level(Player p, SuitModule m) { return Modules.active(p, m); }

    // ------------------------------------------------------------------ instalacao
    public static void action(ServerPlayer p, Net.ModuleAction a) {
        if (a.action() != Net.ModuleAction.PRIVATE && (a.slot() < 0 || a.slot() > 3 || a.module() == null)) return;
        SuitModule m = a.module();
        if (a.pos().isEmpty()) { // vestida: so liga e desliga
            ItemStack s = p.getItemBySlot(Suit.SLOTS[a.slot()]);
            if (a.action() == Net.ModuleAction.TOGGLE && Suit.type(s) != null) set(s, Modules.of(s).toggled(m));
            return;
        }
        BlockPos pos = a.pos().get();
        if (p.distanceToSqr(pos.getCenter()) > 100 || !p.level().isLoaded(pos)) return;
        Target d = at(p, pos);
        if (d == null || !d.owner.check(p)) return;
        if (a.action() == Net.ModuleAction.PRIVATE) { if (d.owner.toggle(p)) d.sync.run(); return; }
        if (d.busy) { tell(p, "busy"); return; }
        ItemStack s = d.items.getStackInSlot(d.first + a.slot()).copy(); if (Suit.type(s) == null) return;
        Modules k = Modules.of(s);
        switch (a.action()) {
            case Net.ModuleAction.INSTALL -> {
                String no = Modules.refusal(s, a.slot(), m); if (no != null) { tell(p, no); return; }
                int i = p.getInventory().findSlotMatchingItem(new ItemStack(Reg.MODULE.get(m).get()));
                if (i >= 0) p.getInventory().getItem(i).shrink(1); else if (!p.isCreative()) return;
                set(s, k.with(m, k.level(m) + 1)); Awards.give(p, "module");
                if (Modules.of(s).used() >= Modules.room(Suit.type(s))) Awards.give(p, "module_full");
                p.level().playSound(null, pos, Reg.LOCK.get(), SoundSource.BLOCKS, .8f, 1.3f);
            }
            case Net.ModuleAction.REMOVE -> {
                if (k.level(m) == 0) return;
                set(s, k.with(m, k.level(m) - 1)); p.getInventory().placeItemBackInInventory(new ItemStack(Reg.MODULE.get(m).get()));
                p.level().playSound(null, pos, SuitType.like(Suit.type(s), SuitType.MK1) ? Reg.LOCK.get() : Reg.SERVO_SOUND.get(), SoundSource.BLOCKS, .6f, 1.4f);
            }
            case Net.ModuleAction.TOGGLE -> set(s, k.toggled(m));
            default -> { return; }
        }
        d.items.setStackInSlot(d.first + a.slot(), s);
    }
    // ------------------------------------------------------------------ quem entra na doca
    public static void access(ServerPlayer p, Net.Access a) {
        if (p.distanceToSqr(a.pos().getCenter()) > 100 || !p.level().isLoaded(a.pos())) return;
        Target d = at(p, a.pos()); if (d == null) return;
        if (a.action() == Net.Access.PRIVATE) { if (d.owner.toggle(p)) { d.owner.refresh(); d.sync.run(); } return; }
        if (!d.owner.manage(p)) return;
        switch (a.action()) {
            case Net.Access.TEAM -> { if (!FtbTeams.LOADED) return; d.owner.team = (d.owner.team + 1) % 3; d.owner.refresh(); }
            case Net.Access.REMOVE -> { try { d.owner.trusted.remove(UUID.fromString(a.who())); } catch (IllegalArgumentException e) { return; } }
            case Net.Access.ADD -> {
                String n = a.who().trim(); if (!n.matches("[A-Za-z0-9_.]{1,24}")) { tell(p, "unknown_player"); return; }
                ServerPlayer on = p.server.getPlayerList().getPlayerByName(n);
                if (on != null) { trust(p, a.pos(), on.getGameProfile()); return; }
                var cache = p.server.getProfileCache(); if (cache == null) { tell(p, "unknown_player"); return; }
                cache.getAsync(n).thenAcceptAsync(g -> g.ifPresentOrElse(q -> trust(p, a.pos(), q), () -> tell(p, "unknown_player")), p.server); // jogador fora do servidor: mesma busca do /whitelist
                return;
            }
            default -> { return; }
        }
        d.sync.run();
    }
    private static void trust(ServerPlayer p, BlockPos pos, com.mojang.authlib.GameProfile g) {
        Target d = p.level().isLoaded(pos) ? at(p, pos) : null; if (d == null || !d.owner.manage(p) || g.getId().equals(d.owner.id)) return;
        if (d.owner.trusted.size() >= Owner.LIMIT) { tell(p, "trust_full"); return; }
        d.owner.trusted.put(g.getId(), g.getName()); d.sync.run();
        p.displayClientMessage(Component.translatable("message.exoarmors.trusted", g.getName()).withColor(0x46D6C4), true);
    }
    /** As duas docas vistas do mesmo jeito. */
    private record Target(Owner owner, IItemHandlerModifiable items, int first, boolean busy, Runnable sync) {}
    private static Target at(ServerPlayer p, BlockPos pos) {
        return switch (p.level().getBlockEntity(pos)) {
            case DockBlockEntity d -> new Target(d.owner, d.items, d.selected * 4, d.mode != 0 || d.crate, d::sync);
            case RackBlockEntity r -> new Target(r.owner, r.items, 0, r.mode != 0, r::sync);
            case dev.exoarmors.block.ServerBlockEntity s -> new Target(s.owner, new ItemStackHandler(4), 0, true, s::sync);
            case null, default -> null;
        };
    }
    private static void set(ItemStack s, Modules m) {
        if (m.levels().isEmpty()) s.remove(Reg.MODULES.get()); else s.set(Reg.MODULES.get(), m);
        int max = ((ExoArmorItem) s.getItem()).capacity(s); if (ExoArmorItem.energy(s) > max) s.set(Reg.ENERGY.get(), max); // tirou uma bateria
    }
    private static void tell(ServerPlayer p, String why) { p.displayClientMessage(Component.translatable("message.exoarmors.fail." + why).withColor(0xFF6B5A), true); }

    // ------------------------------------------------------------------ efeitos continuos
    static void tick(ServerPlayer p, SuitType core, boolean live) {
        boolean any = Suit.wearing(p);
        int sprint = any && p.isSprinting() && !p.getAbilities().flying ? level(p, SuitModule.SPRINT) : 0, hydro = any && p.isInWater() ? level(p, SuitModule.HYDRO) : 0;
        if (sprint > 0 && !Suit.use(p, cost(SuitModule.SPRINT) * sprint)) sprint = 0;
        if (hydro > 0 && !Suit.use(p, cost(SuitModule.HYDRO))) hydro = 0;
        SuitServer.modifier(p, Attributes.MOVEMENT_SPEED, SPRINT, SuitModule.SPRINT.force(sprint), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        SuitServer.modifier(p, Attributes.WATER_MOVEMENT_EFFICIENCY, HYDRO, SuitModule.HYDRO.force(hydro), AttributeModifier.Operation.ADD_VALUE);
        SuitServer.modifier(p, Attributes.KNOCKBACK_RESISTANCE, GYRO, any ? SuitModule.GYRO.force(level(p, SuitModule.GYRO)) : 0, AttributeModifier.Operation.ADD_VALUE);
        SuitServer.modifier(p, Attributes.JUMP_STRENGTH, JUMP, any ? SuitModule.JUMP.force(level(p, SuitModule.JUMP)) : 0, AttributeModifier.Operation.ADD_VALUE);
        for (SuitModule m : SuitModule.values()) if (m.addon()) { // de addons: atributos e efeito continuo
            int n = any && m.available() ? level(p, m) : 0; for (var q : m.attributes) SuitServer.modifier(p, q.attribute(), m.key.withPrefix("module/"), m.force(n) * q.scale(), q.operation());
            if (n > 0 && m.ticker != null) m.ticker.tick(p, m, n);
        }
        if (!any) return;
        if (SuitType.like(Suit.at(p, EquipmentSlot.HEAD), SuitType.MK1) && p.isUnderWater() && level(p, SuitModule.LIFE_SUPPORT) > 0 && Suit.use(p, cost(SuitModule.LIFE_SUPPORT))) p.setAirSupply(p.getMaxAirSupply());
        if (p.isOnFire() && level(p, SuitModule.THERMAL) > 0 && Suit.use(p, cost(SuitModule.THERMAL))) p.clearFire();
        if (level(p, SuitModule.MAGNET) > 0) magnet(p);
        if (p.tickCount % 20 != 0) return;
        solar(p); AdAstra.tick(p);
        if (level(p, SuitModule.NUTRITION) > 0) { // enche a barra inteira e depois mantem a saciedade, que e o que cura
            var f = p.getFoodData(); for (int i = 0; i < 2 && f.needsFood() && Suit.use(p, cost(SuitModule.NUTRITION)); i++) f.eat(1, .5f);
            if (!f.needsFood() && f.getSaturationLevel() < 6 && Suit.use(p, cost(SuitModule.NUTRITION))) f.setSaturation(Math.min(20, f.getSaturationLevel() + 2));
        }
        if (level(p, SuitModule.FILTER) > 0) for (MobEffectInstance e : List.copyOf(p.getActiveEffects()))
            if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL && e.getCures().contains(EffectCures.MILK) && Suit.use(p, cost(SuitModule.FILTER))) p.removeEffect(e.getEffect()); // o que o leite nao cura e regra de algum mod
        int heal = level(p, SuitModule.REGENERATION);
        if (heal > 0 && p.tickCount % 60 == 0 && p.getHealth() < p.getMaxHealth() && Suit.use(p, cost(SuitModule.REGENERATION) * heal)) p.heal((float) SuitModule.REGENERATION.force(heal));
    }
    private static void magnet(ServerPlayer p) {
        double r = SuitModule.MAGNET.force(level(p, SuitModule.MAGNET)); Vec3 to = p.position().add(0, .6, 0);
        for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(r), e -> e instanceof ItemEntity i && !i.hasPickUpDelay() && !i.getPersistentData().getBoolean("PreventRemoteMovement") || e instanceof ExperienceOrb)) {
            Vec3 d = to.subtract(e.position()); if (d.length() < 1 || p.tickCount % 5 == 0 && !Suit.use(p, cost(SuitModule.MAGNET))) continue;
            e.setDeltaMovement(d.normalize().scale(Math.min(.55, .2 + d.length() * .05)).add(0, .03, 0)); e.hasImpulse = true;
        }
    }
    /** Carrega ao sol; no espaco segue a potencia solar do planeta. */
    private static void solar(ServerPlayer p) {
        if (Modules.of(p.getItemBySlot(EquipmentSlot.CHEST)).powered()) return; // com reator ligado o painel nao trabalha
        int n = level(p, SuitModule.SOLAR); if (n == 0 && Suit.energy(p) > 0) return;
        ItemStack h = p.getItemBySlot(EquipmentSlot.HEAD); // sem carga nenhuma o painel ainda funciona: e ele que tira a armadura do zero
        if (n == 0) { if (Suit.type(h) == null || !Modules.of(h).on(SuitModule.SOLAR) || !ExoConfig.get(SuitModule.SOLAR.config().enabled)) return; n = Modules.of(h).level(SuitModule.SOLAR); }
        if (!p.level().canSeeSky(BlockPos.containing(p.getEyePosition()))) return;
        double sun = AdAstra.sun(p.serverLevel()); if (sun < 0) sun = p.level().dimensionType().hasSkyLight() && p.level().isDay() ? p.level().isRaining() ? .3 : 1 : 0;
        int left = (int) (20 * SuitModule.SOLAR.force(n) * Suit.type(h).tier * sun);
        for (EquipmentSlot s : Suit.SLOTS) if (p.getItemBySlot(s).getItem() instanceof ExoArmorItem a) {
            ItemStack st = p.getItemBySlot(s); int k = Math.min(left, a.capacity(st) - ExoArmorItem.energy(st));
            if (k > 0) { st.set(Reg.ENERGY.get(), ExoArmorItem.energy(st) + k); left -= k; }
        }
    }

    // ------------------------------------------------------------------ combate e movimento
    static float amplify(Player p, float dmg) { return (float) (dmg * (1 + SuitModule.AMPLIFIER.force(level(p, SuitModule.AMPLIFIER)))); }
    /** Dissipador: fogo, lava e congelamento nao passam. */
    static boolean shrug(ServerPlayer p, DamageSource s, float amount) {
        if (!s.is(DamageTypeTags.IS_FIRE) && !s.is(DamageTypeTags.IS_FREEZING) || level(p, SuitModule.THERMAL) == 0) return false;
        return Suit.use(p, cost(SuitModule.THERMAL));
    }
    /** Carga reativa: quem bate de perto leva o troco. */
    static void react(ServerPlayer p, DamageSource s) {
        int n = level(p, SuitModule.REACTIVE);
        if (n == 0 || !(s.getDirectEntity() instanceof LivingEntity e) || e == p || s.is(net.minecraft.world.damagesource.DamageTypes.THORNS) || !Suit.use(p, cost(SuitModule.REACTIVE))) return;
        Vec3 d = e.position().subtract(p.position()).multiply(1, 0, 1).normalize();
        e.hurt(p.damageSources().thorns(p), (float) SuitModule.REACTIVE.force(n)); e.push(d.x * .8, .3, d.z * .8); e.hurtMarked = true;
        p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, e.getX(), e.getY(.6), e.getZ(), 10, .2, .3, .2, .3);
    }
    @SubscribeEvent static void jump(LivingEvent.LivingJumpEvent e) { if (e.getEntity() instanceof ServerPlayer p) { int n = level(p, SuitModule.JUMP); if (n > 0) Suit.use(p, cost(SuitModule.JUMP) * n); } }
    /** Giroestabilizador: voar ou estar na agua nao atrasa a mineracao. Vale nos dois lados. */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH) static void speed(PlayerEvent.BreakSpeed e) {
        Player p = e.getEntity(); if (p.onGround() && !p.isEyeInFluid(net.minecraft.tags.FluidTags.WATER) || level(p, SuitModule.GYRO) == 0) return;
        float v = e.getNewSpeed(); if (!p.onGround()) v *= 5;
        if (p.isEyeInFluid(net.minecraft.tags.FluidTags.WATER)) v /= (float) Math.max(.05, p.getAttributeValue(Attributes.SUBMERGED_MINING_SPEED));
        e.setNewSpeed(v);
    }
    private ModuleServer() {}
}
