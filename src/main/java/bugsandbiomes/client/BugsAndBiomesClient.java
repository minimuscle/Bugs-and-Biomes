package bugsandbiomes.client;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.entity.BeetleSpecies;
import bugsandbiomes.entity.ButterflySpecies;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

@Mod(value = BugsAndBiomes.MOD_ID, dist = Dist.CLIENT)
public final class BugsAndBiomesClient {
    public BugsAndBiomesClient(IEventBus bus) {
        bus.addListener((RegisterMenuScreensEvent event) -> event.register(BugsAndBiomes.DISSECTION_MENU.get(), ExaminationScreen::new));
        bus.addListener((RegisterMenuScreensEvent event) -> event.register(BugsAndBiomes.ARMOUR_MENU.get(), ArmourScreen::new));
        bus.addListener((RegisterMenuScreensEvent event) -> event.register(BugsAndBiomes.TABLE_MENU.get(), ExaminationScreen::new));
        bus.addListener((RegisterMenuScreensEvent event) -> event.register(BugsAndBiomes.DOME_SCREEN.get(), DomeScreen::new));
        bus.addListener((RegisterMenuScreensEvent event) -> event.register(BugsAndBiomes.TERRARIUM_SCREEN.get(), TerrariumScreen::new));
        bus.addListener((ModelEvent.RegisterAdditional event) -> event.register(BugNetRenderer.HANDLE));
        bus.addListener(MeshModel::registerRails);
        bus.addListener(MeshModel::wrapPanes);
        bus.addListener(BugNetRenderer::register);
        bus.addListener(TraitArmourModel::register);
        bus.addListener(TraitArmourModel::decorations);
        bus.addListener(this::layers);
        bus.addListener(this::renderers);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(HabitatRenderer::outlines);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(ExhibitScreen::outlines);
    }

    private void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        for (var profile : bugsandbiomes.SpeciesProfile.ALL.values())
            if (!profile.original()) event.registerLayerDefinition(WildModel.layer(profile), () -> WildModel.geometry(profile));
        for (BeetleSpecies species : BeetleSpecies.values()) {
            event.registerLayerDefinition(BeetleModel.layer(species), () -> BeetleModel.createLayer(species));
        }
        event.registerLayerDefinition(LadybugModel.LAYER, LadybugModel::getTexturedModelData);
        for (ButterflySpecies species : ButterflySpecies.values()) {
            event.registerLayerDefinition(ButterflyModel.layer(species), ButterflyModel::getTexturedModelData);
        }
    }

    private void renderers(EntityRenderersEvent.RegisterRenderers event) {
        for (BeetleSpecies species : BeetleSpecies.values()) {
            event.registerEntityRenderer(BugsAndBiomes.beetleType(species), context -> new BeetleRenderer(context, species));
        }
        BugsAndBiomes.FLYING.forEach((bug, type) -> event.registerEntityRenderer(type.get(), context -> new WildModel.Renderer<>(context,bug)));
        BugsAndBiomes.GROUND.forEach((bug, type) -> event.registerEntityRenderer(type.get(), context -> new WildModel.Renderer<>(context,bug)));
        event.registerEntityRenderer(BugsAndBiomes.LADYBUG.get(), LadybugRenderer::new);
        for (ButterflySpecies species : ButterflySpecies.values()) {
            event.registerEntityRenderer(BugsAndBiomes.butterflyType(species), context -> new ButterflyRenderer(context, species));
        }
        event.registerBlockEntityRenderer(BugsAndBiomes.HABITAT_ENTITY.get(), HabitatRenderer::new);
        event.registerBlockEntityRenderer(BugsAndBiomes.TABLE_ENTITY.get(), ExaminationRenderer::new);
        event.registerBlockEntityRenderer(BugsAndBiomes.DOME_ENTITY.get(), DomeRenderer::new);
        event.registerBlockEntityRenderer(BugsAndBiomes.TERRARIUM_ENTITY.get(), TerrariumRenderer::new);
    }
}
