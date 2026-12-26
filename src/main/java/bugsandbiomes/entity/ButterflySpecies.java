package bugsandbiomes.entity;

import net.minecraft.registry.RegistryKey;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;

import java.util.List;
import java.util.Locale;

public enum ButterflySpecies {
    MONARCH_BUTTERFLY(0.50f, 5, BiomeKeys.PLAINS),
    BLUE_MORPHO(0.59f, 4, BiomeKeys.JUNGLE),
    MALABAR_BANDED_PEACOCK(0.50f, 3, BiomeKeys.SPARSE_JUNGLE),
    CAIRNS_BIRDWING(0.63f, 2, BiomeKeys.BAMBOO_JUNGLE, BiomeKeys.MANGROVE_SWAMP),
    PERIANDER_METALMARK(0.40f, 3, BiomeKeys.JUNGLE, BiomeKeys.RIVER),
    CLIPPER(0.52f, 4, BiomeKeys.MANGROVE_SWAMP, BiomeKeys.SPARSE_JUNGLE),
    CRAMERS_EIGHTY_EIGHT(0.39f, 4, BiomeKeys.SPARSE_JUNGLE, BiomeKeys.BAMBOO_JUNGLE),
    EMERALD_SWALLOWTAIL(0.51f, 3, BiomeKeys.JUNGLE, BiomeKeys.BAMBOO_JUNGLE),
    QUEEN_OF_SPAIN_FRITILLARY(0.42f, 5, BiomeKeys.MEADOW, BiomeKeys.WINDSWEPT_HILLS),
    CRIMSON_ROSE(0.54f, 4, BiomeKeys.SAVANNA, BiomeKeys.SAVANNA_PLATEAU),
    GIANT_PURPLE_EMPEROR(0.56f, 3, BiomeKeys.DARK_FOREST, BiomeKeys.FOREST),
    CLOUDLESS_SULPHUR(0.45f, 6, BiomeKeys.SUNFLOWER_PLAINS, BiomeKeys.FLOWER_FOREST);

    private final String path = name().toLowerCase(Locale.ROOT);
    private final float scale;
    private final int spawnWeight;
    private final List<RegistryKey<Biome>> biomes;

    @SafeVarargs
    ButterflySpecies(float scale, int spawnWeight, RegistryKey<Biome>... biomes) {
        this.scale = scale;
        this.spawnWeight = spawnWeight;
        this.biomes = List.of(biomes);
    }

    public String path() {
        return path;
    }

    public float scale() {
        return scale;
    }

    public int spawnWeight() {
        return spawnWeight;
    }

    public List<RegistryKey<Biome>> biomes() {
        return biomes;
    }
}
