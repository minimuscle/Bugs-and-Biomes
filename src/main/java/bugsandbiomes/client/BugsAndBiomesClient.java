package bugsandbiomes.client;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.entity.ButterflySpecies;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;

public final class BugsAndBiomesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FieldGuideClient.register();
        EntityModelLayerRegistry.registerModelLayer(LadybugModel.LAYER, LadybugModel::getTexturedModelData);
        EntityRendererRegistry.register(BugsAndBiomes.LADYBUG, LadybugRenderer::new);
        for (ButterflySpecies species : ButterflySpecies.values()) {
            EntityModelLayerRegistry.registerModelLayer(ButterflyModel.layer(species),
                    () -> ButterflyModel.getTexturedModelData(species));
            EntityRendererRegistry.register(BugsAndBiomes.butterflyType(species),
                    context -> new ButterflyRenderer(context, species));
        }
        BlockRenderLayerMap.INSTANCE.putBlock(BugsAndBiomes.DOME, RenderLayer.getTranslucent());
        BlockEntityRendererFactories.register(BugsAndBiomes.DOME_ENTITY, DomeRenderer::new);
        HandledScreens.register(BugsAndBiomes.DOME_SCREEN, DomeScreen::new);
    }
}
