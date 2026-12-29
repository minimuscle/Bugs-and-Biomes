package bugsandbiomes.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.ContainerLevelAccess;
import bugsandbiomes.screen.ArmourMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.ChestType;

import static bugsandbiomes.block.ExaminationBlock.FACING;
import static bugsandbiomes.block.ExaminationBlock.PART;

public final class ArmourStationBlock extends CraftingTableBlock implements EntityBlock {
    private static final MapCodec<ArmourStationBlock> CODEC = simpleCodec(ArmourStationBlock::new);

    public ArmourStationBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(PART, ChestType.LEFT));
    }

    @Override
    public MapCodec<? extends CraftingTableBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return ExaminationBlock.placement(context, defaultBlockState());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        ExaminationBlock.placePartner(level, pos, state);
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
        return state.getValue(PART) == ChestType.RIGHT ? null : new ArmourStation(pos, state);
    }

    @Override
    public MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        BlockPos owner = pos;
        if (state.getValue(PART) == ChestType.RIGHT) {
            owner = ExaminationBlock.partner(pos, state);
            if (!level.getBlockState(owner).equals(state.setValue(PART, ChestType.LEFT))) return null;
        }
        if (!(level.getBlockEntity(owner) instanceof ArmourStation station)) return null;
        var access = ContainerLevelAccess.create(level, pos);
        return new SimpleMenuProvider((id, inventory, player) ->
                new ArmourMenu(id, inventory, access, station), getName());
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        if (!level.isClientSide && !replacement.is(this)) {
            if (level.getBlockEntity(pos) instanceof ArmourStation station) {
                Containers.dropContents(level, pos, station.inputs);
            }
            ExaminationBlock.removePartner(level, pos, state);
        }
        super.onRemove(state, level, pos, replacement, moved);
    }
}
