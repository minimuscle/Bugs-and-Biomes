package bugsandbiomes;

import bugsandbiomes.item.BugItem;
import com.google.gson.Gson;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public record Breeding(Item food, Block preferredBlock) {
    private record Entry(String food, String habitat) {}
    private static final Map<String, Breeding> RULES = load();

    private static Map<String, Breeding> load() {
        try (var reader = new InputStreamReader(Objects.requireNonNull(
                Breeding.class.getResourceAsStream("/bugsandbiomes-breeding.json")), StandardCharsets.UTF_8)) {
            var type = new com.google.gson.reflect.TypeToken<Map<String, Entry>>() {};
            var rules = new HashMap<String, Breeding>();
            new Gson().fromJson(reader, type).forEach((id, entry) -> {
                Item food = entry.food.equals("#leaves") ? null : BuiltInRegistries.ITEM
                        .getOptional(ResourceLocation.withDefaultNamespace(entry.food)).orElseThrow();
                Block base = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.withDefaultNamespace(entry.habitat)).orElseThrow();
                rules.put(id, new Breeding(food, base));
            });
            if (!rules.keySet().equals(SpeciesProfile.ALL.keySet())) throw new IllegalStateException("Incomplete breeding roster");
            return Map.copyOf(rules);
        } catch (java.io.IOException exception) {
            throw new IllegalStateException("Cannot load breeding rules", exception);
        }
    }

    public static SpeciesProfile species(ItemStack stack) {
        return stack.getItem() instanceof BugItem bug ? SpeciesProfile.of(bug.bugType()) : null;
    }

    public static Breeding of(SpeciesProfile species) { return RULES.get(species.id()); }

    public static int duration(SpeciesProfile species) {
        return 1200 * switch (species.tier()) {
            case 1 -> 2;
            case 2 -> 5;
            case 3 -> 10;
            case 4 -> 20;
            default -> 40;
        };
    }

    public static boolean isFood(ItemStack stack) {
        return RULES.values().stream().anyMatch(rule -> rule.accepts(stack));
    }

    public boolean accepts(ItemStack stack) {
        return food == null ? stack.is(ItemTags.LEAVES) : stack.is(food);
    }

    public String foodName() {
        return food == null ? "Any leaves" : food.getDescription().getString();
    }
}
