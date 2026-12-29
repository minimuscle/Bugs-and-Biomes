package bugsandbiomes.entity;

import java.util.Locale;

public enum ButterflySpecies {
    MONARCH_BUTTERFLY(0.50f),
    BLUE_MORPHO(0.59f),
    MALABAR_BANDED_PEACOCK(0.50f),
    CAIRNS_BIRDWING(0.63f),
    PERIANDER_METALMARK(0.40f),
    CLIPPER(0.52f),
    CRAMERS_EIGHTY_EIGHT(0.39f),
    EMERALD_SWALLOWTAIL(0.51f),
    QUEEN_OF_SPAIN_FRITILLARY(0.42f),
    CRIMSON_ROSE(0.54f),
    GIANT_PURPLE_EMPEROR(0.56f),
    CLOUDLESS_SULPHUR(0.45f);

    private final String path = name().toLowerCase(Locale.ROOT);
    private final float scale;

    ButterflySpecies(float scale) {
        this.scale = scale;
    }

    public String path() {
        return path;
    }

    public float scale() {
        return scale;
    }
}
