package bugsandbiomes.screen;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.Research;
import bugsandbiomes.Dissection;
import bugsandbiomes.block.ExaminationTable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import static bugsandbiomes.block.ExaminationTable.*;

public final class ExaminationMenu extends AbstractContainerMenu {
    private final Container table;
    private final Player reader;
    private final SimpleContainerData data = new SimpleContainerData(6);
    public final boolean dissection;
    private int pending = -1;
    private ItemStack pendingStack = ItemStack.EMPTY;

    public static ExaminationMenu dissectionMenu(int id, Inventory inventory) {
        return new ExaminationMenu(id, inventory, new SimpleContainer(SIZE + 2));
    }

    public ExaminationMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(SIZE));
    }

    public ExaminationMenu(int id, Inventory inventory, Container table) {
        super(table.getContainerSize() > SIZE ? BugsAndBiomes.DISSECTION_MENU.get() : BugsAndBiomes.TABLE_MENU.get(), id);
        dissection = table.getContainerSize() > SIZE;
        this.table = table;
        this.reader = inventory.player;
        for (int index = 0; index < table.getContainerSize(); index++) {
            int slot = index;
            int x = slot == INPUT ? 46 : slot >= OUTPUT ? 216 : 15;
            int y = slot == INPUT ? 24 : slot >= OUTPUT ? 155 + (slot - OUTPUT) * 19 : 36 + slot * 24;
            addSlot(new Slot(table, slot, x, y) {
                @Override public boolean mayPlace(ItemStack stack) { return ExaminationTable.accepts(slot, stack, dissection); }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, 9 + row * 9 + col, 44 + col * 18, 154 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 44 + col * 18, 212));
        addDataSlots(data);
    }

    public ItemStack input() { return table.getItem(INPUT); }
    public ItemStack specimen() { return Dissection.original(input()); }
    public boolean needsConfirm(int mode) {
        return dissection && (mode == Research.AUTOMATIC || !Dissection.prepared(input()));
    }
    public boolean yieldFits() {
        for (int slot = 0; slot < Dissection.outputs(Research.path(specimen())); slot++) {
            ItemStack existing = table.getItem(OUTPUT + slot);
            if (!existing.isEmpty() && (!ItemStack.isSameItemSameComponents(existing, reward(slot))
                    || existing.getCount() >= existing.getMaxStackSize())) return false;
        }
        return true;
    }
    public ItemStack reward(int slot) { return Dissection.reward(Research.path(specimen()), slot); }
    public bugsandbiomes.SpeciesProfile profile() { return bugsandbiomes.SpeciesProfile.ALL.get(Research.path(specimen())); }
    public boolean butterfly() { return profile() != null && profile().broadWings(); }
    public record Warning(String title, String instruction) {}

    public Warning warning(int mode, int region) {
        if (specimen().isEmpty()) return null;
        if ((flags() & Research.OBSERVED) == 0) {
            if (!dissection) return new Warning("Observation required", "Spyglass or goggles");
            int count = data.get(4);
            return count == 0 ? new Warning("Examination required", "Examine all 4 features")
                    : new Warning("Exam incomplete", count + "/4 features examined");
        }
        boolean automatic = mode == Research.AUTOMATIC;
        if (dissection && !yieldFits()) return new Warning("Output full", "Collect your materials");
        if (!dissection && automatic && flags() == Research.COMPLETE
                && !table.getItem(OUTPUT).isEmpty()) return new Warning("Output full", "Collect the specimen");
        if (runningMode() != 0 && !automatic) region = data.get(5);
        for (int index = 0; index < 4; index++) {
            if ((automatic || region == index) && (flags() & 1 << index) == 0 && !getSlot(index).hasItem())
                return new Warning("Tool required", "Insert " + toolName(index));
        }
        return null;
    }

    private static final String[] EXAM_TOOLS = {"Magnifier", "Calipers", "Fine Brush", "Microscope"};
    private static final String[] INSTRUMENTS = {"Scalpel", "Forceps", "Scissors", "Probe"};

    public String toolName(int index) {
        return dissection ? INSTRUMENTS[index] : EXAM_TOOLS[index];
    }

    public int flags() { return data.get(0); }
    public int points() { return data.get(1); }
    public int level() { return Research.level(points()); }
    public int runningMode() { return data.get(2); }
    public int progress() { return data.get(3); }

    @Override public void broadcastChanges() {
        if (table instanceof ExaminationTable station) {
            var journal = Research.journal(reader);
            int flags = journal.getInt(Research.path(specimen()));
            data.set(4, Integer.bitCount(flags & 15));
            data.set(5, station.activeFeature());
            if (dissection) flags = (flags == Research.COMPLETE ? Research.OBSERVED : 0) | Dissection.progress(input());
            data.set(0, flags);
            data.set(1, Research.points(journal));
            data.set(2, station.runningMode());
            data.set(3, station.progress);
        }
        super.broadcastChanges();
    }

    @Override public boolean clickMenuButton(Player player, int command) {
        if (player != reader || !(player instanceof ServerPlayer server) || player.isSpectator()
                || !stillValid(player) || !(table instanceof ExaminationTable station)) return false;
        if (dissection && command >= 65 && command < 113) {
            pending = command - 65;
            pendingStack = input().copy();
            return true;
        }
        boolean confirmed = pending == command && ItemStack.matches(pendingStack, input());
        pending = -1;
        if (command != 64 && needsConfirm(command / 16) && !confirmed) return false;
        return station.request(server, command);
    }

    @Override public boolean stillValid(Player player) { return table.stillValid(player); }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack original = stack.copy();
        if (index < table.getContainerSize() ? !moveItemStackTo(stack, table.getContainerSize(), slots.size(), true)
                : !moveItemStackTo(stack, 0, OUTPUT, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
