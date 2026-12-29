package bugsandbiomes.client;

import bugsandbiomes.item.FieldGear;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder
@PrefixGameTestTemplate(false)
public class GuideRecipeTest {
    @GameTest(template = "bastion/mobs/empty")
    public static void guideLinks(GameTestHelper helper) {
        var recipes = GuideRecipe.load(helper.getLevel());
        for (var chapter : GuideChapter.values()) {
            helper.assertTrue(recipes.stream().anyMatch(recipe -> recipe.id().equals(chapter.recipe)),
                    "Missing crafting link for " + chapter.title);
        }
        for (var gear : FieldGear.values()) {
            helper.assertTrue(recipes.stream().anyMatch(recipe -> recipe.gear() == gear),
                    "Missing research gate for " + gear.id);
        }
        for (String id : new String[]{"uv_lamp", "insect_mesh", "dome", "spyglass", "field_helmet", "observation_goggles_trait"}) {
            helper.assertTrue(recipes.stream().anyMatch(recipe -> recipe.id().equals(id)), "Missing recipe " + id);
        }
        helper.assertTrue(recipes.stream().filter(recipe -> recipe.id().equals("breeding_terrarium"))
                .anyMatch(recipe -> recipe.chapter() == GuideChapter.BREED), "Terrarium needs breeding guide link");
        helper.succeed();
    }
}
