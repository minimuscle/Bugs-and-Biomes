package bugsandbiomes;

import bugsandbiomes.habitat.*;
import bugsandbiomes.exhibit.*;
import bugsandbiomes.block.TerrariumBlock;
import bugsandbiomes.block.TerrariumEntity;
import bugsandbiomes.screen.TerrariumMenu;
import bugsandbiomes.block.DomeBlock;
import bugsandbiomes.block.ExaminationBlock;
import bugsandbiomes.block.ArmourStationBlock;
import bugsandbiomes.block.ArmourStation;
import bugsandbiomes.block.ExaminationTable;
import bugsandbiomes.screen.ExaminationMenu;
import bugsandbiomes.item.ResearchTool;
import bugsandbiomes.block.DomeBlockEntity;
import bugsandbiomes.entity.ButterflyEntity;
import bugsandbiomes.entity.BeetleSpecies;
import bugsandbiomes.entity.ButterflySpecies;
import bugsandbiomes.entity.BeetleEntity;
import bugsandbiomes.item.BugItem;
import bugsandbiomes.item.InsectArmour;
import bugsandbiomes.item.ArmourTrait;
import bugsandbiomes.screen.ArmourMenu;
import bugsandbiomes.item.BugNetItem;
import bugsandbiomes.screen.DomeScreenHandler;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.function.Supplier;

