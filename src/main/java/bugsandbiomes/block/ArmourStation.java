package bugsandbiomes.block;

import bugsandbiomes.BugsAndBiomes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Only the left half owns items. Each viewer computes a separate, unsaved result. */
public final class ArmourStation extends BlockEntity {
    public final SimpleContainer inputs = new SimpleContainer(4);

    public ArmourStation(BlockPos pos, BlockState state) {
        super(BugsAndBiomes.ARMOUR_ENTITY.get(), pos, state);
        inputs.addListener(container -> setChanged());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        ContainerHelper.saveAllItems(tag, inputs.getItems(), provider);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        inputs.getItems().clear();
        ContainerHelper.loadAllItems(tag, inputs.getItems(), provider);
    }
}
