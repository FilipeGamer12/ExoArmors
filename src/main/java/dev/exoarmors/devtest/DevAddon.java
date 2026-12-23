package dev.exoarmors.devtest;

import static dev.exoarmors.devtest.DevTest.*;

import dev.exoarmors.*;
import dev.exoarmors.client.*;
import dev.exoarmors.client.screen.*;
import dev.exoarmors.data.*;
import dev.exoarmors.net.Net;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;

/** O addon de exemplo, em jar separado, dentro do jogo. */
final class DevAddon {
    private static SuitType F; private static SuitModule REACH, FIX; private static double d0;
    private static net.minecraft.nbt.Tag parse(String s) { try { return net.minecraft.nbt.TagParser.parseTag(s); } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) { throw new IllegalStateException(e); } }
    static void run() {
        server(5, p -> {
            F = SuitType.of(ResourceLocation.parse("exofalcao:falcon")); REACH = SuitModule.of("exofalcao:reach"); FIX = SuitModule.of("exofalcao:self_repair");
            check("armadura e modulos do addon registrados", F != null && F.base == SuitType.MK2 && REACH != null && FIX != null && SuitType.values().size() == 4 && SuitModule.values().size() == 18);
            check("configuracao propria: voo " + F.config().flightSpeed.get() + ", " + F.config().capacity.get() + " FE", F.config().flightSpeed.get() == 1.75 && F.config().capacity.get() == 650_000 && F.config().chargeRate.get() == 4000); check("arquivo de configuracao", java.nio.file.Files.exists(net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get().resolve("exofalcao-exoarmors.toml")));
            var tree = p.registryAccess().registryOrThrow(ResearchNode.KEY); check("pesquisa na arvore", tree.containsKey(F.research)); long n = p.server.getRecipeManager().getAllRecipesFor(Reg.ASSEMBLY.get()).stream().filter(h -> h.id().getNamespace().equals("exofalcao")).count(); check("montagens do addon: " + n, n == 7);
            Research.of(p).unlocked.addAll(tree.keySet()); Net.syncData(p); p.serverLevel().setDayTime(6000); p.serverLevel().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, p.server); p.getAbilities().invulnerable = true;
            wear(p, F); look(p, .5, -60, -6.5, 180, 0); d0 = p.blockInteractionRange();
            ItemStack c = p.getItemBySlot(EquipmentSlot.CHEST); check("a peca aceita os modulos dela", Modules.refusal(c, 1, REACH) == null && Modules.refusal(full(SuitType.MK1, ArmorItem.Type.CHESTPLATE), 1, FIX) != null); c.set(Reg.MODULES.get(), Modules.of(c).with(REACH, 2).with(FIX, 2)); c.setDamageValue(50);
            var tag = c.save(p.registryAccess()); ItemStack back = ItemStack.parseOptional(p.registryAccess(), (net.minecraft.nbt.CompoundTag) tag); check("modulos sobrevivem a salvar", Modules.of(back).level(REACH) == 2);
            var lost = (net.minecraft.nbt.CompoundTag) parse(tag.toString().replace("exofalcao:reach", "sumiu:reach")); ItemStack kept = ItemStack.parseOptional(p.registryAccess(), lost); check("modulo de addon removido some, a peca fica", Suit.type(kept) == F && Modules.of(kept).levels().size() == 1);
        });
        server(50, p -> { check("modulo de alcance: " + d0 + " -> " + p.blockInteractionRange(), Math.abs(p.blockInteractionRange() - d0 - 2) < .01); check("autorreparo: desgaste " + p.getItemBySlot(EquipmentSlot.CHEST).getDamageValue(), p.getItemBySlot(EquipmentSlot.CHEST).getDamageValue() < 50); }); shot(20, "a_hud");
        server(1, p -> { Zombie z = EntityType.ZOMBIE.create(p.level()); z.moveTo(.5, -60, -11, 0, 0); p.level().addFreshEntity(z); SuitServer.input(p, Net.Key.SECONDARY, true); SuitServer.input(p, Net.Key.SECONDARY, false); check("especial proprio, sem carregar o feixe", !Suit.state(p).has(SuitState.CHARGING) && z.getHealth() < z.getMaxHealth() && z.getDeltaMovement().z < -1); }); shot(4, "b_rajada");
        at(20, () -> net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(org.lwjgl.glfw.GLFW.GLFW_KEY_V))); at(8, () -> { if (mc.screen instanceof RadialScreen r) r.point(1); }); shot(8, "c_roda"); at(1, () -> mc.setScreen(null));
        server(1, p -> { p.level().getEntitiesOfClass(Zombie.class, new AABB(p.blockPosition()).inflate(40)).forEach(Entity::discard); look(p, .5, -60, -6.5, 0, 0); }); at(20, () -> side(mc.player.position().add(-1.4, 1.5, 2.6), 210)); shot(4, "d_corpo"); at(1, () -> side(mc.player.position().add(1.5, 1.5, -2.6), 30)); shot(4, "d_costas"); at(1, () -> mc.setCameraEntity(mc.player));
        server(1, p -> { look(p, .5, -56, -6.5, 180, 5); SuitServer.input(p, Net.Key.FLIGHT, true); }); at(3, () -> { mc.player.getAbilities().flying = true; mc.player.onUpdateAbilities(); mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(true); }); at(20, () -> side(mc.player.position().add(2.2, 1.2, 2.4), 140)); shot(2, "e_voo"); at(1, () -> { mc.setCameraEntity(mc.player); check("voa mais rapido: " + mc.player.getDeltaMovement().length(), mc.player.getDeltaMovement().length() > 1.35); mc.options.keyUp.setDown(false); mc.options.keySprint.setDown(false); });
        server(5, p -> { SuitServer.input(p, Net.Key.FLIGHT, true); wear(p, null); p.level().removeBlock(BENCH.west(), false); store(p, DOCK, 0, F); dock(p, DOCK).energy.set(900_000); look(p, 0, -60, 4.4, 0, 6); bench(p).energy.set(200_000); }); shot(70, "f_bancada"); shot(60, "f_bancada2"); server(1, p -> look(p, 6.5, -60, 1, 0, 8)); shot(30, "g_doca");
        server(1, p -> { dock(p, DOCK).paint(p, new Paint(0x2F5D50, 0xE8DCC0, 0x66FFB0)); check("aceita pintura", dock(p, DOCK).mode == 4); }); server(130, p -> check("pintada", Paint.of(dock(p, DOCK).get(0, 1)).primary() == 0x2F5D50));
        at(1, () -> check("desenho da pesquisa do addon", mc.getResourceManager().getResource(ResourceLocation.parse("exofalcao:textures/gui/research/falcon_frame.png")).isPresent())); server(1, p -> { look(p, 0, -60, 3.5, 0, 6); p.openMenu(bench(p), BENCH); }); at(20, () -> { click(20, 27); for (int i = 0; i < 6; i++) mc.screen.mouseDragged(mc.screen.width / 2.0, mc.screen.height / 2.0, 0, -20, 8); }); shot(10, "h_pesquisa"); at(1, () -> { click(20, 45); mc.screen.mouseScrolled(mc.screen.width / 2.0, mc.screen.height / 2.0, 0, -30); }); at(10, () -> { for (int k = 7; k > 0; k--) if (mc.screen instanceof BenchScreen b) for (int i = 0; i < 5; i++) { click(100 + 4 + i * 21 + 8, 22 + 4 + (k - 1) * 21 + 8); if (b.selected() != null && b.selected().getPath().endsWith("falcon_chestplate")) return; } }); shot(20, "i_montagem"); at(1, () -> mc.player.closeContainer());
    }
}
