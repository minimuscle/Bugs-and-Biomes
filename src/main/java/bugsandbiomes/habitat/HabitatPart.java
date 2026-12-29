package bugsandbiomes.habitat;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.WildSpawns;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;

public final class HabitatPart extends BlockEntity {
    public Habitat kind;
    public Rotation rotation = Rotation.NONE;
    public BlockPos local = BlockPos.ZERO, root = BlockPos.ZERO;
    public BlockState original = Blocks.AIR.defaultBlockState();
    boolean removing;
    private long expires;
    private static final Map<ServerLevel,Set<BlockPos>> LOADED = new WeakHashMap<>();

    public HabitatPart(BlockPos pos, BlockState state) { super(BugsAndBiomes.HABITAT_ENTITY.get(),pos,state); }

    void init(Hammer.Plan plan, Habitat.Cell cell, BlockState state) {
        kind=plan.kind();
        rotation=plan.rotation();
        root=plan.root();
        local=cell.local();
        original=state;
        setChanged();
    }

    @Override public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server && getBlockState().getValue(HabitatBlock.ROOT))
            LOADED.computeIfAbsent(server,key -> new HashSet<>()).add(worldPosition);
    }
    @Override public void setRemoved() {
        if (level instanceof ServerLevel server && LOADED.containsKey(server)) LOADED.get(server).remove(worldPosition);
        super.setRemoved();
    }

    public int remaining() { return (int)Math.max(0, expires-level.getGameTime()); }

    public boolean suppressed(ServerLevel server) {
        for (var pos : LOADED.getOrDefault(server,Set.of())) {
            if (root.equals(pos) || !pos.closerThan(root, 64) || !server.hasChunkAt(pos)
                    || !server.shouldTickBlocksAt(new net.minecraft.world.level.ChunkPos(pos).toLong())) continue;
            if (server.getBlockEntity(pos) instanceof HabitatPart other && other.kind==kind &&
                    (other.remaining()>0 && remaining()==0 || (other.remaining()>0)==(remaining()>0) && pos.compareTo(root)<0))
                return true;
        }
        return false;
    }

    void boost(Player player, ItemStack stack) {
        if (remaining()>0) {
            player.displayClientMessage(Component.literal("Already boosted · " + (remaining()+19)/20 + "s left"),true);
            return;
        }
        expires = level.getGameTime()+24000;
        if (!player.isCreative()) {
            stack.shrink(1);
            if (kind.booster==Items.HONEY_BOTTLE) player.getInventory().placeItemBackInInventory(new ItemStack(Items.GLASS_BOTTLE));
        }
        setChanged();
        player.displayClientMessage(Component.literal(kind.title+" · +50% attraction for 20 minutes"),true);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, HabitatPart part) {
        if (!(level instanceof ServerLevel server) || part.kind == null) return;
        boolean active = part.kind.active(level.getDayTime());
        if (part.kind == Habitat.SHEET && state.getValue(HabitatBlock.LIT) != active)
            level.setBlock(pos,state.setValue(HabitatBlock.LIT,active),Block.UPDATE_CLIENTS);
        if (!active) return;
        long phase = Math.floorMod(level.getGameTime()+pos.asLong(),80);
        if (phase!=0 && phase!=40 && !(phase==20 && part.remaining()>0)) return;
        if (!server.hasChunksAt(pos.offset(-5,0,-5),pos.offset(5,0,5)) || part.suppressed(server)) return;
        WildSpawns.attract(server,part);
    }

    // Mark all pieces before replacing any of them, so onRemove cannot dismantle twice.
    public void dismantle(ServerLevel server, BlockPos broken) {
        List<HabitatPart> parts = new ArrayList<>();
        for (var cell : kind.cells) {
            var pos = kind.world(root,rotation,cell);
            var part = pos.equals(worldPosition) ? this :
                    server.getBlockEntity(pos) instanceof HabitatPart other ? other : null;
            if (part == null || !root.equals(part.root) || kind!=part.kind) continue;
            part.removing=true;
            parts.add(part);
        }
        for (var part : parts) {
            var pos = part.worldPosition;
            if (!pos.equals(broken)) server.setBlock(pos,broken==null ? part.original : Blocks.AIR.defaultBlockState(),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            if (broken!=null && !part.original.isAir() && !part.original.is(Blocks.WATER)) {
                var block=part.original.getBlock();
                if (block instanceof FlowerPotBlock flower) {
                    Block.popResource(server,root,new ItemStack(Items.FLOWER_POT));
                    block=flower.getPotted();
                }
                Block.popResource(server,root,new ItemStack(block));
            }
        }
        for (var part : parts) server.updateNeighborsAt(part.worldPosition,part.original.getBlock());
        server.playSound(null,root,SoundEvents.WOOD_BREAK,SoundSource.BLOCKS,1,1);
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag,provider);
        if (kind==null) return;
        tag.putString("Kind",kind.name());
        tag.putString("Rotation",rotation.name());
        tag.putLong("Root",root.asLong());
        tag.putLong("Expires",expires);
        tag.put("Original",NbtUtils.writeBlockState(original));
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag,provider);
        if (!tag.contains("Kind")) return;
        kind=Habitat.valueOf(tag.getString("Kind"));
        rotation=Rotation.valueOf(tag.getString("Rotation"));
        root=BlockPos.of(tag.getLong("Root"));
        local=worldPosition.subtract(root).rotate(Rotation.values()[(4-rotation.ordinal())%4]).offset(kind.anchor);
        expires=tag.getLong("Expires");
        original=NbtUtils.readBlockState(provider.lookupOrThrow(Registries.BLOCK),tag.getCompound("Original"));
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider provider) { return saveWithoutMetadata(provider); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
