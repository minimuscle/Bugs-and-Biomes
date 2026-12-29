package bugsandbiomes;

import com.google.gson.Gson;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Immutable registry inputs. One row per species, including the original save IDs. */
public record SpeciesProfile(String id, String group, String dimension, List<String> biomes, int tier,
                             String activity, String habitat, String motion, float size,
                             List<String> drops, boolean original) {
    public static final Map<String, SpeciesProfile> ALL = load();
    public static final List<String> GROUPS = ALL.values().stream().map(SpeciesProfile::group).distinct().toList();

    private static Map<String, SpeciesProfile> load() {
        var result = new LinkedHashMap<String, SpeciesProfile>();
        try (var reader = new InputStreamReader(Objects.requireNonNull(
                SpeciesProfile.class.getResourceAsStream("/bugsandbiomes-species.json")), StandardCharsets.UTF_8)) {
            for (var bug : new Gson().fromJson(reader, SpeciesProfile[].class)) {
                if (bug.tier < 1 || bug.tier > 5 || bug.drops.size() != 2 || bug.biomes.isEmpty()
                        || result.putIfAbsent(bug.id, bug) != null) throw new IllegalArgumentException(bug.id);
            }
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("Cannot load bug roster", ex);
        }
        return Collections.unmodifiableMap(result);
    }

    public static SpeciesProfile of(EntityType<?> type) {
        var key = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        return key.getNamespace().equals(BugsAndBiomes.MOD_ID) ? ALL.get(key.getPath()) : null;
    }

    public Component rarityTooltip() {
        ChatFormatting colour = switch (tier) {
            case 1 -> ChatFormatting.GRAY;
            case 2 -> ChatFormatting.GREEN;
            case 3 -> ChatFormatting.AQUA;
            case 4 -> ChatFormatting.LIGHT_PURPLE;
            case 5 -> ChatFormatting.GOLD;
            default -> throw new IllegalStateException("Unknown rarity tier " + tier);
        };
        return Component.translatable("tooltip.bugsandbiomes.rarity." + tier).withStyle(colour);
    }

    public boolean retaliates() {
        return switch (group) {
            case "Spiders", "Scorpions", "Bees & wasps", "Ants", "Mantises" -> true;
            case "Myriapods" -> id.endsWith("_centipede");
            default -> switch (id) {
                case "giant_whip_spider", "giant_water_bug", "wheel_bug" -> true;
                default -> false;
            };
        };
    }

    public boolean flies() {
        return switch (motion) {
            case "flutter", "dart", "hover", "glow", "moth" -> true;
            default -> false;
        };
    }

    public boolean aquatic() { return motion.equals("swim") || motion.equals("skate"); }
    public boolean broadWings() { return group.equals("Butterflies") || group.equals("Moths"); }
    public int weight() { return switch (tier) { case 1 -> 80; case 2 -> 40; case 3 -> 16; case 4 -> 4; default -> 1; }; }
    public String field(int index, boolean internal) {
        if (broadWings() || group.equals("Beetles"))
            return internal ? Dissection.feature(broadWings(), index) : Research.feature(broadWings(), index);
        if (internal) return switch (index) {
            case 0 -> "Digestive tract"; case 1 -> "Outer tissue"; case 2 -> "Muscles"; default -> "Nerves";
        };
        return switch (index) {
            case 0 -> "Markings"; case 1 -> "Body length"; case 2 -> "Movement"; default -> "Surface";
        };
    }
}
