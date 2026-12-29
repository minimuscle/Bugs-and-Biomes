package bugsandbiomes.client;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.item.InsectArmour;
import bugsandbiomes.item.InsectArmour.Upgrade;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import java.util.List;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

@JeiPlugin
public final class ArmourJeiPlugin implements IModPlugin {
    private static final RecipeType<Upgrade> TYPE = new RecipeType<>(BugsAndBiomes.id("armour_upgrade"), Upgrade.class);

    @Override public ResourceLocation getPluginUid() { return BugsAndBiomes.id("armour_station"); }

    @Override public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new Category(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(TYPE, InsectArmour.UPGRADES);
    }

    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(BugsAndBiomes.ARMOUR_STATION.get(), TYPE);
    }

    @Override public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(ArmourScreen.class, new IGuiContainerHandler<ArmourScreen>() {
            @Override public List<IGuiClickableArea> getGuiClickableAreas(ArmourScreen screen, double x, double y) {
                return screen.getMenu().traits() ? List.of() : List.of(IGuiClickableArea.createBasic(103, 30, 28, 14, TYPE));
            }
        });
    }

    private static final class Category implements IRecipeCategory<Upgrade> {
        private final IDrawable icon;
        private final IDrawable arrow;

        Category(IGuiHelper gui) {
            icon = gui.createDrawableItemStack(new ItemStack(BugsAndBiomes.ARMOUR_STATION.get()));
            arrow = gui.getRecipeArrow();
        }

        @Override public RecipeType<Upgrade> getRecipeType() { return TYPE; }
        @Override public Component getTitle() { return BugsAndBiomes.ARMOUR_STATION.get().getName(); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 131; }
        @Override public int getHeight() { return 34; }
        @Override public ResourceLocation getRegistryName(Upgrade step) {
            return BuiltInRegistries.ITEM.getKey(step.output().get()).withPrefix("armour_upgrade/");
        }

        @Override public void setRecipe(IRecipeLayoutBuilder layout, Upgrade step, IFocusGroup focuses) {
            layout.addInputSlot(3, 9).setStandardSlotBackground().addItemStack(new ItemStack(step.base().get()));
            layout.addInputSlot(32, 9).setStandardSlotBackground()
                    .addItemStack(new ItemStack(step.first().item(), step.first().count()));
            layout.addInputSlot(53, 9).setStandardSlotBackground()
                    .addItemStack(new ItemStack(step.second().item(), step.second().count()));
            layout.addOutputSlot(109, 9).setOutputSlotBackground().addItemStack(new ItemStack(step.output().get()));
        }

        @Override public void draw(Upgrade step, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
            graphics.fill(22, 16, 29, 18, 0xff777777);
            graphics.fill(25, 13, 27, 21, 0xff777777);
            arrow.draw(graphics, 76, 9);
        }
    }
}
