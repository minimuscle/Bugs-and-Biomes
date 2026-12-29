package bugsandbiomes.screen;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.Breeding;
import bugsandbiomes.SpeciesProfile;
import bugsandbiomes.block.TerrariumEntity;
import bugsandbiomes.item.BugItem;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class TerrariumMenu extends AbstractContainerMenu {
    public static final int DATA_COUNT = 4;
    public static final int FOOD_KNOWN = 1, BASE_KNOWN = 2;
    private final ContainerData data;

    public TerrariumMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(4), new SimpleContainerData(DATA_COUNT));
    }

    public TerrariumMenu(int id, Inventory inventory, Container tank, ContainerData data) {
        super(BugsAndBiomes.TERRARIUM_SCREEN.get(), id);
        this.data = data;
        addDataSlots(data);
        input(tank, 0, 67, 29);
        input(tank, 1, 93, 29);
        input(tank, 2, 19, 61);
        addSlot(new Slot(tank, 3, 141, 61) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, 9 + row * 9 + column, 8 + column * 18, 144 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) addSlot(new Slot(inventory, column, 8 + column * 18, 202));
    }

    private void input(Container tank, int index, int x, int y) {
        addSlot(new Slot(tank, index, x, y) {
            @Override public boolean mayPlace(ItemStack stack) { return TerrariumEntity.accepts(tank, index, stack); }
            @Override public int getMaxStackSize() { return index < 2 ? 1 : super.getMaxStackSize(); }
        });
    }

    // Menu data packets are signed shorts. A legendary cycle can last 48,000 ticks.
    public int progress() { return data.get(0) & 0xffff; }
    public Item support() { return Item.byId(data.get(1) & 0xffff); }
    public boolean powered() { return data.get(2) != 0; }
    public SpeciesProfile species() {
        return Breeding.species(getSlot(getSlot(0).hasItem() ? 0 : 1).getItem());
    }
    public boolean wrongFood() {
        var species = species();
        return species != null && getSlot(2).hasItem() && !Breeding.of(species).accepts(getSlot(2).getItem());
    }
    public boolean knowsFood() { return (data.get(3) & FOOD_KNOWN) != 0; }
    public boolean knowsBase() { return (data.get(3) & BASE_KNOWN) != 0; }

    @Override public boolean stillValid(Player player) { return getSlot(0).container.stillValid(player); }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = getSlot(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean parent = stack.getItem() instanceof BugItem;
        if (index < 4 ? !moveItemStackTo(stack, 4, slots.size(), true)
                : !moveItemStackTo(stack, parent ? 0 : 2, parent ? 2 : 3, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