@Mod(BugsAndBiomes.MOD_ID)
public final class BugsAndBiomes {
    public static final String MOD_ID = "bugsandbiomes";
    public static final float SMALL_BUG_SCALE = 0.5f;
    public static final double SMALL_BUG_HEALTH = 2.0;
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(BuiltInRegistries.ENTITY_TYPE, MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(BuiltInRegistries.MENU, MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(BuiltInRegistries.CREATIVE_MODE_TAB, MOD_ID);

    public static final Supplier<Block> UV_LAMP = BLOCKS.register("uv_lamp", () -> new Block(
            BlockBehaviour.Properties.of().strength(.6f).sound(SoundType.GLASS).lightLevel(state -> 15)));
    public static final Supplier<HabitatBlock> HABITAT = BLOCKS.register("habitat_part", () -> new HabitatBlock(
            BlockBehaviour.Properties.of().strength(1.5f).sound(SoundType.WOOD).noOcclusion().dynamicShape().noLootTable()
                    .lightLevel(state -> state.getValue(HabitatBlock.LIT) ? 15 : 0)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final Supplier<BlockEntityType<HabitatPart>> HABITAT_ENTITY = BLOCK_ENTITIES.register("habitat_part",
            () -> BlockEntityType.Builder.of(HabitatPart::new, HABITAT.get()).build(null));
    public static final Supplier<Hammer> HAMMER = ITEMS.register("entomologists_hammer", Hammer::new);

    public static final Supplier<MenuType<ArmourMenu>> ARMOUR_MENU = MENUS.register("armour_station",
            () -> new MenuType<>(ArmourMenu::new, FeatureFlags.VANILLA_SET));
    public static final Supplier<ArmourStationBlock> ARMOUR_STATION = BLOCKS.register("armour_station", () ->
            new ArmourStationBlock(BlockBehaviour.Properties.of().strength(3.0f).sound(SoundType.WOOD).noOcclusion()));
    public static final Supplier<BlockEntityType<ArmourStation>> ARMOUR_ENTITY = BLOCK_ENTITIES.register("armour_station",
            () -> BlockEntityType.Builder.of(ArmourStation::new, ARMOUR_STATION.get()).build(null));
    public static final Supplier<ExaminationBlock> DISSECTION = BLOCKS.register("dissection_table", () ->
            new ExaminationBlock(BlockBehaviour.Properties.of().strength(3.5f).sound(SoundType.METAL).noOcclusion()));
    public static final Supplier<Item> PREPARED = ITEMS.register("prepared_specimen", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final Supplier<MenuType<ExaminationMenu>> DISSECTION_MENU = MENUS.register("dissection_table",
            () -> new MenuType<>(ExaminationMenu::dissectionMenu, FeatureFlags.VANILLA_SET));
    public static final Supplier<ExaminationBlock> TABLE = BLOCKS.register("examination_table", () ->
            new ExaminationBlock(BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.WOOD).noOcclusion()));
    public static final Supplier<BlockEntityType<ExaminationTable>> TABLE_ENTITY = BLOCK_ENTITIES.register("examination_table",
            () -> BlockEntityType.Builder.of(ExaminationTable::new, TABLE.get(), DISSECTION.get()).build(null));
    public static final Supplier<MenuType<ExaminationMenu>> TABLE_MENU = MENUS.register("examination_table",
            () -> new MenuType<>(ExaminationMenu::new, FeatureFlags.VANILLA_SET));
    public static final Supplier<FieldGuide> FIELD_GUIDE = ITEMS.register("entomologist_field_guide", FieldGuide::new);
    public static final Supplier<BugNetItem> BUG_NET = ITEMS.register("bug_net", BugNetItem::new);
    public static final Supplier<TerrariumBlock> TERRARIUM = BLOCKS.register("breeding_terrarium", () ->
            new TerrariumBlock(BlockBehaviour.Properties.of().strength(0.4f).noOcclusion().sound(SoundType.GLASS)));
    public static final Supplier<BlockEntityType<TerrariumEntity>> TERRARIUM_ENTITY = BLOCK_ENTITIES.register("breeding_terrarium",
            () -> BlockEntityType.Builder.of(TerrariumEntity::new, TERRARIUM.get()).build(null));
    public static final Supplier<MenuType<TerrariumMenu>> TERRARIUM_SCREEN = MENUS.register("breeding_terrarium",
            () -> new MenuType<>(TerrariumMenu::new, FeatureFlags.VANILLA_SET));
    public static final Supplier<DomeBlock> DOME = BLOCKS.register("dome", () ->
            new DomeBlock(BlockBehaviour.Properties.of().strength(0.4f).noOcclusion().sound(SoundType.GLASS)));
    public static final Supplier<BlockEntityType<DomeBlockEntity>> DOME_ENTITY = BLOCK_ENTITIES.register("dome",
            () -> BlockEntityType.Builder.of(DomeBlockEntity::new, DOME.get()).build(null));
    public static final Supplier<MenuType<DomeScreenHandler>> DOME_SCREEN = MENUS.register("dome",
            () -> new MenuType<>(DomeScreenHandler::new, FeatureFlags.VANILLA_SET));
    public static final Supplier<EntityType<BeetleEntity>> LADYBUG = ENTITIES.register("ladybug", () ->
            EntityType.Builder.of(BeetleEntity::new, MobCategory.MISC)
                    .sized(0.6f * SMALL_BUG_SCALE, 0.375f * SMALL_BUG_SCALE).build(id("ladybug").toString()));
    private static final EnumMap<BeetleSpecies, Supplier<EntityType<BeetleEntity>>> BEETLES =
            new EnumMap<>(BeetleSpecies.class);
    private static final EnumMap<ButterflySpecies, Supplier<EntityType<ButterflyEntity>>> BUTTERFLIES =
            new EnumMap<>(ButterflySpecies.class);

    public static EntityType<ButterflyEntity> butterflyType(ButterflySpecies species) {
        return BUTTERFLIES.get(species).get();
    }

    public static EntityType<BeetleEntity> beetleType(BeetleSpecies species) {
        return BEETLES.get(species).get();
    }

    public static final java.util.Map<SpeciesProfile, Supplier<EntityType<ButterflyEntity>>> FLYING = new java.util.LinkedHashMap<>();
    public static final java.util.Map<SpeciesProfile, Supplier<EntityType<BeetleEntity>>> GROUND = new java.util.LinkedHashMap<>();

    public BugsAndBiomes(IEventBus bus) {
        for (var bug : SpeciesProfile.ALL.values()) {
            if (bug.original()) continue;
            if (bug.flies()) {
                var type = ENTITIES.register(bug.id(), () -> EntityType.Builder.of(ButterflyEntity::new, MobCategory.MISC)
                        .sized(bug.size() * .72f, bug.size() * .38f).build(id(bug.id()).toString()));
                FLYING.put(bug,type);
                ITEMS.register(bug.id(), () -> new BugItem(type.get()));
            } else {
                var type = ENTITIES.register(bug.id(), () -> EntityType.Builder.of(BeetleEntity::new, MobCategory.MISC)
                        .sized(bug.size() * .80f, bug.size() * .42f).build(id(bug.id()).toString()));
                GROUND.put(bug,type);
                ITEMS.register(bug.id(), () -> new BugItem(type.get()));
            }
        }
        var ladybug = ITEMS.register("ladybug", () -> new BugItem(LADYBUG.get()));
        for (ButterflySpecies species : ButterflySpecies.values()) {
            BUTTERFLIES.put(species, ENTITIES.register(species.path(), () ->
                    EntityType.Builder.of(ButterflyEntity::new, MobCategory.MISC)
                            .sized(0.6f * species.scale(), 0.375f * species.scale()).build(id(species.path()).toString())));
            ITEMS.register(species.path(), () -> new BugItem(butterflyType(species)));
        }
        for (BeetleSpecies species : BeetleSpecies.values()) {
            BEETLES.put(species, ENTITIES.register(species.path(), () ->
                    EntityType.Builder.of(BeetleEntity::new, MobCategory.MISC)
                            .sized(0.72f * species.scale(), 0.45f * species.scale()).build(id(species.path()).toString())));
            ITEMS.register(species.path(), () -> new BugItem(beetleType(species)));
        }
        ITEMS.registerSimpleBlockItem("examination_table", TABLE);
        ITEMS.registerSimpleBlockItem("dissection_table", DISSECTION);
        ITEMS.registerSimpleBlockItem("armour_station", ARMOUR_STATION);
        for (String drop : SpeciesProfile.ALL.values().stream().flatMap(bug -> bug.drops().stream()).distinct().toList()) ITEMS.register(drop, () -> new Item(new Item.Properties()));
        for (ResearchTool.Material material : ResearchTool.Material.values()) {
            for (int index = 0; index < ResearchTool.TYPES.length; index++) {
                int type = index;
                String name = material.name().toLowerCase(java.util.Locale.ROOT) + "_" + ResearchTool.TYPES[type];
                ITEMS.register(name, () -> new ResearchTool(type, material, false));
                String instrument = material.name().toLowerCase(java.util.Locale.ROOT) + "_" + Dissection.TOOLS[type];
                ITEMS.register(instrument, () -> new ResearchTool(type, material, true));
            }
        }
        ITEMS.registerSimpleBlockItem("breeding_terrarium", TERRARIUM);
        ITEMS.registerSimpleBlockItem("uv_lamp", UV_LAMP);
        ITEMS.registerSimpleBlockItem("dome", DOME);
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.bugsandbiomes.main"))
                .icon(() -> new ItemStack(ladybug.get()))
                .displayItems((parameters, output) -> {
                    ITEMS.getEntries().forEach(item -> { if (item.get() != PREPARED.get()) output.accept(item.get()); });
                    InsectArmour.ITEMS.getEntries().forEach(item -> output.accept(item.get()));
                })
                .build());
        ExhibitBlock.register(BLOCKS,ITEMS);
        bugsandbiomes.village.Entomologist.register(bus);
        bus.addListener(ExhibitInfo::register);
        NeoForge.EVENT_BUS.addListener(Exhibits::leave);
        NeoForge.EVENT_BUS.addListener(Exhibits::travel);
        NeoForge.EVENT_BUS.addListener(Exhibits::tick);
        BLOCKS.register(bus);
        ENTITIES.register(bus);
        BugSounds.EVENTS.register(bus);
        ArmourTrait.register(ITEMS);
        bugsandbiomes.item.FieldGear.register(ITEMS);
        ArmourTrait.COMPONENTS.register(bus);
        ITEMS.register(bus);
        InsectArmour.MATERIALS.register(bus);
        InsectArmour.ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        TABS.register(bus);
        bus.addListener(this::attributes);
        NeoForge.EVENT_BUS.addListener(WildSpawns::tick);
        NeoForge.EVENT_BUS.addListener(ArmourTrait::attributes);
        NeoForge.EVENT_BUS.addListener(ArmourTrait::heatGuard);
        NeoForge.EVENT_BUS.addListener(ArmourTrait::glide);
        NeoForge.EVENT_BUS.addListener(ArmourTrait::stride);
        NeoForge.EVENT_BUS.addListener(SpyglassObservation::goggles);
        bus.addListener(BugNetItem::registerPayload);
        bus.addListener(FieldGuide::registerPayload);
        bus.addListener(HabitatInfo::register);
        NeoForge.EVENT_BUS.addListener(SpyglassObservation::tick);
        NeoForge.EVENT_BUS.addListener(BugNetItem::preventAttack);
    }

    private void attributes(EntityAttributeCreationEvent event) {
        FLYING.values().forEach(type -> event.put(type.get(), ButterflyEntity.createAttributes().build()));
        GROUND.values().forEach(type -> event.put(type.get(), BeetleEntity.createAttributes().build()));
        BEETLES.values().forEach(type -> event.put(type.get(), BeetleEntity.createAttributes().build()));
        event.put(LADYBUG.get(), BeetleEntity.createAttributes().build());
        BUTTERFLIES.values().forEach(type -> event.put(type.get(), ButterflyEntity.createAttributes().build()));
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
