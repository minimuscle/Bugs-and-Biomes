package bugsandbiomes;

import bugsandbiomes.block.DomeBlock;
import bugsandbiomes.block.DomeBlockEntity;
import bugsandbiomes.entity.ButterflyEntity;
import bugsandbiomes.entity.ButterflySpecies;
import bugsandbiomes.entity.LadybugEntity;
import bugsandbiomes.item.BugItem;
import bugsandbiomes.item.BugNetItem;
import bugsandbiomes.screen.DomeScreenHandler;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.world.Heightmap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.EnumMap;
import java.util.Map;

public final class BugsAndBiomes implements ModInitializer {
    public static final String MOD_ID = "bugsandbiomes";
    public static final float SMALL_BUG_SCALE = 0.5f;
    public static final double SMALL_BUG_HEALTH = 2.0;
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final EntityDimensions SMALL_BUG_DIMENSIONS =
            EntityDimensions.fixed(0.6f * SMALL_BUG_SCALE, 0.375f * SMALL_BUG_SCALE);
    private static final Identifier DOME_ID = id("dome");

    public static final DomeBlock DOME = Registry.register(Registries.BLOCK, DOME_ID,
            new DomeBlock(AbstractBlock.Settings.create().strength(0.4f).nonOpaque().sounds(BlockSoundGroup.GLASS)));
    public static final BlockEntityType<DomeBlockEntity> DOME_ENTITY = Registry.register(
            Registries.BLOCK_ENTITY_TYPE, DOME_ID, FabricBlockEntityTypeBuilder.create(DomeBlockEntity::new, DOME).build());
    public static final ScreenHandlerType<DomeScreenHandler> DOME_SCREEN = Registry.register(
            Registries.SCREEN_HANDLER, DOME_ID, new ScreenHandlerType<>(DomeScreenHandler::new, FeatureFlags.VANILLA_FEATURES));

    public static final EntityType<LadybugEntity> LADYBUG = Registry.register(
            Registries.ENTITY_TYPE, id("ladybug"),
            FabricEntityTypeBuilder.<LadybugEntity>createLiving()
                    .spawnGroup(SpawnGroup.CREATURE)
                    .entityFactory(LadybugEntity::new)
                    .dimensions(SMALL_BUG_DIMENSIONS)
                    .defaultAttributes(LadybugEntity::createAttributes)
                    .build());

    private static final Map<ButterflySpecies, EntityType<ButterflyEntity>> BUTTERFLIES = registerButterflies();

    private static Map<ButterflySpecies, EntityType<ButterflyEntity>> registerButterflies() {
        var types = new EnumMap<ButterflySpecies, EntityType<ButterflyEntity>>(ButterflySpecies.class);
        for (ButterflySpecies species : ButterflySpecies.values()) {
            EntityType<ButterflyEntity> type = Registry.register(Registries.ENTITY_TYPE, id(species.path()),
                    FabricEntityTypeBuilder.<ButterflyEntity>createLiving()
                            .spawnGroup(SpawnGroup.AMBIENT)
                            .entityFactory(ButterflyEntity::new)
                            .dimensions(EntityDimensions.fixed(0.6f * species.scale(), 0.375f * species.scale()))
                            .defaultAttributes(ButterflyEntity::createAttributes)
                            .build());
            types.put(species, type);
        }
        return types;
    }

    public static EntityType<ButterflyEntity> butterflyType(ButterflySpecies species) {
        return BUTTERFLIES.get(species);
    }

    @Override
    public void onInitialize() {
        Item ladybugItem = Registry.register(Registries.ITEM, id("ladybug"), new BugItem(LADYBUG));
        BUTTERFLIES.forEach((species, type) -> {
            Registry.register(Registries.ITEM, id(species.path()), new BugItem(type));
            SpawnRestriction.register(type, SpawnRestriction.Location.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
                    (entity, world, reason, pos, random) -> world.getBaseLightLevel(pos, 0) > 8);
            BiomeModifications.addSpawn(BiomeSelectors.includeByKey(species.biomes()), SpawnGroup.AMBIENT,
                    type, species.spawnWeight(), 1, 1);
        });
        Registry.register(Registries.ITEM, id("bug_net"), new BugNetItem());
        Registry.register(Registries.ITEM, DOME_ID, new BlockItem(DOME, new Item.Settings()));
        BugNetItem.registerInteractions();

        Registry.register(Registries.ITEM_GROUP, id("main"), FabricItemGroup.builder()
                .displayName(Text.translatable("itemGroup.bugsandbiomes.main"))
                .icon(() -> new ItemStack(ladybugItem))
                .entries((context, entries) -> Registries.ITEM.stream()
                        .filter(item -> MOD_ID.equals(Registries.ITEM.getId(item).getNamespace()))
                        .forEach(entries::add))
                .build());

        LOGGER.info("Bugs and Biomes initialized");
    }

    public static Identifier id(String path) {
        return new Identifier(MOD_ID, path);
    }
}
