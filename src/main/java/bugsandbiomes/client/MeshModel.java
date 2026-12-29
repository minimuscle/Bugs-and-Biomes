package bugsandbiomes.client;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.exhibit.ExhibitBlock;
import bugsandbiomes.exhibit.MeshRail;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

import java.util.ArrayList;
import java.util.List;

final class MeshModel extends BakedModelWrapper<BakedModel> {
    private static final ModelResourceLocation TOP = ModelResourceLocation.standalone(BugsAndBiomes.id("block/insect_mesh_top"));
    private static final ModelResourceLocation BOTTOM = ModelResourceLocation.standalone(BugsAndBiomes.id("block/insect_mesh_bottom"));
    private record Rails(int top, int bottom) {}
    private static final ModelProperty<Rails> RAILS = new ModelProperty<>();
    private final BakedModel top, bottom;

    private MeshModel(BakedModel pane, BakedModel top, BakedModel bottom) {
        super(pane);
        this.top = top;
        this.bottom = bottom;
    }

    static void registerRails(ModelEvent.RegisterAdditional event) {
        event.register(TOP);
        event.register(BOTTOM);
    }

    static void wrapPanes(ModelEvent.ModifyBakingResult event) {
        var models = event.getModels();
        var top = models.get(TOP);
        var bottom = models.get(BOTTOM);
        for (var state : ExhibitBlock.MESH.get().getStateDefinition().getPossibleStates()) {
            var key = BlockModelShaper.stateToModelLocation(state);
            models.computeIfPresent(key, (location, pane) -> new MeshModel(pane, top, bottom));
        }
    }

    @Override public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        var rails = new Rails(MeshRail.exposed(state, level.getBlockState(pos.above())),
                MeshRail.exposed(state, level.getBlockState(pos.below())));
        return super.getModelData(level, pos, state, data).derive().with(RAILS, rails).build();
    }

    @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType type) {
        var base = super.getQuads(state, side, random, data, type);
        var rails = data.get(RAILS);
        if (side != null || rails == null || (rails.top | rails.bottom) == 0) return base;
        var result = new ArrayList<>(base);
        append(result, top, rails.top, random);
        append(result, bottom, rails.bottom, random);
        return result;
    }

    private static void append(List<BakedQuad> result, BakedModel model, int mask, RandomSource random) {
        if (mask == 0) return;
        if ((mask & MeshRail.CENTER) != 0) result.addAll(model.getQuads(null, null, random, ModelData.EMPTY, null));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if ((mask & MeshRail.arm(side)) != 0) result.addAll(model.getQuads(null, side, random, ModelData.EMPTY, null));
        }
    }
}
