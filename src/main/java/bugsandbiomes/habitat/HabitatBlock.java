package bugsandbiomes.habitat;

import bugsandbiomes.BugsAndBiomes;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public class HabitatBlock extends BaseEntityBlock {
    public static final BooleanProperty LIT = BooleanProperty.create("lit");
    public static final BooleanProperty WATER = BooleanProperty.create("water");
    public static final BooleanProperty ROOT = BooleanProperty.create("controller");
    public HabitatBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LIT,false).setValue(ROOT,false).setValue(WATER,false));
    }
    @Override protected MapCodec<HabitatBlock> codec() { return simpleCodec(HabitatBlock::new); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(WATER,ROOT,LIT);
    }
    @Override public FluidState getFluidState(BlockState state) {
        return state.getValue(WATER) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new HabitatPart(pos,state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || !state.getValue(ROOT) ? null :
                createTickerHelper(type,BugsAndBiomes.HABITAT_ENTITY.get(),HabitatPart::tick);
    }
    @Override public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        if (!(world.getBlockEntity(pos) instanceof HabitatPart part) || part.kind == null) return Shapes.empty();
        return HabitatModel.of(part.kind).shape(part.local,part.rotation);
    }
    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!state.is(next.getBlock()) && level instanceof ServerLevel server
                && level.getBlockEntity(pos) instanceof HabitatPart part && !part.removing && part.kind != null)
            part.dismantle(server, pos);
        super.onRemove(state,level,pos,next,moved);
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                         Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof HabitatPart part && part.kind != null && stack.is(part.kind.booster)) {
            if (level instanceof ServerLevel && player.mayBuild() && level.getBlockEntity(part.root) instanceof HabitatPart root)
                root.boost(player,stack);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof net.minecraft.server.level.ServerPlayer reader &&
                level.getBlockEntity(pos) instanceof HabitatPart part && level.getBlockEntity(part.root) instanceof HabitatPart root)
            HabitatInfo.open(reader,root);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
