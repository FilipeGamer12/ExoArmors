package dev.exoarmors;

import dev.exoarmors.data.SuitModule;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorMaterial;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Uso interno de dev.exoarmors.api.ExoAddon. */
public final class AddonBridge {
    public static SuitType suit(ResourceLocation key, SuitType base, Consumer<SuitType.Builder> how, DeferredRegister.Items items, DeferredRegister<ArmorMaterial> mats) { SuitType t = SuitType.create(key, base, how); Reg.suit(t, items, mats); return t; }
    public static SuitModule module(ResourceLocation key, Consumer<SuitModule.Builder> how, DeferredRegister.Items items) { SuitModule m = SuitModule.create(key, how); Reg.module(m, items); return m; }
    public static void config(ModContainer mod, List<SuitType> suits, List<SuitModule> modules) {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder(); for (SuitType t : suits) ExoConfig.suit(b, t); b.push("modules"); for (SuitModule m : modules) ExoConfig.module(b, m); b.pop();
        mod.registerConfig(ModConfig.Type.SERVER, b.build(), mod.getModId() + "-exoarmors.toml");
    }
    private AddonBridge() {}
}
