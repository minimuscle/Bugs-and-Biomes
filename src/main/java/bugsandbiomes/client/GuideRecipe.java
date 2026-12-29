package bugsandbiomes.client;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.item.FieldGear;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import static bugsandbiomes.client.GuideChapter.*;

/** Use synchronised recipes, including any changes from the world's data packs. */
record GuideRecipe(String id, CraftingRecipe pattern, ItemStack output, String name, int category,
                   GuideChapter chapter, FieldGear gear) {
    static final List<String> CATEGORIES = List.of("All recipes", "Blocks & stations", "Field tools",
            "Living exhibits", "Insect gear", "Armour", "Traits");

    static List<GuideRecipe> load(Level level) {
        var entries = new ArrayList<GuideRecipe>();
        for (var holder : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            String id = holder.id().getPath();
            if (!holder.id().getNamespace().equals(BugsAndBiomes.MOD_ID)
                    && !holder.id().toString().equals("minecraft:spyglass")) continue;
            var pattern = holder.value();
            var result = pattern.getResultItem(level.registryAccess());
            if (result.isEmpty() || pattern.isSpecial() || !pattern.canCraftInDimensions(3, 3)) continue;
            FieldGear gear = Arrays.stream(FieldGear.values()).filter(entry -> entry.id.equals(id)).findFirst().orElse(null);
            GuideChapter chapter = switch (id) {
                case "bug_net", "spyglass", "dome" -> CATCH;
                case "entomologist_field_guide" -> START;
                case "breeding_terrarium" -> BREED;
                case "entomologists_hammer", "uv_lamp" -> BUILD;
                case "habitat_core", "insect_mesh", "butterfly_feeder", "beetle_jelly_stand", "miniature_insect_hotel",
                        "basking_rock", "information_plaque", "hollow_log", "hanging_branch" -> EXHIBIT;
                case "dissection_table", "copper_scalpel", "copper_forceps", "copper_dissection_scissors", "copper_probe" -> DISSECT;
                default -> gear != null || id.equals("armour_station") || id.startsWith("field_") || id.endsWith("_trait")
                        ? ARMOUR : STUDY;
            };
            int category = gear != null ? 4 : id.endsWith("_trait") ? 6 : id.startsWith("field_") ? 5
                    : chapter == EXHIBIT && !id.equals("insect_mesh") ? 3 : result.getItem() instanceof BlockItem ? 1 : 2;
            entries.add(new GuideRecipe(id, pattern, result, result.getHoverName().getString(), category, chapter, gear));
        }
        entries.sort(Comparator.comparingInt(GuideRecipe::category).thenComparing(GuideRecipe::name));
        return entries;
    }
}
