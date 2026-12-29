package bugsandbiomes;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** One observation flag plus four independent examination flags per species. */
public final class Research {
    public static final int OBSERVED = 16;
    public static final int COMPLETE = 31;
    public static final int AUTOMATIC = 2;
    public static final int[] REQUIRED_LEVEL = {0, 3, 5};
    public static final int MAX_LEVEL = 5;
    public static final int FINDINGS_PER_LEVEL = 8;
    public static final int GOAL = MAX_LEVEL * FINDINGS_PER_LEVEL;
    public static final List<String> BUTTERFLIES = SpeciesProfile.ALL.values().stream()
            .filter(bug -> bug.group().equals("Butterflies")).map(SpeciesProfile::id).toList();

    private Research() {}

    public static String path(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
    }

    public static CompoundTag journal(Player player) {
        CompoundTag root = player.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!persisted.contains("bugsandbiomes:research")) persisted.put("bugsandbiomes:research", new CompoundTag());
        return persisted.getCompound("bugsandbiomes:research");
    }

    public static int points(CompoundTag journal) {
        int points = 0;
        for (String species : journal.getAllKeys()) {
            points += Integer.bitCount(journal.getInt(species) & 15);
        }
        for (String species : journal.getCompound("Dissections").getAllKeys()) {
            points += Integer.bitCount(Dissection.findings(journal, species));
        }
        return points;
    }

    public static int level(int points) {
        return Math.min(MAX_LEVEL, points / FINDINGS_PER_LEVEL);
    }

    public static String feature(boolean butterfly, int index) {
        return switch (index) {
            case 0 -> butterfly ? "Wing patterns" : "Shell markings";
            case 1 -> butterfly ? "Wingspan" : "Body length";
            case 2 -> "Leg response";
            default -> butterfly ? "Wing scales" : "Shell texture";
        };
    }
}
