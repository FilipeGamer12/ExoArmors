package dev.exoarmors.client;

import dev.exoarmors.*;
import dev.exoarmors.block.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.*;

/** Fachadas: desenham o bloco copiado, na parede e na mao. Com chave, cabo, acoplador ou fachada na mao, o cabo por baixo aparece. */
final class Covers {
    /** Dados do modelo copiado (texturas conectadas de outros mods, por exemplo). */
    private static final ModelProperty<ModelData> INNER = new ModelProperty<>();
    static volatile boolean reveal;
    static BakedModel model(BlockState s) { return Minecraft.getInstance().getBlockRenderer().getBlockModel(s); }
    static ModelData data(BlockAndTintGetter l, BlockPos p, BlockState look) { BakedModel m = model(look); return ModelData.builder().with(FacadeBlockEntity.COVER, look).with(INNER, m.getModelData(l, p, look, ModelData.EMPTY)).build(); }
    static BlockState look(ModelData d) { return d.has(INNER) ? d.get(FacadeBlockEntity.COVER) : null; }
    static List<BakedQuad> quads(BlockState k, Direction side, RandomSource r, ModelData d, RenderType t) { return model(k).getQuads(k, side, r, d.get(INNER), t); }
    static ChunkRenderTypeSet types(BlockState k, RandomSource r, ModelData d) { return model(k).getRenderTypes(k, r, d.get(INNER)); }

    static final class Wall extends BakedModelWrapper<BakedModel> {
        Wall(BakedModel m) { super(m); }
        @Override public ModelData getModelData(BlockAndTintGetter l, BlockPos p, BlockState s, ModelData old) { BlockState k = old.get(FacadeBlockEntity.COVER); return k == null ? old : data(l, p, k); }
        @Override public ChunkRenderTypeSet getRenderTypes(BlockState s, RandomSource r, ModelData d) { BlockState k = look(d); return k == null ? super.getRenderTypes(s, r, d) : types(k, r, d); }
        @Override public List<BakedQuad> getQuads(BlockState s, Direction side, RandomSource r, ModelData d, RenderType t) { BlockState k = look(d); return k == null ? super.getQuads(s, side, r, d, t) : quads(k, side, r, d, t); }
        @Override public net.minecraft.client.renderer.texture.TextureAtlasSprite getParticleIcon(ModelData d) { BlockState k = d.get(FacadeBlockEntity.COVER); return k == null ? super.getParticleIcon(d) : model(k).getParticleIcon(ModelData.EMPTY); }
    }
    /** No inventario, a fachada pintada e o proprio bloco. */
    static final class Hand extends BakedModelWrapper<BakedModel> {
        private final ItemOverrides over = new ItemOverrides() { @Override public BakedModel resolve(BakedModel m, ItemStack s, ClientLevel l, LivingEntity e, int seed) { BlockState k = s.get(Reg.COVER.get()); return k == null ? originalModel : Minecraft.getInstance().getItemRenderer().getItemModelShaper().getItemModel(new ItemStack(k.getBlock())); } };
        Hand(BakedModel m) { super(m); }
        @Override public ItemOverrides getOverrides() { return over; }
    }
    static BakedModel wrap(net.minecraft.client.resources.model.ModelResourceLocation id, BakedModel m) {
        boolean item = id.getVariant().equals("inventory"); if (id.id().equals(ExoArmors.id("exo_cable"))) return item ? m : new CableModel(m); if (id.id().equals(ExoArmors.id("facade"))) return item ? new Hand(m) : new Wall(m); if (!item && (id.id().equals(ExoArmors.id("fab_station_part")) || id.id().equals(ExoArmors.id("jervis_server")))) return new GlassModel(m); return m;
    }
    private static BlockState at(BlockAndTintGetter l, BlockPos p) { return l == null || p == null ? null : l.getBlockEntity(p) instanceof CableBlockEntity c ? c.look : l.getBlockEntity(p) instanceof FacadeBlockEntity f ? f.look : null; }
    static void colors(RegisterColorHandlersEvent.Block e) { e.register((s, l, p, i) -> { BlockState k = at(l, p); return k == null ? -1 : Minecraft.getInstance().getBlockColors().getColor(k, l, p, i); }, Reg.CABLE.get(), Reg.FACADE.get()); }
    static void colors(RegisterColorHandlersEvent.Item e) { e.register((s, i) -> { BlockState k = s.get(Reg.COVER.get()); return k == null ? -1 : e.getItemColors().getColor(new ItemStack(k.getBlock()), i); }, Reg.FACADE.get()); }

    /** Trocou o que segura: refaz so os pedacos do mundo que tem cabo coberto por perto. */
    static void tick(Minecraft mc, Player p) {
        boolean now = false; for (ItemStack s : new ItemStack[]{p.getMainHandItem(), p.getOffhandItem()}) now |= s.is(CableBlock.WRENCHES) || s.is(Reg.CABLE.get().asItem()) || s.is(Reg.COUPLER.get());
        if (now == reveal) return; reveal = now; int cx = p.chunkPosition().x, cz = p.chunkPosition().z;
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) { var k = mc.level.getChunkSource().getChunkNow(cx + x, cz + z); if (k != null) for (var b : k.getBlockEntities().values()) if (b instanceof CableBlockEntity c && c.look != null) { c.requestModelDataUpdate(); mc.levelRenderer.blockChanged(mc.level, b.getBlockPos(), b.getBlockState(), b.getBlockState(), 8); } }
    }
    private Covers() {}
}
