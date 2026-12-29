package bugsandbiomes.screen;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.block.ArmourStation;
import bugsandbiomes.item.InsectArmour;
import bugsandbiomes.item.ArmourTrait;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerListener;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LevelEvent;

import java.util.function.Predicate;

public final class ArmourMenu extends AbstractContainerMenu implements ContainerListener {
    public static final int RESULT = 3, MODULE = 4, APPLY = 10, REMOVE = 40;
    private static final int PLAYER_START = 5;
    private final DataSlot tab = DataSlot.standalone();
    private final ArmourStation station;
    private final ContainerLevelAccess access;
    private final SimpleContainer inputs;
    private final ResultContainer preview = new ResultContainer();

    public ArmourMenu(int id, Inventory inventory) {
        this(id, inventory, ContainerLevelAccess.NULL, null);
    }

    public ArmourMenu(int id, Inventory inventory, ContainerLevelAccess access, ArmourStation station) {
        super(BugsAndBiomes.ARMOUR_MENU.get(), id);
        this.access = access;
        this.station = station;
        inputs = station == null ? new SimpleContainer(4) : station.inputs;
        addDataSlot(tab);
        addInput(0, 14, stack -> stack.getItem() instanceof InsectArmour.Piece);
        addInput(1, 51, stack -> InsectArmour.UPGRADES.stream().anyMatch(step -> step.first().accepts(stack)));
        addInput(2, 76, stack -> InsectArmour.UPGRADES.stream().anyMatch(step -> step.second().accepts(stack)));
        addSlot(new Slot(preview, 0, 143, 29) {
            @Override public boolean isActive() { return !traits(); }
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) {
                return isActive() && hasItem() && stillValid(player) && ready() != null;
            }
            @Override public void onTake(Player player, ItemStack result) {
                var step = ready();
                if (step == null) return;
                inputs.removeItem(0, 1);
                inputs.removeItem(1, step.first().count());
                inputs.removeItem(2, step.second().count());
                access.execute((level, pos) -> level.levelEvent(LevelEvent.SOUND_SMITHING_TABLE_USED, pos, 0));
            }
        });
        addInput(3, 68, stack -> stack.getItem() instanceof ArmourTrait.Module);
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++)
                addSlot(new Slot(inventory, 9 + row * 9 + column, 8 + column * 18, 130 + row * 18));
        }
        for (int column = 0; column < 9; column++)
            addSlot(new Slot(inventory, column, 8 + column * 18, 188));
        inputs.addListener(this);
        containerChanged(inputs);
    }

    private void addInput(int inputIndex, int x, Predicate<ItemStack> accepts) {
        addSlot(new Slot(inputs, inputIndex, x, 29) {
            @Override public boolean isActive() { return inputIndex == 0 || (inputIndex == 3) == traits(); }
            @Override public boolean mayPickup(Player player) { return isActive(); }
            @Override public boolean mayPlace(ItemStack stack) { return isActive() && accepts.test(stack); }
        });
    }

    public boolean traits() { return tab.get() == 1; }
    public ItemStack armour() { return inputs.getItem(0); }
    public ArmourTrait module() {
        return inputs.getItem(3).getItem() instanceof ArmourTrait.Module item ? item.trait : null;
    }

    @Override public boolean clickMenuButton(Player player, int command) {
        if (!stillValid(player)) return false;
        if (command == 0 || command == 1) {
            tab.set(command);
            return true;
        }
        if (!traits() || player.isSpectator() || player.level().isClientSide) return false;
        boolean remove = command >= REMOVE;
        int index = command - (remove ? REMOVE : APPLY);
        var traits = ArmourTrait.values();
        if (index < 0 || index >= traits.length) return false;
        var trait = traits[index];
        var piece = armour();
        if (remove) {
            if (!inputs.getItem(3).isEmpty() || !trait.installed(piece)) return false;
            int remaining = ArmourTrait.mask(piece) & ~trait.bit;
            if (remaining == 0) piece.remove(ArmourTrait.MASK.get());
            else piece.set(ArmourTrait.MASK.get(), remaining);
            inputs.setItem(3, new ItemStack(trait.item()));
        } else {
            if (module() != trait || trait.problem(piece) != null) return false;
            piece.set(ArmourTrait.MASK.get(), ArmourTrait.mask(piece) | trait.bit);
            inputs.removeItem(3, 1);
        }
        access.execute((level, pos) -> level.levelEvent(LevelEvent.SOUND_SMITHING_TABLE_USED, pos, 0));
        broadcastChanges();
        return true;
    }

    public InsectArmour.Upgrade upgrade() {
        return InsectArmour.upgrade(inputs.getItem(0));
    }

    private InsectArmour.Upgrade ready() {
        var step = upgrade();
        return step != null && step.ready(inputs.getItem(1), inputs.getItem(2)) ? step : null;
    }

    @Override public void containerChanged(Container container) {
        var step = ready();
        preview.setItem(0, step == null ? ItemStack.EMPTY : inputs.getItem(0).transmuteCopy(step.output().get(), 1));
    }

    @Override public boolean stillValid(Player player) {
        return station == null || (!station.isRemoved() && stillValid(access, player, BugsAndBiomes.ARMOUR_STATION.get()));
    }

    @Override public void removed(Player player) {
        inputs.removeListener(this);
        super.removed(player);
    }

    @Override public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != preview && super.canTakeItemForPickAll(stack, slot);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        var slot = getSlot(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var original = stack.copy();
        if (index < PLAYER_START) {
            if (!moveItemStackTo(stack, PLAYER_START, slots.size(), true)) return ItemStack.EMPTY;
        } else if (traits() && stack.getItem() instanceof ArmourTrait.Module) {
            if (!moveItemStackTo(stack, MODULE, MODULE + 1, false)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, 0, traits() ? 1 : RESULT, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, original);
        return original;
    }
}
