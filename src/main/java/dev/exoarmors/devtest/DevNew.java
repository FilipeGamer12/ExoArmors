package dev.exoarmors.devtest;

import static dev.exoarmors.devtest.DevTest.*;

import dev.exoarmors.*;
import dev.exoarmors.block.*;
import dev.exoarmors.client.screen.*;
import dev.exoarmors.data.*;
import dev.exoarmors.item.*;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.client.CameraType;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.*;

/** Provas da 0.4.0: docas privadas, escudo que quebra, modulos, fila, guia, retorno ao morrer, Ad Astra e Ponder. */
final class DevNew {
    private static final BlockPos DOCK = new BlockPos(6, -60, 4), RACK = new BlockPos(-5, -60, 6);
    private static final int I = Net.ModuleAction.INSTALL, R = Net.ModuleAction.REMOVE, T = Net.ModuleAction.TOGGLE;
    private static float a, b; private static int n, plates; private static Zombie z;
    private static void act(ServerPlayer p, int op, BlockPos pos, int slot, SuitModule m) { ModuleServer.action(p, new Net.ModuleAction(op, Optional.ofNullable(pos), slot, m)); }
    private static void give(ServerPlayer p, SuitModule m, int k) { p.getInventory().add(new ItemStack(Reg.MODULE.get(m).get(), k)); }
    private static void unlock(ServerPlayer p) { Research.of(p).unlocked.addAll(p.registryAccess().registryOrThrow(ResearchNode.KEY).keySet()); Net.syncData(p); }
    private static boolean done(ServerPlayer p, String id) { var x = p.server.getAdvancements().get(ExoArmors.id(id)); return x != null && p.getAdvancements().getOrStartProgress(x).isDone(); }
    /** Instala direto na peca vestida, sem passar pela doca. */
    private static void fit(ServerPlayer p, SuitModule m, int level) { for (int i = 0; i < 4; i++) if (m.fits(i)) { ItemStack s = p.getItemBySlot(Suit.SLOTS[i]); s.set(Reg.MODULES.get(), Modules.of(s).with(m, level)); if (m != SuitModule.BATTERY) return; } }
    private static void hit(ServerPlayer p, float d) { p.getAbilities().invulnerable = false; Suit.state(p).blowAt = -100; p.invulnerableTime = 0; p.hurt(p.damageSources().generic(), d); p.getAbilities().invulnerable = true; }
    private static void rackAt(ServerPlayer p, BlockPos q) { for (int i = 0; i < 3; i++) p.level().setBlockAndUpdate(q.above(i), Reg.RACK.get().defaultBlockState().setValue(RackBlock.PART, i)); int i = 0; for (ArmorItem.Type y : new ArmorItem.Type[]{ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS}) rack(p, q).items.setStackInSlot(i++, full(SuitType.MK1, y)); rack(p, q).energy.set(50_000); }

