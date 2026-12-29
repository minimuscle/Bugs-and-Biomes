package bugsandbiomes.item;

import bugsandbiomes.BugsAndBiomes;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public final class InsectArmour {
    public static final DeferredRegister<ArmorMaterial> MATERIALS =
            DeferredRegister.create(BuiltInRegistries.ARMOR_MATERIAL, BugsAndBiomes.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(BugsAndBiomes.MOD_ID);

    private static final ArmourSet FIELD = register("field", 1, ArmorMaterials.LEATHER, 5, "silk");
    private static final ArmourSet CHITIN = register("chitin", 2, ArmorMaterials.IRON, 15, "chitin");
    private static final ArmourSet REINFORCED = register("reinforced", 3, ArmorMaterials.DIAMOND, 33, "reinforced_shell");
    private static final ArmourSet IRIDESCENT = register("iridescent", 4, ArmorMaterials.NETHERITE, 37, "iridescent_scales");

    private record ArmourSet(Map<ArmorItem.Type, Supplier<ArmorItem>> pieces) {}

    public static final class Piece extends ArmorItem {
        public final int capacity;

        private Piece(Holder<ArmorMaterial> material, Type type, int durability, int capacity) {
            super(material, type, new Item.Properties().durability(type.getDurability(durability)));
            this.capacity = capacity;
        }

        @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            super.appendHoverText(stack, context, lines, flag);
            lines.add(Component.literal("Tier " + capacity + " · Traits " + Integer.bitCount(ArmourTrait.mask(stack))
                    + "/" + capacity).withColor(0xaaaaaa));
            for (var trait : ArmourTrait.values()) if (trait.installed(stack))
                lines.add(trait.label().copy().append(" · ").append(trait.effect()));
        }
    }

    private static ArmourSet register(String name, int capacity, Holder<ArmorMaterial> base, int durability, String repair) {
        var material = MATERIALS.register(name, key -> {
            var stats = base.value();
            return new ArmorMaterial(stats.defense(), stats.enchantmentValue(), stats.equipSound(),
                    () -> Ingredient.of(drop(repair)), List.of(new ArmorMaterial.Layer(key)),
                    stats.toughness(), stats.knockbackResistance());
        });
        Map<ArmorItem.Type, Supplier<ArmorItem>> pieces = new EnumMap<>(ArmorItem.Type.class);
        for (var type : List.of(ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS)) {
            pieces.put(type, ITEMS.register(name + "_" + type.getName(), () ->
                    new Piece(material, type, durability, capacity)));
        }
        return new ArmourSet(Map.copyOf(pieces));
    }

    private static Item drop(String name) {
        return BuiltInRegistries.ITEM.get(BugsAndBiomes.id(name));
    }

    public record Cost(String name, int count) {
        public Item item() { return drop(name); }
        public boolean accepts(ItemStack stack) { return stack.is(item()); }
        public boolean satisfied(ItemStack stack) { return accepts(stack) && stack.getCount() >= count; }
    }

    public record Upgrade(Supplier<ArmorItem> base, Cost first, Cost second, Supplier<ArmorItem> output) {
        public boolean ready(ItemStack left, ItemStack right) {
            return first.satisfied(left) && second.satisfied(right);
        }
    }

    public static final List<Upgrade> UPGRADES = upgrades();

    private static List<Upgrade> upgrades() {
        var steps = new ArrayList<Upgrade>();
        addPiece(steps, ArmorItem.Type.HELMET, 5, 2, 1, 2, 4, 1);
        addPiece(steps, ArmorItem.Type.CHESTPLATE, 8, 4, 2, 4, 8, 2);
        addPiece(steps, ArmorItem.Type.LEGGINGS, 7, 3, 2, 3, 6, 2);
        addPiece(steps, ArmorItem.Type.BOOTS, 4, 2, 1, 2, 4, 1);
        return List.copyOf(steps);
    }

    private static void addPiece(List<Upgrade> steps, ArmorItem.Type type, int chitin, int fragments,
                                 int shells, int mandibles, int scales, int fibre) {
        var field = FIELD.pieces.get(type);
        var plated = CHITIN.pieces.get(type);
        var reinforced = REINFORCED.pieces.get(type);
        steps.add(new Upgrade(field, new Cost("chitin", chitin), new Cost("shell_fragment", fragments), plated));
        steps.add(new Upgrade(plated, new Cost("reinforced_shell", shells), new Cost("mandible", mandibles), reinforced));
        steps.add(new Upgrade(reinforced, new Cost("iridescent_scales", scales), new Cost("sensory_fibre", fibre),
                IRIDESCENT.pieces.get(type)));
    }

    public static Upgrade upgrade(ItemStack stack) {
        for (var upgrade : UPGRADES) if (stack.is(upgrade.base.get())) return upgrade;
        return null;
    }
}
