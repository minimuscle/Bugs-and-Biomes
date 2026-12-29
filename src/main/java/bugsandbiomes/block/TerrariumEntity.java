package bugsandbiomes.block;

import bugsandbiomes.Breeding;
import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.Research;
import bugsandbiomes.Dissection;
import bugsandbiomes.screen.TerrariumMenu;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class TerrariumEntity extends BlockEntity implements WorldlyContainer, MenuProvider {
    private static final int[] PARENTS = {0, 1}, FOOD = {2}, OUTPUT = {3}, NONE = {};
    private final NonNullList<ItemStack> items = NonNullList.withSize(4, ItemStack.EMPTY);
    private int progress;

    public TerrariumEntity(BlockPos pos, BlockState state) {
        super(BugsAndBiomes.TERRARIUM_ENTITY.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, TerrariumEntity tank) {
        if (!tank.items.get(3).isEmpty() && level.getGameTime() % 8 == 0) {
            // A vanilla hopper cannot pull horizontally. Offer the finished bug to its inlet.
            Direction right = state.getValue(TerrariumBlock.FACING).getCounterClockWise();
            BlockPos outlet = pos.relative(right);
            if (level.hasChunkAt(outlet) && level.getBlockEntity(outlet) instanceof HopperBlockEntity hopper
                    && hopper.getBlockState().getValue(HopperBlock.ENABLED)
                    && HopperBlockEntity.addItem(tank, hopper, tank.getItem(3).copy(), right.getOpposite()).isEmpty()) {
                tank.removeItem(3, 1);
            }
        }
        ItemStack parent = tank.getItem(0);
        if (parent.isEmpty() || !ItemStack.isSameItem(parent, tank.getItem(1))
                || !tank.getItem(3).isEmpty() || tank.getItem(2).isEmpty()) return;
        var species = Breeding.species(parent);
        if (species == null || !Breeding.of(species).accepts(tank.getItem(2)) || level.hasNeighborSignal(pos)) return;
        tank.progress += level.getBlockState(pos.below()).is(Breeding.of(species).preferredBlock()) ? 2 : 1;
        if (tank.progress >= Breeding.duration(species)) {
            tank.progress = 0;
            tank.items.set(3, new ItemStack(parent.getItem()));
            tank.removeItem(2, 1);
        } else {
            // Dirty the chunk without sending a block entity packet every tick.
            level.blockEntityChanged(pos);
        }
    }

    public static boolean accepts(Container container, int slot, ItemStack stack) {
        if (slot == 0 || slot == 1) {
            ItemStack other = container.getItem(1 - slot);
            return Breeding.species(stack) != null && (other.isEmpty() || ItemStack.isSameItem(stack, other));
        }
        return slot == 2 && Breeding.isFood(stack);
    }

    @Override public int[] getSlotsForFace(Direction side) {
        Direction front = getBlockState().getValue(TerrariumBlock.FACING);
        if (side == Direction.UP) return PARENTS;
        if (side == front.getClockWise()) return FOOD;
        if (side == front.getCounterClockWise()) return OUTPUT;
        return NONE;
    }

    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return (slot < 2 ? side == Direction.UP : side == getBlockState().getValue(TerrariumBlock.FACING).getClockWise())
                && canPlaceItem(slot, stack);
    }

    @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == 3 && side == getBlockState().getValue(TerrariumBlock.FACING).getCounterClockWise();
    }

    @Override public boolean canPlaceItem(int slot, ItemStack stack) { return accepts(this, slot, stack); }
    @Override public int getContainerSize() { return items.size(); }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int slot) { return items.get(slot); }
    @Override public boolean stillValid(Player player) { return Container.stillValidBlockEntity(this, player); }

    @Override public void setItem(int slot, ItemStack stack) {
        if (slot < 2 && items.get(slot) != stack) progress = 0;
        items.set(slot, stack);
        setChanged();
    }

    @Override public ItemStack removeItem(int slot, int amount) {
        ItemStack removed = ContainerHelper.removeItem(items, slot, amount);
        if (!removed.isEmpty()) {
            if (slot < 2) progress = 0;
            setChanged();
        }
        return removed;
    }

    @Override public ItemStack removeItemNoUpdate(int slot) {
        if (slot < 2) progress = 0;
        return ContainerHelper.takeItem(items, slot);
    }

    @Override public void clearContent() {
        progress = 0;
        items.clear();
        setChanged();
    }

    @Override public void setChanged() {
        super.setChanged();
        if (level instanceof ServerLevel server) server.getChunkSource().blockChanged(worldPosition);
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt("Progress", progress);
    }

    @Override public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.clear();
        ContainerHelper.loadAllItems(tag, items, registries);
        progress = tag.getInt("Progress");
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }

    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new TerrariumMenu(id, inventory, this, new ContainerData() {
            @Override public int getCount() { return TerrariumMenu.DATA_COUNT; }
            @Override public void set(int index, int value) {}
            @Override public int get(int index) {
                return switch (index) {
                    case 0 -> progress;
                    case 1 -> Item.getId(level.getBlockState(worldPosition.below()).getBlock().asItem());
                    case 2 -> level.hasNeighborSignal(worldPosition) ? 1 : 0;
                    case 3 -> {
                        var species = Breeding.species(getItem(getItem(0).isEmpty() ? 1 : 0));
                        if (species == null) yield 0;
                        var journal = Research.journal(player);
                        int food = journal.getInt(species.id()) == Research.COMPLETE ? TerrariumMenu.FOOD_KNOWN : 0;
                        int base = Dissection.findings(journal, species.id()) == Dissection.DONE ? TerrariumMenu.BASE_KNOWN : 0;
                        yield food | base;
                    }
                    default -> throw new IndexOutOfBoundsException(index);
                };
            }
        });
    }
}
