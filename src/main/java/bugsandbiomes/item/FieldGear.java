package bugsandbiomes.item;

import bugsandbiomes.BugsAndBiomes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredRegister;

public enum FieldGear {
    HOOK("spider_silk_grappling_hook", "golden_silk_orb_weaver", "silk_spinneret", 20,
            "Hold use to reel towards a block up to 24 blocks away. Release to coast."),
    CANNON("bombardier_beetle_cannon", "bombardier_beetle", "reaction_chamber", 80,
            "Blast a cone of hot spray up to 8 blocks. Knocks enemies back. No ammo needed."),
    HORN("cicada_horn", "periodical_cicada", "cicada_tymbal", 300,
            "Reveal creatures within 24 blocks through walls and slow hostiles nearby."),
    FLUTE("locust_flute", "desert_locust", "locust_wing", 200,
            "Call a swarm to harvest up to 24 ripe crops within 8 blocks. Drops stay on the field."),
    STAFF("ant_colony_staff", "leafcutter_ant", "royal_pheromone", 160,
            "Send workers to fetch up to 6 dropped stacks within 12 blocks.");

    public final String id, species, part, description;
    public final int cooldown;

    FieldGear(String id, String species, String part, int cooldown, String description) {
        this.id = id;
        this.species = species;
        this.part = part;
        this.cooldown = cooldown;
        this.description = description;
    }

    public static void register(DeferredRegister.Items items) {
        for (var gear : values()) {
            items.registerSimpleItem(gear.part);
            items.register(gear.id, () -> new FieldGearItem(gear));
        }
    }

    public static FieldGear forSpecies(String species) {
        for (var gear : values()) if (gear.species.equals(species)) return gear;
        return null;
    }

    public Item item() { return BuiltInRegistries.ITEM.get(BugsAndBiomes.id(id)); }
    public ItemStack component() { return BuiltInRegistries.ITEM.get(BugsAndBiomes.id(part)).getDefaultInstance(); }
}
