package bugsandbiomes.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ResearchTool extends Item {
    public static final String[] TYPES = {"magnifying_glass", "calipers", "fine_brush", "microscope"};
    public enum Material {
        COPPER(16, 60, Items.COPPER_INGOT), IRON(32, 40, Items.IRON_INGOT),
        GOLD(32, 20, Items.GOLD_INGOT), DIAMOND(64, 24, Items.DIAMOND), NETHERITE(256, 15, Items.NETHERITE_INGOT);

        final int uses;
        public final int ticks;
        final Item repair;
        Material(int uses, int ticks, Item repair) {
            this.uses = uses;
            this.ticks = ticks;
            this.repair = repair;
        }
    }

    public final boolean dissection;
    public final int type;
    public final Material material;

    public ResearchTool(int type, Material material, boolean dissection) {
        super(properties(material));
        this.dissection = dissection;
        this.type = type;
        this.material = material;
    }

    private static Properties properties(Material material) {
        Properties properties = new Properties().durability(material.uses);
        return material == Material.NETHERITE ? properties.fireResistant() : properties;
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack ingredient) {
        return ingredient.is(material.repair);
    }

    @Override
    public int getEnchantmentValue() { return 12; }
}
