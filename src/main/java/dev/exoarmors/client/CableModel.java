package dev.exoarmors.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.exoarmors.block.*;
import java.util.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.*;
import net.minecraft.core.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.*;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;

/** Cabo Exo: entre cabos usa o modelo comum; ate uma maquina, um duto que desce ou sobe ate encostar nela. Gola azul puxa, laranja empurra. */
final class CableModel extends BakedModelWrapper<BakedModel> {
    private record Shape(int hidden, List<BakedQuad> extra) {}
    private static final ModelProperty<Shape> SHAPE = new ModelProperty<>();
    CableModel(BakedModel m) { super(m); }
    private static BlockState trim(BlockState s, int hidden) { for (Direction d : Direction.values()) if ((hidden & 1 << d.ordinal()) != 0) s = s.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d), false); return s; }

    @Override public ModelData getModelData(BlockAndTintGetter l, BlockPos p, BlockState s, ModelData old) {
        BlockState cover = old.get(FacadeBlockEntity.COVER); if (cover != null && !Covers.reveal) return Covers.data(l, p, cover);
        int hidden = 0; List<BakedQuad> extra = new ArrayList<>(); QuadBakingVertexConsumer q = new QuadBakingVertexConsumer(); PoseStack.Pose id = new PoseStack().last();
        CouplerModel.Cubes out = (x0, y0, z0, x1, y1, z1, t) -> { for (float[] f : CouplerModel.faces(x0 / 16, y0 / 16, z0 / 16, x1 / 16, y1 / 16, z1 / 16)) { q.setSprite(t); q.setShade(true); q.setDirection(Direction.getNearest(f[12], f[13], f[14])); CouplerModel.quad(id, q, 0, f, t); extra.add(q.bakeQuad()); } };
        for (Direction d : Direction.values()) {
            int m = CableBlock.mode(l, p, d); BlockPos n = p.relative(d); BlockState b = l.getBlockState(n);
            if (m == CableBlock.CUT) { float[] c = {8, 8, 8}; c[d.getAxis().ordinal()] += d.getAxisDirection().getStep() * 3.1f; CouplerModel.box(out, c, d.getAxis().ordinal(), .35f, 1.9f, 1.9f, CouplerModel.tex("metal_dark")); continue; } // tampa no lado desligado
            if (!s.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d)) || b.getBlock() instanceof CableBlock || b.is(ExoNet.LINKABLE)) continue;
            hidden |= 1 << d.ordinal(); CouplerModel.duct(out, l, b, n, d, 2.5f, 1.95f, 3.7f, CouplerModel.tex(m == CableBlock.PULL ? "cable_pull" : m == CableBlock.PUSH ? "cable_push" : "copper"));
        }
        return super.getModelData(l, p, trim(s, hidden), old).derive().with(SHAPE, new Shape(hidden, List.copyOf(extra))).build();
    }
    @Override public net.neoforged.neoforge.client.ChunkRenderTypeSet getRenderTypes(BlockState s, RandomSource r, ModelData d) { BlockState k = Covers.look(d); return k == null ? super.getRenderTypes(s, r, d) : Covers.types(k, r, d); }
    @Override public List<BakedQuad> getQuads(BlockState s, Direction side, RandomSource r, ModelData data, RenderType t) {
        BlockState cover = Covers.look(data); if (cover != null) return Covers.quads(cover, side, r, data, t);
        Shape k = data.get(SHAPE); if (k == null || s == null) return super.getQuads(s, side, r, data, t); List<BakedQuad> l = super.getQuads(trim(s, k.hidden), side, r, data, t); if (side != null || k.extra.isEmpty()) return l; List<BakedQuad> o = new ArrayList<>(l); o.addAll(k.extra); return o;
    }
}
