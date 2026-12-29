package bugsandbiomes.exhibit;

import bugsandbiomes.SpeciesProfile;
import bugsandbiomes.entity.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.*;

public final class Exhibits extends SavedData {
    private static final int LIMIT = 16384;
    private static final Factory<Exhibits> FACTORY = new Factory<>(Exhibits::new, Exhibits::load);
    private final Map<BlockPos,Room> cores = new HashMap<>();
    private final Map<BlockPos,Room> interior = new HashMap<>();
    private final Map<UUID,Room> members = new HashMap<>();

    public static Exhibits get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY,"bugsandbiomes_exhibits");
    }

    public static final class Room {
        final BlockPos core;
        String name = "Living Exhibit";
        Set<BlockPos> cells = Set.of();
        final Map<UUID,String> residents = new HashMap<>();
        final Map<UUID,Vec3> safe = new HashMap<>();
        Room(BlockPos core) { this.core = core.immutable(); }
        public int capacity() { return Math.clamp(cells.size()/8,1,128); }
        public int size() { return residents.size(); }
        public int volume() { return cells.size(); }
    }

    public Room at(BlockPos pos) { return interior.get(pos); }
    public Room core(BlockPos pos) { return cores.get(pos); }

    public void remove(BlockPos pos) {
        Room room = cores.remove(pos);
        if (room == null) return;
        room.cells.forEach(interior::remove);
        room.residents.keySet().forEach(members::remove);
        setDirty();
    }

    private static boolean wall(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        Block block = state.getBlock();
        return block == ExhibitBlock.MESH.get() || block instanceof DoorBlock || block instanceof FenceGateBlock || block instanceof TrapDoorBlock
                || state.isCollisionShapeFullBlock(level,pos);
    }

    public record Result(String error, BlockPos problem) {
        public boolean valid() { return error.isEmpty(); }
    }

    // Only commit a complete scan. An open wall never erases the last safe boundary.
    public Result scan(ServerLevel level, BlockPos core) {
        if (!level.hasChunkAt(core)) return new Result("Core chunk unloaded",core);
        if (!level.getBlockState(core).is(ExhibitBlock.CORE.get())) return new Result("Missing core",core);
        Room old = cores.get(core);
        BlockPos start = core.above();
        if (level.isOutsideBuildHeight(start) || wall(level,start)) return new Result("Clear the space above the core",start);
        var queue = new ArrayDeque<BlockPos>();
        var visited = new HashSet<BlockPos>();
        var cells = new LinkedHashSet<BlockPos>();
        queue.add(start);
        visited.add(start);
        BlockPos gap = null;
        while (!queue.isEmpty()) {
            BlockPos pos = queue.removeFirst();
            if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos))
                return new Result("Enclosure incomplete",gap == null ? pos : gap);
            if (!level.hasChunkAt(pos))
                return new Result("Open area or unloaded chunks",gap == null ? pos : gap);
            if (wall(level,pos)) continue;
            // A clear column to the world ceiling cannot be an enclosed exhibit.
            if (pos.getY() >= level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,pos.getX(),pos.getZ())) {
                BlockPos opening = pos;
                while (old!=null && old.cells.contains(opening)) opening=opening.above();
                return new Result("Enclosure incomplete",gap == null ? opening : gap);
            }
            if (gap == null && old != null && !old.cells.contains(pos)) gap = pos;
            Room other = interior.get(pos);
            if (other != null && other != old) return new Result("Overlaps another enclosure",pos);
            cells.add(pos);
            if (cells.size() > LIMIT)
                return new Result("Open or over 16,384 blocks",gap == null ? pos : gap);
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (visited.add(next)) queue.addLast(next);
            }
        }

        Room room = old == null ? new Room(core) : old;
        if (!cells.equals(room.cells)) {
            // A replacement core must count already released bugs, too.
            for (var entity : level.getAllEntities()) {
                if (!(entity instanceof BugRelease.Tracked tracked) || !tracked.releaseState().released()
                        || !(entity instanceof Mob bug) || !bug.isAlive()
                        || members.containsKey(bug.getUUID()) || !cells.contains(bug.blockPosition())) continue;
                join(room,bug);
            }
            room.cells.forEach(interior::remove);
            room.cells = cells;
            cores.put(room.core,room);
            cells.forEach(pos -> interior.put(pos,room));
            setDirty();
        }
        return new Result("",null);
    }

    public boolean release(ServerLevel level, Mob bug, Player player) {
        Room room = at(bug.blockPosition());
        if (room != null) {
            var result = scan(level,room.core);
            String reason = !result.valid() ? result.error() : at(bug.blockPosition()) != room
                    ? "Outside the rescanned area" : room.size() >= room.capacity() ? "Enclosure full" : null;
            if (reason != null) {
                if (player != null) player.displayClientMessage(Component.literal(reason),true);
                return false;
            }
        }
        if (!(bug instanceof BugRelease.Tracked tracked)) return false;
        tracked.releaseState().protect();
        if (!level.addFreshEntity(bug)) return false;
        if (room != null) join(room,bug);
        return true;
    }

    private void join(Room room, Mob bug) {
        ((BugRelease.Tracked)bug).releaseState().protect();
        room.residents.put(bug.getUUID(),SpeciesProfile.of(bug.getType()).id());
        room.safe.put(bug.getUUID(),bug.position());
        members.put(bug.getUUID(),room);
        setDirty();
    }

    public static void travel(net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent event) {
        var entity=event.getEntity();
        if ((entity instanceof BeetleEntity || entity instanceof ButterflyEntity)
                && entity.level() instanceof ServerLevel level && get(level).members.containsKey(entity.getUUID()))
            event.setCanceled(true);
    }

    public static void leave(EntityLeaveLevelEvent event) {
        var entity = event.getEntity();
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(entity instanceof BeetleEntity || entity instanceof ButterflyEntity)
                || entity.getRemovalReason()==null || !entity.getRemovalReason().shouldDestroy()) return;
        var exhibits = get(level);
        UUID id = entity.getUUID();
        Room room = exhibits.members.remove(id);
        if (room != null) {
            room.residents.remove(id);
            room.safe.remove(id);
            exhibits.setDirty();
        }
    }

    public static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob bug) || !(bug instanceof BugRelease.Tracked tracked)
                || !tracked.releaseState().released() || !(bug.level() instanceof ServerLevel level)) return;
        var exhibits = get(level);
        UUID id = bug.getUUID();
        var room = exhibits.members.get(id);
        if (room == null) {
            tracked.releaseState().tickOutside();
            return;
        }
        if (exhibits.at(bug.blockPosition()) != room) {
            Vec3 destination = room.safe.get(id);
            if (destination == null || !room.cells.contains(BlockPos.containing(destination))
                    || !level.noCollision(bug,bug.getBoundingBox().move(destination.subtract(bug.position())))) {
                destination = null;
                for (var cell : room.cells) {
                    if (!level.hasChunkAt(cell)) continue;
                    var point = Vec3.atBottomCenterOf(cell);
                    if (level.noCollision(bug,bug.getBoundingBox().move(point.subtract(bug.position())))) {
                        destination = point;
                        break;
                    }
                }
            }
            if (destination != null) bug.teleportTo(destination.x,destination.y,destination.z);
            bug.getNavigation().stop();
            bug.setDeltaMovement(Vec3.ZERO);
            return;
        }
        room.safe.put(id,bug.position());
        if ((bug.tickCount + bug.getId()) % 80 == 0 && bug.getRandom().nextInt(3)==0)
            ExhibitBlock.visit(level,bug,room);
    }

    @Override public CompoundTag save(CompoundTag data, HolderLookup.Provider registries) {
        ListTag rooms = new ListTag();
        for (Room room : cores.values()) {
            var entry = new CompoundTag();
            entry.putLong("core",room.core.asLong());
            entry.putString("name",room.name);
            entry.putLongArray("cells",room.cells.stream().mapToLong(BlockPos::asLong).toArray());
            var residents = new CompoundTag();
            room.residents.forEach((id,species) -> residents.putString(id.toString(),species));
            entry.put("residents",residents);
            rooms.add(entry);
        }
        data.put("rooms",rooms);
        return data;
    }

    public static Exhibits load(CompoundTag data, HolderLookup.Provider registries) {
        var exhibits = new Exhibits();
        for (var tag : data.getList("rooms",Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag)tag;
            Room room = new Room(BlockPos.of(entry.getLong("core")));
            room.name = entry.getString("name");
            room.cells = new LinkedHashSet<>();
            for (long cell : entry.getLongArray("cells")) {
                var pos = BlockPos.of(cell);
                room.cells.add(pos);
                exhibits.interior.put(pos,room);
            }
            var residents = entry.getCompound("residents");
            for (String key : residents.getAllKeys()) {
                var id = UUID.fromString(key);
                room.residents.put(id,residents.getString(key));
                exhibits.members.put(id,room);
            }
            exhibits.cores.put(room.core,room);
        }
        return exhibits;
    }
}
