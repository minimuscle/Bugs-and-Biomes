package bugsandbiomes.block;

import bugsandbiomes.village.Cottage;
import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.Research;
import bugsandbiomes.Dissection;
import bugsandbiomes.item.BugItem;
import bugsandbiomes.item.ResearchTool;
import bugsandbiomes.screen.ExaminationMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;

public final class ExaminationTable extends BaseContainerBlockEntity implements WorldlyContainer {
    public static final int INPUT = 4, OUTPUT = 5, SIZE = 6;
    public final boolean dissection;
    private NonNullList<ItemStack> items;
    private UUID owner;
    private String cottage = "";
    private String specimen = "";
    private int mode, feature, elapsed;
    public int progress;

    public ExaminationTable(BlockPos pos, BlockState state) {
        super(BugsAndBiomes.TABLE_ENTITY.get(), pos, state);
        dissection = state.is(BugsAndBiomes.DISSECTION.get());
        items = NonNullList.withSize(dissection ? SIZE + 2 : SIZE, ItemStack.EMPTY);
    }

    @Override protected NonNullList<ItemStack> getItems() { return items; }
    @Override protected void setItems(NonNullList<ItemStack> stacks) { items = stacks; }
    @Override public int getContainerSize() { return items.size(); }
    @Override protected Component getDefaultName() { return getBlockState().getBlock().getName(); }
    @Override protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new ExaminationMenu(id, inventory, this);
    }

    public static boolean accepts(int slot, ItemStack stack, boolean dissection) {
        if (slot == INPUT) return Dissection.original(stack).getItem() instanceof BugItem && (dissection || !Dissection.prepared(stack));
        return stack.getItem() instanceof ResearchTool tool && tool.dissection == dissection && slot == tool.type;
    }

    @Override public boolean canPlaceItem(int slot, ItemStack stack) { return accepts(slot, stack, dissection); }
    @Override public int[] getSlotsForFace(Direction side) {
        return switch (side) {
            case UP -> new int[]{INPUT};
            case DOWN -> dissection ? new int[]{OUTPUT, OUTPUT + 1, OUTPUT + 2} : new int[]{OUTPUT};
            default -> new int[]{0, 1, 2, 3};
        };
    }
    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return canPlaceItem(slot, stack);
    }
    @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot >= OUTPUT;
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        if (!cottage.isEmpty()) tag.putString("VillageCottage",cottage);
        ContainerHelper.saveAllItems(tag, items, provider);
        if (owner != null) {
            tag.putUUID("Researcher", owner);
            tag.putString("Specimen", specimen);
            tag.putInt("Mode", mode);
            tag.putInt("Feature", feature);
            tag.putInt("Elapsed", elapsed);
        }
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        cottage = tag.getString("VillageCottage");
        items.clear();
        ContainerHelper.loadAllItems(tag, items, provider);
        owner = tag.hasUUID("Researcher") ? tag.getUUID("Researcher") : null;
        specimen = tag.getString("Specimen");
        // Older saves used mode 3 for continuous processing.
        mode = Math.min(tag.getInt("Mode") & 3, Research.AUTOMATIC);
        feature = tag.getInt("Feature") & 3;
        elapsed = tag.getInt("Elapsed");
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        ContainerHelper.saveAllItems(tag, items, provider);
        return tag;
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override public void setChanged() {
        super.setChanged();
        if (level instanceof ServerLevel server) server.getChunkSource().blockChanged(worldPosition);
    }

    public int activeFeature() { return feature; }
    public int runningMode() { return owner == null ? 0 : mode + 1; }

    private void stop() {
        owner = null;
        progress = elapsed = 0;
        setChanged();
    }

    public boolean request(ServerPlayer player, int command) {
        if (command == 64) {
            stop();
            return true;
        }
        if (command < 0 || command >= Research.REQUIRED_LEVEL.length * 16 || owner != null) return false;
        String path = Research.path(Dissection.original(getItem(INPUT)));
        CompoundTag journal = Research.journal(player);
        int expertise = Research.level(Research.points(journal));
        int flags = journal.getInt(path);
        int requested = command / 16;
        int region = command / 4 % 4;
        if (expertise < Research.REQUIRED_LEVEL[requested]) return false;
        if (dissection) {
            if (!ready(journal, path)) return false;
            flags = Dissection.progress(getItem(INPUT));
            for (int i = 0; i < 4; i++) {
                if ((requested == Research.AUTOMATIC || region == i) && (flags & 1 << i) == 0
                        && !canPlaceItem(i, getItem(i))) return false;
            }
        } else if (getItem(INPUT).isEmpty() ? requested != Research.AUTOMATIC : (flags & Research.OBSERVED) == 0) return false;
        if (requested == 0 && region != command % 4) return false;
        if (requested != Research.AUTOMATIC && (flags & 1 << region) != 0) return false;
        if (dissection && !Dissection.prepared(getItem(INPUT))) setItem(INPUT, Dissection.tray(getItem(INPUT), 0));
        mode = requested;
        feature = region;
        owner = player.getUUID();
        specimen = path;
        elapsed = progress = 0;
        setChanged();
        return true;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, ExaminationTable table) {
        if (state.getValue(ExaminationBlock.PART) == ChestType.SINGLE && level.getGameTime() % 20 == 0)
            ExaminationBlock.expandLegacy(level, pos, state);
        if (!table.cottage.isEmpty() && !table.dissection && level instanceof ServerLevel server
                && state.getValue(ExaminationBlock.PART)==ChestType.LEFT && level.getGameTime()%10==0
                && Cottage.ready(server,pos,state.getValue(ExaminationBlock.FACING))) {
            String style=table.cottage;
            table.cottage="";
            table.setChanged();
            Cottage.furnish(server,pos,state.getValue(ExaminationBlock.FACING),style);
        }
        if (table.owner == null || !(level instanceof ServerLevel server)) return;
        ServerPlayer researcher = server.getServer().getPlayerList().getPlayer(table.owner);
        if (researcher == null || level.hasNeighborSignal(pos)
                || state.getValue(ExaminationBlock.PART) == ChestType.LEFT && level.hasNeighborSignal(ExaminationBlock.partner(pos, state))) return;
        table.advance(server, researcher);
    }

    private boolean ready(CompoundTag journal, String path) {
        if (journal.getInt(path) != Research.COMPLETE || !canPlaceItem(INPUT, getItem(INPUT))) return false;
        for (int slot = 0; slot < Dissection.outputs(path); slot++) {
            ItemStack existing = getItem(OUTPUT + slot);
            ItemStack reward = Dissection.reward(path, slot);
            if (!existing.isEmpty() && (!ItemStack.isSameItemSameComponents(existing, reward)
                    || existing.getCount() >= existing.getMaxStackSize())) return false;
        }
        return true;
    }

    private void finishDissection(String path, ServerPlayer player) {
        var gear = bugsandbiomes.item.FieldGear.forSpecies(path);
        if (gear != null) player.awardRecipesByKey(java.util.List.of(BugsAndBiomes.id(gear.id)));
        for (int slot = 0; slot < Dissection.outputs(path); slot++) {
            ItemStack existing = getItem(OUTPUT + slot);
            if (slot == 2 && level.random.nextInt(4) != 0) continue;
            if (existing.isEmpty()) setItem(OUTPUT + slot, Dissection.reward(path, slot));
            else existing.grow(1);
        }
        setItem(INPUT, ItemStack.EMPTY);
    }

    void advance(ServerLevel server, ServerPlayer player) {
        String path = Research.path(Dissection.original(getItem(INPUT)));
        if (!path.equals(specimen)) {
            if (mode != Research.AUTOMATIC) { stop(); return; }
            elapsed = progress = 0;
            specimen = path;
        }
        if (getItem(INPUT).isEmpty()) return;
        CompoundTag journal = Research.journal(player);
        int flags = journal.getInt(path);
        int expertise = Research.level(Research.points(journal));
        if (expertise < Research.REQUIRED_LEVEL[mode]) { stop(); return; }
        if (dissection) {
            if (!ready(journal, path)) return;
            if (!Dissection.prepared(getItem(INPUT))) {
                if (mode != Research.AUTOMATIC) { stop(); return; }
                for (int i = 0; i < 4; i++) if (!canPlaceItem(i, getItem(i))) return;
                setItem(INPUT, Dissection.tray(getItem(INPUT), 0));
            }
            flags = Research.OBSERVED | Dissection.progress(getItem(INPUT));
        }
        if ((flags & Research.OBSERVED) == 0) return;
        if (flags == Research.COMPLETE) {
            if (dissection || mode != Research.AUTOMATIC) stop();
            else if (getItem(OUTPUT).isEmpty()) setItem(OUTPUT, removeItem(INPUT, 1));
            return;
        }
        if (mode == Research.AUTOMATIC) {
            int next = Integer.numberOfTrailingZeros(~flags);
            if (next != feature) elapsed = progress = 0;
            feature = next;
        }
        if ((flags & 1 << feature) != 0) { stop(); return; }
        ItemStack stack = getItem(feature);
        if (!(stack.getItem() instanceof ResearchTool tool) || tool.type != feature || tool.dissection != dissection) return;
        progress = ++elapsed * 100 / tool.material.ticks;
        if (elapsed < tool.material.ticks) return;
        if (dissection) {
            Dissection.record(journal, path, feature);
            int completed = (flags & Dissection.DONE) | 1 << feature;
            if (completed == Dissection.DONE) finishDissection(path, player);
            else setItem(INPUT, Dissection.tray(Dissection.original(getItem(INPUT)), completed));
        } else journal.putInt(path, flags | 1 << feature);
        if (!player.isCreative()) stack.hurtAndBreak(1, server, player, item -> {});
        server.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, .7f, 1.2f);
        elapsed = progress = 0;
        setChanged();
        if (mode != Research.AUTOMATIC) stop();
    }
}