    static void features() {
        // ---- docas privadas
        server(5, p -> {
            unlock(p); set(p, BENCH.east(2), "air"); set(p, BENCH.east(3), "air"); p.level().removeBlock(DOCK, false); p.level().setBlockAndUpdate(DOCK, Blocks.AIR.defaultBlockState());
            ItemStack k = new ItemStack(Reg.DOCK.get()); p.setItemInHand(InteractionHand.MAIN_HAND, k); look(p, 6.5, -60, 1.5, 0, 40);
            p.gameMode.useItemOn(p, p.level(), k, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atBottomCenterOf(DOCK), Direction.UP, DOCK.below(), false));
            DockBlockEntity d = dock(p, DOCK); check("quem coloca vira dono", d != null && p.getUUID().equals(d.owner.id) && !d.owner.locked);
            store(p, DOCK, 0, SuitType.MK2); d.energy.set(900_000); d.display = true;
            var other = net.neoforged.neoforge.common.util.FakePlayerFactory.get(p.serverLevel(), new com.mojang.authlib.GameProfile(UUID.randomUUID(), "Outro"));
            other.setPos(DOCK.getX() + .5, -59, DOCK.getZ() - 1); check("publica: outro jogador usa", d.owner.allows(other));
            SuitServer.dock(p, d, new Net.DockAction(Net.DockAction.PRIVATE, 0)); check("dono tranca", d.owner.locked && !d.owner.allows(other) && d.owner.allows(p));
            SuitServer.dock(other, d, new Net.DockAction(Net.DockAction.PRIVATE, 0)); check("outro nao destranca", d.owner.locked);
            int sel = d.selected; SuitServer.dock(other, d, new Net.DockAction(Net.DockAction.SELECT, 1)); check("outro nao mexe na tela", d.selected == sel);
            var c = p.serverLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, DOCK.north(), Direction.UP);
            check("canos nao tiram da doca privada", c != null && c.extractItem(0, 1, false).isEmpty() && d.pieces(0) == 4);
            other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE)); p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
            check("outro nao quebra, nem pela borda", p.level().getBlockState(DOCK).getDestroyProgress(other, p.level(), DOCK) == 0 && p.level().getBlockState(DOCK.north()).getDestroyProgress(other, p.level(), DOCK.north()) == 0);
            check("dono quebra", p.level().getBlockState(DOCK).getDestroyProgress(p, p.level(), DOCK) > 0);
            p.level().explode(null, DOCK.getX() + .5, -58, DOCK.getZ() + .5, 5, Level.ExplosionInteraction.TNT); check("explosao nao abre a doca privada", dock(p, DOCK) != null && dock(p, DOCK).pieces(0) == 4);
            DockBlock.link(other, DOCK, false); check("outro nao vincula", Research.of(other).docks.isEmpty());
            for (BlockPos q : BlockPos.betweenClosed(-2, -61, -4, 14, -61, 12)) p.level().setBlockAndUpdate(q, Blocks.GRASS_BLOCK.defaultBlockState()); p.level().getEntitiesOfClass(ItemEntity.class, new AABB(DOCK).inflate(20)).forEach(Entity::discard);
            p.getInventory().clearContent();
            rackAt(p, RACK); rack(p, RACK).owner.set(p); rack(p, RACK).owner.locked = true;
            check("doca MK1 privada", p.level().getBlockState(RACK.above(2)).getDestroyProgress(other, p.level(), RACK.above(2)) == 0); rack(p, RACK).use(other); check("outro nao veste a MK1 alheia", rack(p, RACK).mode == 0); rack(p, RACK).owner.locked = false;
        });
        // ---- fila da bancada
        server(5, p -> {
            set(p, BENCH, "exoarmors:exo_bench"); set(p, BENCH.west(), "minecraft:chest"); bench(p).energy.set(200_000);
            var c = (ChestBlockEntity) p.level().getBlockEntity(BENCH.west());
            Object[][] raw = {{Items.IRON_INGOT, 64}, {Items.IRON_INGOT, 64}, {Items.COPPER_INGOT, 64}, {Items.REDSTONE, 64}, {Items.COAL, 32}, {Items.QUARTZ, 8}, {Items.GOLD_INGOT, 8}, {Items.GLASS, 8}, {Items.LEATHER, 16}, {Items.PISTON, 4}, {Items.BLAST_FURNACE, 2}, {Items.BUCKET, 2}};
            for (int i = 0; i < raw.length; i++) c.setItem(i, new ItemStack((Item) raw[i][0], (int) raw[i][1]));
            bench(p).suit(p, ExoArmors.id("assembly/mk1_chestplate")); check("conjunto inteiro encomendado so com materia-prima: " + bench(p).queue().size() + " pedidos", bench(p).queue().size() == 4);
            check("pecas intermediarias viraram etapas: " + bench(p).queue().stream().map(Net.Step::jobs).toList(), bench(p).queue().stream().allMatch(q -> q.jobs() > 2));
            int before = c.countItem(Items.IRON_INGOT); bench(p).craft(p, ExoArmors.id("assembly/reinforced_plate"), 5); plates = before - c.countItem(Items.IRON_INGOT);
            check("lote de 5 gastou " + plates + " ferros", plates == 15 && bench(p).queue().size() == 5);
            bench(p).cancel(p, 4); check("cancelar devolve tudo", p.getInventory().countItem(Items.IRON_INGOT) == 15 && p.getInventory().countItem(Items.COAL) == 5 && bench(p).queue().size() == 4);
            p.getInventory().clearContent(); bench(p).craft(p, ExoArmors.id("assembly/mk3_helmet"), 1); check("sem material nao entra na fila", bench(p).queue().size() == 4);
            p.openMenu(bench(p), BENCH);
        });
        at(25, () -> { if (mc.screen instanceof BenchScreen s) s.show(1, ExoArmors.id("assembly/mk1_helmet")); }); shot(15, "70_fila");
        at(1, () -> { if (mc.screen instanceof BenchScreen s) s.show(0, null); }); shot(5, "70b_arvore");
        for (int i = 0; i < 15; i++) { int k = i; at(1, () -> { if (mc.screen instanceof BenchScreen s) s.guide(k); }); shot(4, String.format("71_guia_%02d", k)); }
        server(2, p -> { p.closeContainer(); var tag = bench(p).saveWithoutMetadata(p.registryAccess()); BenchBlockEntity q = new BenchBlockEntity(BENCH, bench(p).getBlockState()); q.loadWithComponents(tag, p.registryAccess()); check("fila sobrevive a salvar e carregar", q.queue().size() == 4 && q.queue().get(0).jobs() == bench(p).queue().get(0).jobs()); bench(p).energy.set(200_000); p.server.tickRateManager().requestGameToSprint(2400); });
        server(160, p -> {
            Set<Item> got = new HashSet<>(); for (int i = 0; i < 6; i++) got.add(bench(p).items.getStackInSlot(18 + i).getItem());
            check("quatro pecas prontas: " + got, bench(p).queue().isEmpty() && Reg.SUITS.get(SuitType.MK1).values().stream().allMatch(q -> got.contains(q.get())));
        });
        // ---- modulos na doca
        server(5, p -> {
            DockBlockEntity d = dock(p, DOCK); d.owner.set(p); d.owner.locked = false; p.closeContainer(); look(p, 6.5, -60, 1.5, 0, 20);
            give(p, SuitModule.BATTERY, 6); give(p, SuitModule.AMPLIFIER, 1); give(p, SuitModule.THERMAL, 1); give(p, SuitModule.REACTIVE, 1); give(p, SuitModule.REGENERATION, 1); give(p, SuitModule.JUMP, 1); give(p, SuitModule.SHIELD_CORE, 1);
            int cap = ((ExoArmorItem) d.cur(1).getItem()).capacity();
            act(p, I, DOCK, 1, SuitModule.BATTERY); act(p, I, DOCK, 1, SuitModule.BATTERY); ItemStack s = d.cur(1);
            check("bateria nivel 2 dobra a capacidade: " + ((ExoArmorItem) s.getItem()).capacity(s), ((ExoArmorItem) s.getItem()).capacity(s) == cap * 2 && p.getInventory().countItem(Reg.MODULE.get(SuitModule.BATTERY).get()) == 4);
            act(p, I, DOCK, 1, SuitModule.JUMP); check("salto nao entra no peitoral", Modules.of(d.cur(1)).level(SuitModule.JUMP) == 0);
            act(p, I, DOCK, 1, SuitModule.SHIELD_CORE); check("capacitor exige MK3", Modules.of(d.cur(1)).level(SuitModule.SHIELD_CORE) == 0);
            act(p, I, DOCK, 1, SuitModule.AMPLIFIER); act(p, I, DOCK, 1, SuitModule.THERMAL); act(p, I, DOCK, 1, SuitModule.REACTIVE); act(p, I, DOCK, 1, SuitModule.REGENERATION);
            check("limite de 4 tipos na MK2: " + Modules.of(d.cur(1)).list(), Modules.of(d.cur(1)).levels().size() == 4 && p.getInventory().countItem(Reg.MODULE.get(SuitModule.REGENERATION).get()) == 1);
            check("conquistas de modulos", done(p, "module") && done(p, "module_full"));
            d.cur(1).set(Reg.ENERGY.get(), cap * 2); act(p, R, DOCK, 1, SuitModule.BATTERY); check("tirar bateria devolve o modulo e corta a carga", ExoArmorItem.energy(d.cur(1)) == cap * 3 / 2 && p.getInventory().countItem(Reg.MODULE.get(SuitModule.BATTERY).get()) == 5);
            act(p, T, DOCK, 1, SuitModule.THERMAL); check("desligar guarda o nivel", !Modules.of(d.cur(1)).on(SuitModule.THERMAL) && Modules.of(d.cur(1)).level(SuitModule.THERMAL) == 1);
            d.openScreen(p);
        });
        at(20, () -> { if (mc.screen instanceof DockScreen q) q.tab(2); else check("tela da doca abriu", false); }); shot(8, "72_modulos_doca"); at(1, () -> { if (mc.screen instanceof DockScreen q) q.tab(0); }); shot(5, "72b_doca_privada");
        server(2, p -> { p.closeContainer(); look(p, -4.5, -60, 3.5, 0, 0); give(p, SuitModule.MAGNET, 1); act(p, I, RACK, 3, SuitModule.MAGNET); check("ima recusado na MK1", Modules.of(rack(p, RACK).items.getStackInSlot(3)).level(SuitModule.MAGNET) == 0); give(p, SuitModule.BATTERY, 1); act(p, I, RACK, 1, SuitModule.BATTERY); check("doca MK1 tambem instala", Modules.of(rack(p, RACK).items.getStackInSlot(1)).level(SuitModule.BATTERY) == 1); net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new Net.OpenModules(RACK)); });
        shot(12, "73_modulos_rack"); at(1, () -> mc.setScreen(null));
    }
    /** Efeitos dos modulos, escudo e morte: roda em paralelo com a parte acima. */
    static void combat() {
        server(5, p -> { unlock(p); set(p, BENCH.east(2), "air"); store(p, DOCK, 0, SuitType.MK2); dock(p, DOCK).energy.set(900_000); });
        // ---- efeitos
        server(2, p -> {
            p.getInventory().clearContent(); wear(p, SuitType.MK2); look(p, .5, -60, -6.5, 180, 0);
            float dig0; p.setOnGround(false); dig0 = p.getDigSpeed(Blocks.STONE.defaultBlockState(), BENCH); fit(p, SuitModule.GYRO, 1); float dig1 = p.getDigSpeed(Blocks.STONE.defaultBlockState(), BENCH); p.setOnGround(true);
            check("giro compensa o ar: " + dig0 + " -> " + dig1, Math.abs(dig1 / dig0 - 5) < .01);
            fit(p, SuitModule.JUMP, 3); fit(p, SuitModule.MAGNET, 3); fit(p, SuitModule.FILTER, 1); fit(p, SuitModule.NUTRITION, 1); fit(p, SuitModule.REGENERATION, 2); fit(p, SuitModule.THERMAL, 1); fit(p, SuitModule.REACTIVE, 3); fit(p, SuitModule.SOLAR, 3);
            p.getAbilities().invulnerable = false; p.addEffect(new MobEffectInstance(MobEffects.POISON, 600)); p.getFoodData().setFoodLevel(10); p.setHealth(8);
            ItemEntity i = new ItemEntity(p.level(), 8.5, -60, -6.5, new ItemStack(Items.EMERALD)); i.setNoPickUpDelay(); p.level().addFreshEntity(i);
            check("lava nao fere", !p.hurt(p.damageSources().lava(), 4)); check("dano comum fere", p.hurt(p.damageSources().generic(), 1)); p.setHealth(8);
            z = new Zombie(p.level()); z.setPos(.5, -60, -8.2); z.setNoAi(true); z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)); p.level().addFreshEntity(z); a = z.getHealth(); p.invulnerableTime = 0; p.hurt(p.damageSources().mobAttack(z), 2); check("reativa devolve: " + a + " -> " + z.getHealth(), a - z.getHealth() > 5); z.discard(); p.setHealth(8);
            for (EquipmentSlot e : Suit.SLOTS) p.getItemBySlot(e).set(Reg.ENERGY.get(), 60_000);
        });
        server(130, p -> {
            check("ima trouxe o item", p.getInventory().countItem(Items.EMERALD) == 1); check("filtro tirou o veneno", !p.hasEffect(MobEffects.POISON)); check("nutricao: fome " + p.getFoodData().getFoodLevel(), p.getFoodData().getFoodLevel() > 14); check("nanomedico: vida " + p.getHealth(), p.getHealth() >= 11);
            check("salto: " + p.getAttributeValue(Attributes.JUMP_STRENGTH), Math.abs(p.getAttributeValue(Attributes.JUMP_STRENGTH) - .72) < .01); a = Suit.energy(p);
            for (EquipmentSlot e : Suit.SLOTS) { ItemStack s = p.getItemBySlot(e); s.set(Reg.MODULES.get(), Modules.NONE); s.set(Reg.ENERGY.get(), 0); } fit(p, SuitModule.SOLAR, 3); p.getAbilities().invulnerable = true;
        });
        at(1, () -> { b = (float) mc.player.getY(); });
        server(60, p -> check("solar tira a armadura do zero: " + Suit.energy(p) + " FE", Suit.energy(p) >= 9_600));
        server(1, p -> { wear(p, SuitType.MK2); fit(p, SuitModule.JUMP, 3); }); at(8, () -> mc.options.keyJump.setDown(true)); at(3, () -> mc.options.keyJump.setDown(false)); at(7, () -> check("pulo alto: " + (mc.player.getY() - b), mc.player.getY() - b > 2.4));
        server(20, p -> { fit(p, SuitModule.BATTERY, 2); fit(p, SuitModule.THERMAL, 1); fit(p, SuitModule.AMPLIFIER, 3); }); at(10, () -> menuKey()); shot(10, "74_radial"); at(1, () -> mc.setScreen(new ModuleScreen(null))); shot(8, "74b_modulos_vestida"); at(1, () -> mc.setScreen(null));
        server(1, p -> { act(p, T, null, 1, SuitModule.AMPLIFIER); check("desligar vestido", !Modules.of(p.getItemBySlot(EquipmentSlot.CHEST)).on(SuitModule.AMPLIFIER)); act(p, R, null, 1, SuitModule.AMPLIFIER); check("vestido nao retira", Modules.of(p.getItemBySlot(EquipmentSlot.CHEST)).level(SuitModule.AMPLIFIER) == 3); });
        // ---- escudo
        server(5, p -> { p.setHealth(20); wear(p, SuitType.MK3); look(p, .5, -60, -6.5, 180, 0); SuitServer.input(p, Net.Key.SHIELD, true); });
        at(1, () -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        server(20, p -> { hit(p, 12); check("12 de dano: escudo segura", p.getHealth() == 20 && Suit.state(p).has(SuitState.SHIELD)); });
        at(3, () -> mc.options.setCameraType(CameraType.FIRST_PERSON)); shot(3, "75_escudo_hud"); at(1, () -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        server(70, p -> { hit(p, 12); check("fora da janela a conta zera", p.getHealth() == 20 && Suit.state(p).has(SuitState.SHIELD)); });
        server(20, p -> { hit(p, 8); check("exatamente 20 ainda segura", p.getHealth() == 20 && Suit.state(p).has(SuitState.SHIELD)); hit(p, 5); check("acima de 20 quebra; passou so o excesso: " + (20 - p.getHealth()), Suit.state(p).has(SuitState.BROKEN) && !Suit.state(p).has(SuitState.SHIELD) && p.getHealth() < 20 && p.getHealth() >= 15); n = p.tickCount;
            SuitServer.input(p, Net.Key.SHIELD, true); check("quebrado nao liga na tecla", !Suit.state(p).has(SuitState.SHIELD)); check("conquista do escudo", done(p, "shield_break")); });
        for (int i = 0; i < 4; i++) shot(i == 0 ? 3 : 3, "76_quebra_" + i);
        at(5, () -> mc.options.setCameraType(CameraType.FIRST_PERSON)); shot(5, "76b_hud_quebrado");
        server(2, p -> { p.setHealth(20); hit(p, 6); check("sem escudo o dano entra", p.getHealth() < 20); p.setHealth(20); });
        server(240, p -> check("ainda quebrado aos " + (p.tickCount - n) / 20f + " s", Suit.state(p).has(SuitState.BROKEN)));
        server(50, p -> { check("voltou sozinho apos 15 s", !Suit.state(p).has(SuitState.BROKEN) && Suit.state(p).has(SuitState.SHIELD)); fit(p, SuitModule.SHIELD_CORE, 2); hit(p, 35); check("capacitor nivel 2 leva o limite a 40", p.getHealth() == 20 && Suit.state(p).has(SuitState.SHIELD)); hit(p, 10); check("e quebra acima disso", Suit.state(p).has(SuitState.BROKEN)); });
        // ---- morte
        server(5, p -> { Research.of(p).docks.clear(); store(p, DOCK, 0, SuitType.MK2); DockBlock.link(p, DOCK, false); wear(p, SuitType.MK3); fit(p, SuitModule.BATTERY, 1); p.getInventory().add(new ItemStack(Items.DIRT, 5)); p.getAbilities().invulnerable = false; p.hurt(p.damageSources().genericKill(), 1000); check("morreu", p.isDeadOrDying()); });
        shot(12, "77_morte"); at(60, () -> { mc.player.respawn(); mc.setScreen(null); });
        server(60, p -> { DockBlockEntity d = dock(p, DOCK); int k = 0; for (int i = 0; i < 4; i++) if (Suit.type(d.get(1, i)) == SuitType.MK3) k++; check("MK3 voltou para a vaga livre: " + k + " pecas, com modulos", k == 4 && Modules.of(d.get(1, 1)).level(SuitModule.BATTERY) == 1 && d.pieces(0) == 4);
            check("o resto caiu normalmente", !p.level().getEntitiesOfClass(ItemEntity.class, new AABB(new BlockPos(0, -60, -6)).inflate(12), q -> q.getItem().is(Items.DIRT)).isEmpty() && p.level().getEntitiesOfClass(ItemEntity.class, new AABB(new BlockPos(0, -60, -6)).inflate(30), q -> q.getItem().getItem() instanceof ExoArmorItem).isEmpty()); check("conquista do retorno", done(p, "homecoming")); });
    }
    private static void menuKey() { net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(org.lwjgl.glfw.GLFW.GLFW_KEY_V)); }

    // ------------------------------------------------------------------ Ad Astra
    private static ServerLevel world(ServerPlayer p, String id) { return p.server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("ad_astra:" + id))); }
    private static void go(ServerPlayer p, String id) { ServerLevel l = world(p, id); for (BlockPos q : BlockPos.betweenClosed(-4, 199, -4, 4, 199, 4)) l.setBlockAndUpdate(q, Blocks.SMOOTH_STONE.defaultBlockState()); p.teleportTo(l, .5, 200, .5, 180, 0); p.setHealth(20); p.getAbilities().invulnerable = false; p.getAbilities().flying = false; p.onUpdateAbilities(); p.setAirSupply(300); p.clearFire(); }
    static void space() {
        server(5, p -> { unlock(p); check("receita do estabilizador com Ad Astra", p.server.getRecipeManager().byKey(ExoArmors.id("assembly/module_gravity")).isPresent()); wear(p, SuitType.MK2); go(p, "moon"); });
        at(60, () -> b = (float) mc.player.getY());
        server(60, p -> { check("na Lua sem modulos a MK2 nao protege: vida " + p.getHealth(), p.getHealth() < 20); wear(p, SuitType.MK2); p.setHealth(20); fit(p, SuitModule.LIFE_SUPPORT, 1); fit(p, SuitModule.THERMAL, 1); a = Suit.energy(p); });
        at(20, () -> mc.options.keyJump.setDown(true)); at(3, () -> mc.options.keyJump.setDown(false)); at(8, () -> { b = (float) (mc.player.getY() - 200); }); shot(1, "80_lua");
        server(110, p -> { check("na Lua com suporte e regulador: vida " + p.getHealth(), p.getHealth() == 20); check("os modulos gastam energia: " + (a - Suit.energy(p)), Suit.energy(p) < a); check("ar cheio", p.getAirSupply() == p.getMaxAirSupply()); check("conquista do espaco", done(p, "space")); fit(p, SuitModule.GRAVITY, 1); });
        at(20, () -> mc.options.keyJump.setDown(true)); at(3, () -> mc.options.keyJump.setDown(false)); at(20, () -> check("gravidade: pulo na Lua " + b + " alto; com estabilizador ja pousou em " + (mc.player.getY() - 200), b > 1.3 && mc.player.getY() - 200 < .1));
        server(5, p -> { wear(p, SuitType.MK1); p.setHealth(20); fit(p, SuitModule.LIFE_SUPPORT, 1); }); server(80, p -> check("a MK1 nao veda o vacuo: vida " + p.getHealth(), p.getHealth() < 20));
        server(2, p -> { wear(p, SuitType.MK3); fit(p, SuitModule.LIFE_SUPPORT, 1); fit(p, SuitModule.THERMAL, 1); fit(p, SuitModule.SOLAR, 3); for (EquipmentSlot e : Suit.SLOTS) p.getItemBySlot(e).set(Reg.ENERGY.get(), 100_000); go(p, "moon_orbit"); a = Suit.energy(p); });
        server(60, p -> { check("solar no espaco rende mais: " + (Suit.energy(p) - a) + " FE", Suit.energy(p) - a > 20_000); b = (float) p.getY(); fit(p, SuitModule.GRAVITY, 1); p.teleportTo(p.serverLevel(), .5, 206, .5, 180, 0); });
        server(40, p -> check("estabilizador faz cair na orbita: y " + p.getY(), p.getY() < 202)); shot(2, "81_orbita");
        server(2, p -> { wear(p, SuitType.MK3); fit(p, SuitModule.LIFE_SUPPORT, 1); fit(p, SuitModule.THERMAL, 1); go(p, "venus"); });
        server(110, p -> { check("Venus: calor extremo segurado, vida " + p.getHealth(), p.getHealth() == 20 || world(p, "venus").isRaining()); fit(p, SuitModule.FILTER, 1); p.setHealth(20);
            var ev = earth.terrarium.adastra.api.events.AdAstraEvents.AcidRainTickEvent.fire(p.serverLevel(), p); check("filtro barra a chuva acida", !ev); for (EquipmentSlot e : Suit.SLOTS) p.getItemBySlot(e).set(Reg.ENERGY.get(), 0); check("sem energia nada protege", earth.terrarium.adastra.api.events.AdAstraEvents.AcidRainTickEvent.fire(p.serverLevel(), p) && earth.terrarium.adastra.api.events.AdAstraEvents.OxygenTickEvent.fire(p.serverLevel(), p)); });
        shot(2, "82_venus"); server(1, p -> { p.getAbilities().invulnerable = true; p.teleportTo(p.server.overworld(), .5, -60, 3.5, 0, 0); });
    }

    // ------------------------------------------------------------------ Ponder
    /** As cenas se dividem em duas partes que rodam ao mesmo tempo. */
    static void ponder(int from, int to) {
        at(5, () -> check("ponder carregado", net.neoforged.fml.ModList.get().isLoaded("ponder")));
        String[][] all = {{"exo_bench", "0"}, {"steam_generator", "0"}, {"suit_rack", "0"}, {"dock_kit", "0"}, {"dock_bay", "0"}, {"net_coupler", "0"}, {"nano_kit", "0"}, {"nano_core", "1"}, {"fab_station", "0"}, {"jervis_server", "0"}, {"range_booster", "0"}, {"facade", "0"}, {"suitcase", "0"}}; int[] len = {12, 10, 12, 6, 17, 9, 17, 14, 15, 14, 12, 12, 13};
        for (int i = from; i < to; i++) {
            String id = all[i][0]; int nth = Integer.parseInt(all[i][1]); at(5, () -> Scenes.open(id)); if (nth > 0) at(5, () -> Scenes.next(nth)); for (int k = 0; k < len[i]; k++) shot(45, "9" + i + "_" + id + String.format("_%02d", k));
            at(1, () -> Scenes.verify(id));
        }
        at(1, () -> mc.setScreen(null)); if (from > 0) return;
        at(5, () -> Scenes.jei(new ItemStack(Reg.DOCK.get()))); shot(10, "97_jei_doca"); at(1, () -> Scenes.jei(new ItemStack(Reg.COUPLER.get()))); shot(10, "98_jei_acoplador"); at(1, () -> mc.setScreen(null));
    }
    private static final class Scenes {
        static void open(String id) { mc.setScreen(net.createmod.ponder.foundation.ui.PonderUI.of(ExoArmors.id(id))); }
        /** Vai para a enesima cena do item, como o botao de avancar. */
        static void next(int n) { try { for (int i = 0; i < n; i++) { var m = net.createmod.ponder.foundation.ui.PonderUI.class.getDeclaredMethod("scroll", boolean.class); m.setAccessible(true); m.invoke(mc.screen, true); } var u = (net.createmod.ponder.foundation.ui.PonderUI) mc.screen; check("abriu a cena " + u.getActiveScene().getId(), u.getActiveScene().getId().getPath().equals("editor")); } catch (ReflectiveOperationException x) { check("avancar cena " + x, false); } }
        static void verify(String id) { boolean ok = mc.screen instanceof net.createmod.ponder.foundation.ui.PonderUI u && u.getActiveScene() != null; check("cena de " + id + (ok ? ": " + ((net.createmod.ponder.foundation.ui.PonderUI) mc.screen).getActiveScene().getTitle() + ", tempo " + ((net.createmod.ponder.foundation.ui.PonderUI) mc.screen).getActiveScene().getCurrentTime() + "/" + ((net.createmod.ponder.foundation.ui.PonderUI) mc.screen).getActiveScene().getTotalTime() : ""), ok); }
        static void jei(ItemStack s) { var r = Jei.runtime; if (r == null) { check("JEI pronto", false); return; } r.getRecipesGui().show(r.getJeiHelpers().getFocusFactory().createFocus(mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT, mezz.jei.api.constants.VanillaTypes.ITEM_STACK, s)); }
    }
    @mezz.jei.api.JeiPlugin public static final class Jei implements mezz.jei.api.IModPlugin {
        static mezz.jei.api.runtime.IJeiRuntime runtime;
        @Override public ResourceLocation getPluginUid() { return ExoArmors.id("devtest"); }
        @Override public void onRuntimeAvailable(mezz.jei.api.runtime.IJeiRuntime r) { runtime = r; }
    }
}
