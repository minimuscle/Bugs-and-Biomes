package bugsandbiomes.entity;

import net.minecraft.nbt.CompoundTag;

/** A zero timer still identifies a player release for population limits. */
public final class BugRelease {
    public interface Tracked {
        BugRelease releaseState();
    }

    private static final String KEY = "ReleaseGraceTicks";
    private static final int GRACE = 60 * 20;
    private int remaining = -1;

    public boolean released() { return remaining >= 0; }
    public boolean protectedNow() { return remaining > 0; }
    public void protect() { remaining = GRACE; }
    public void tickOutside() {
        if (remaining > 0) remaining--;
    }

    public void save(CompoundTag tag) {
        tag.putInt(KEY, remaining);
    }

    public CompoundTag load(CompoundTag tag) {
        remaining = tag.contains(KEY) ? Math.clamp(tag.getInt(KEY), -1, GRACE) : -1;
        // Older releases used vanilla permanent persistence. Preserve name tags and wild mobs.
        if (!tag.contains(KEY) && tag.contains("NaturalSpawn") && !tag.getBoolean("NaturalSpawn")
                && tag.getBoolean("PersistenceRequired")) {
            protect();
            if (tag.contains("CustomName")) return tag;
            tag = tag.copy();
            tag.putBoolean("PersistenceRequired",false);
        }
        return tag;
    }
}
