package bugsandbiomes.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.BaseEntityBlock;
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
import net.minecraft.world.level.Level;

public final class ExaminationBlock extends BaseEntityBlock implements WorldlyContainerHolder {
    private static final MapCodec<ExaminationBlock> CODEC = simpleCodec(ExaminationBlock::new);

    @Override
    protected MapCodec<ExaminationBlock> codec() {
        return CODEC;
    }

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    // Single is the default for tables saved before the two-block model.
    public static final EnumProperty<ChestType> PART = BlockStateProperties.CHEST_TYPE;

    public ExaminationBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(PART, ChestType.SINGLE));
    }

    @Override
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(
            Level level, BlockState state, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, bugsandbiomes.BugsAndBiomes.TABLE_ENTITY.get(), ExaminationTable::tick);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return placement(context, defaultBlockState());
    }

    static BlockState placement(BlockPlaceContext context, BlockState base) {
        BlockState left = base.setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(PART, ChestType.LEFT);
        Level level = context.getLevel();
        BlockPos right = partner(context.getClickedPos(), left);
        return level.getWorldBorder().isWithinBounds(right) && level.getBlockState(right).canBeReplaced(context)
                && level.isUnobstructed(null, net.minecraft.world.phys.shapes.Shapes.create(new AABB(right))) ? left : null;
    }

    public static BlockPos partner(BlockPos pos, BlockState state) {
        Direction right = state.getValue(FACING).getCounterClockWise();
        return pos.relative(state.getValue(PART) == ChestType.RIGHT ? right.getOpposite() : right);
    }

    @Override
    public void setPlacedBy(Level world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(world, pos, state, placer, stack);
        placePartner(world, pos, state);
    }

    static void placePartner(Level world, BlockPos pos, BlockState state) {
        if (!world.isClientSide && state.getValue(PART) == ChestType.LEFT) {
            world.setBlockAndUpdate(partner(pos, state), state.setValue(PART, ChestType.RIGHT));
        }
    }

    static void expandLegacy(Level level, BlockPos pos, BlockState state) {
        BlockPos right = partner(pos, state);
        if (!level.hasChunkAt(right) || !level.getWorldBorder().isWithinBounds(right)
                || !level.isEmptyBlock(right) || !level.isUnobstructed(null, net.minecraft.world.phys.shapes.Shapes.create(new AABB(right)))) return;
        if (level.setBlockAndUpdate(right, state.setValue(PART, ChestType.RIGHT))) {
            level.setBlockAndUpdate(pos, state.setValue(PART, ChestType.LEFT));
        }
    }

    @Override
    public ExaminationTable getContainer(BlockState state, LevelAccessor world, BlockPos pos) {
        if (state.getValue(PART) == ChestType.RIGHT) {
            pos = partner(pos, state);
            if (!world.getBlockState(pos).equals(state.setValue(PART, ChestType.LEFT))) return null;
        }
        return world.getBlockEntity(pos) instanceof ExaminationTable table ? table : null;
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) return state;
        return state.rotate(mirror.getRotation(state.getValue(FACING))).setValue(PART, state.getValue(PART).getOpposite());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == ChestType.RIGHT ? null : new ExaminationTable(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player,
                              BlockHitResult hit) {
        ExaminationTable table = getContainer(state, world, pos);
        if (!world.isClientSide && table != null) {
            player.openMenu(table);
        }
        return InteractionResult.sidedSuccess(world.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !world.isClientSide) {
            if (world.getBlockEntity(pos) instanceof ExaminationTable table) Containers.dropContents(world, pos, table);
            removePartner(world, pos, state);
        }
        super.onRemove(state, world, pos, newState, moved);
    }

    static void removePartner(Level world, BlockPos pos, BlockState state) {
        ChestType part = state.getValue(PART);
        BlockPos other = partner(pos, state);
        if (part != ChestType.SINGLE && world.getBlockState(other).equals(state.setValue(PART, part.getOpposite()))) {
            world.removeBlock(other, false);
        }
    }
}
