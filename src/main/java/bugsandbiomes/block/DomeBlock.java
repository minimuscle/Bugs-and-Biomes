package bugsandbiomes.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.Containers;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;

public final class DomeBlock extends BaseEntityBlock {
    private static final MapCodec<DomeBlock> CODEC = simpleCodec(DomeBlock::new);

    @Override
    protected MapCodec<DomeBlock> codec() {
        return CODEC;
    }

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final double BASE_BEVEL_RATIO = 1.7 / 6.0;
    private static final VoxelShape COLLISION = Shapes.or(
            octagon(6.6, 6.6 * BASE_BEVEL_RATIO, 0, 3),
            octagon(6, 1.7, 3, 11.5),
            octagon(5.25, 1.5, 11.5, 12.75),
            octagon(4.35, 1.3, 12.75, 14),
            octagon(3, 0.95, 14, 15.25));
    private static final VoxelShape OUTLINE = Shapes.create(COLLISION.bounds());

    public DomeBlock(Properties settings) {
        super(settings);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
    }

    private static VoxelShape octagon(double radius, double bevel, double bottom, double top) {
        double middle = radius - bevel;
        VoxelShape shape = Block.box(8 - radius, bottom, 8 - middle, 8 + radius, top, 8 + middle);
        double stripWidth = bevel / 3;
        for (int strip = 0; strip < 3; strip++) {
            double near = middle + strip * stripWidth;
            double far = near + stripWidth;
            double halfWidth = radius - (strip + 0.5) * stripWidth;
            shape = Shapes.or(shape,
                    Block.box(8 - halfWidth, bottom, 8 + near, 8 + halfWidth, top, 8 + far),
                    Block.box(8 - halfWidth, bottom, 8 - far, 8 + halfWidth, top, 8 - near));
        }
        return shape;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DomeBlockEntity(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return OUTLINE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return COLLISION;
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player,
                              BlockHitResult hit) {
        if (!world.isClientSide && world.getBlockEntity(pos) instanceof DomeBlockEntity dome) {
            player.openMenu(dome);
        }
        return InteractionResult.sidedSuccess(world.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !world.isClientSide
                && world.getBlockEntity(pos) instanceof DomeBlockEntity dome) {
            Containers.dropContents(world, pos, dome);
        }
        super.onRemove(state, world, pos, newState, moved);
    }
}
