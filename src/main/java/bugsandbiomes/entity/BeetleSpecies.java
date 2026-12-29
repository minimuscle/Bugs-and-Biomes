package bugsandbiomes.entity;

import java.util.Locale;

public enum BeetleSpecies {
    RHINOCEROS_BEETLE(0.61f),
    STAG_BEETLE(0.58f),
    HERCULES_BEETLE(0.70f);

    private final String path = name().toLowerCase(Locale.ROOT);
    private final float scale;

    BeetleSpecies(float scale) {
        this.scale = scale;
    }

    public String path() {
        return path;
    }

    public float scale() {
        return scale;
    }
}
