package bugsandbiomes;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** The tray carries the current specimen's findings, independently of permanent player research. */
public final class Dissection {
    public static final int DONE = 15;
    public static final String[] TOOLS = {"scalpel", "forceps", "dissection_scissors", "probe"};
    public static final String[] DROPS = {"wing_scales", "pigment", "chitin", "shell_fragment"};

    private Dissection() {}

    public static boolean prepared(ItemStack stack) {
        return stack.is(BugsAndBiomes.PREPARED.get());
    }

    private static CompoundTag data(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    public static ItemStack original(ItemStack stack) {
        if (!prepared(stack)) return stack;
        String path = data(stack).getString("Species");
        if (!SpeciesProfile.ALL.containsKey(path)) return ItemStack.EMPTY;
        return BuiltInRegistries.ITEM.get(BugsAndBiomes.id(path)).getDefaultInstance();
    }

    public static int progress(ItemStack stack) {
        return prepared(stack) ? data(stack).getInt("Findings") & DONE : 0;
    }

    public static ItemStack tray(ItemStack original, int flags) {
        ItemStack result = new ItemStack(BugsAndBiomes.PREPARED.get());
        CompoundTag tag = new CompoundTag();
        tag.putString("Species", Research.path(original));
        tag.putInt("Findings", flags);
        result.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        result.set(DataComponents.CUSTOM_NAME, Component.translatable("item.bugsandbiomes.prepared_specimen")
                .append(" - ").append(original.getItem().getDescription()).append(" (" + Integer.bitCount(flags) + "/4)"));
        return result;
    }

    public static int outputs(String species) {
        return bugsandbiomes.item.FieldGear.forSpecies(species) == null ? 2 : 3;
    }

    public static ItemStack reward(String species, int slot) {
        if (slot == 2) {
            var gear = bugsandbiomes.item.FieldGear.forSpecies(species);
            return gear == null ? ItemStack.EMPTY : gear.component();
        }
        var profile = SpeciesProfile.ALL.get(species);
        return profile == null ? ItemStack.EMPTY :
                BuiltInRegistries.ITEM.get(BugsAndBiomes.id(profile.drops().get(slot))).getDefaultInstance();
    }

    public static ItemStack reward(boolean butterfly, int slot) {
        return BuiltInRegistries.ITEM.get(BugsAndBiomes.id(DROPS[(butterfly ? 0 : 2) + slot])).getDefaultInstance();
    }

    public static int findings(CompoundTag journal, String species) {
        return journal.getCompound("Dissections").getInt(species) & DONE;
    }

    public static void record(CompoundTag journal, String species, int feature) {
        CompoundTag entries = journal.getCompound("Dissections");
        entries.putInt(species, findings(journal, species) | 1 << feature);
        journal.put("Dissections", entries);
    }

    public static String feature(boolean butterfly, int index) {
        return switch (index) {
            case 0 -> "Digestive tract";
            case 1 -> butterfly ? "Wing scales" : "Wing covers";
            case 2 -> "Leg joints";
            default -> "Nerve cord";
        };
    }
}
