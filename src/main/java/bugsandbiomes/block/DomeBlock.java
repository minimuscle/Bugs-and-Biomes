package bugsandbiomes.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

public final class DomeBlock extends BlockWithEntity {
    public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;
    private static final double BASE_BEVEL_RATIO = 1.7 / 6.0;
    private static final VoxelShape SHAPE = VoxelShapes.union(
            octagon(6.6, 6.6 * BASE_BEVEL_RATIO, 0, 3),
            octagon(6, 1.7, 3, 11.5),
            octagon(5.25, 1.5, 11.5, 12.75),
            octagon(4.35, 1.3, 12.75, 14),
            octagon(3, 0.95, 14, 15.25));

    public DomeBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.SOUTH));
    }

    private static VoxelShape octagon(double radius, double bevel, double bottom, double top) {
        double middle = radius - bevel;
        VoxelShape shape = Block.createCuboidShape(8 - radius, bottom, 8 - middle, 8 + radius, top, 8 + middle);
        double stripWidth = bevel / 3;
        for (int strip = 0; strip < 3; strip++) {
            double near = middle + strip * stripWidth;
            double far = near + stripWidth;
            double halfWidth = radius - (strip + 0.5) * stripWidth;
            shape = VoxelShapes.union(shape,
                    Block.createCuboidShape(8 - halfWidth, bottom, 8 + near, 8 + halfWidth, top, 8 + far),
                    Block.createCuboidShape(8 - halfWidth, bottom, 8 - far, 8 + halfWidth, top, 8 - near));
        }
        return shape;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext context) {
        return getDefaultState().with(FACING, context.getHorizontalPlayerFacing());
    }

    @Override
    public BlockState rotate(BlockState state, BlockRotation rotation) {
        return state.with(FACING, rotation.rotate(state.get(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, BlockMirror mirror) {
        return state.rotate(mirror.getRotation(state.get(FACING)));
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new DomeBlockEntity(pos, state);
    }

    @Override
    public BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.MODEL;
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPE;
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand,
                              BlockHitResult hit) {
        if (!world.isClient && world.getBlockEntity(pos) instanceof DomeBlockEntity dome) {
            player.openHandledScreen(dome);
        }
        return ActionResult.success(world.isClient);
    }

    @Override
    public void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock()) && !world.isClient
                && world.getBlockEntity(pos) instanceof DomeBlockEntity dome) {
            ItemScatterer.spawn(world, pos, dome);
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }
}
