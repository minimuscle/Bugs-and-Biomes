package bugsandbiomes;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public final class BugSounds {
    static final DeferredRegister<SoundEvent> EVENTS =
            DeferredRegister.create(BuiltInRegistries.SOUND_EVENT, BugsAndBiomes.MOD_ID);
    private static final Map<String, Voice> VOICES = new HashMap<>();

    static {
        voice("chirp", false, 80, 180, 0.32f,
                "field_cricket");
        voice("trill", false, 120, 260, 0.29f,
                "european_mole_cricket");
        voice("ticks", false, 115, 245, 0.25f,
                "great_green_bush_cricket");
        voice("chirr", false, 110, 240, 0.29f,
                "armoured_ground_cricket");
        voice("rasp", false, 140, 300, 0.26f,
                "common_green_grasshopper");
        voice("cicada", false, 170, 350, 0.34f,
                "periodical_cicada");
        voice("drone", true, 110, 245, 0.29f,
                "buff_tailed_bumblebee", "teddy_bear_bee", "violet_carpenter_bee", "european_hornet", "asian_giant_hornet");
        voice("buzz", true, 110, 240, 0.24f,
                "blue_banded_bee", "green_orchid_bee", "common_wasp", "blue_mud_dauber", "tarantula_hawk", "emerald_cockroach_wasp");
        voice("whir", true, 125, 255, 0.19f,
                "common_green_bottle", "marmalade_hoverfly", "bee_fly", "black_soldier_fly");
        voice("hum", true, 95, 210, 0.25f,
                "hummingbird_hawk_moth");
    }

    private record Voice(Supplier<SoundEvent> event, boolean flight, int minDelay, int maxDelay, float volume) {}

    private static void voice(String name, boolean flight, int min, int max, float volume, String... species) {
        var event = EVENTS.register("entity.bug." + name, key -> SoundEvent.createVariableRangeEvent(key));
        var voice = new Voice(event, flight, min, max, volume);
        for (String id : species) {
            var profile = SpeciesProfile.ALL.get(id);
            if (profile == null || (flight && !profile.flies()) || VOICES.putIfAbsent(id, voice) != null)
                throw new IllegalArgumentException("Invalid insect sound assignment " + id);
        }
    }

    private final SpeciesProfile species;
    private final Voice voice;
    private int delay;

    public BugSounds(Mob mob) {
        species = SpeciesProfile.of(mob.getType());
        voice = VOICES.get(species.id());
        if (voice != null && !mob.level().isClientSide) delay = mob.getRandom().nextInt(voice.minDelay);
    }

    public void tick(Mob mob) {
        if (voice == null || !(mob.level() instanceof ServerLevel level) || --delay > 0) return;
        var random = mob.getRandom();
        delay = random.nextIntBetweenInclusive(voice.minDelay, voice.maxDelay);
        if (!mob.isAlive() || mob.isSilent() || mob.isNoAi() || mob.isInWater() || mob.isInLava()
                || (voice.flight && mob.onGround()) || (!species.flies() && !mob.onGround())
                || !WildSpawns.active(level, mob.blockPosition(), species)) return;
        level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), voice.event.get(),
                SoundSource.NEUTRAL, voice.volume, .96f + random.nextFloat() * .08f);
    }
}
