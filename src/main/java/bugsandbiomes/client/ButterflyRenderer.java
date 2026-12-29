package bugsandbiomes.client;

import bugsandbiomes.entity.ButterflyEntity;
import bugsandbiomes.entity.ButterflySpecies;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.resources.ResourceLocation;

public final class ButterflyRenderer extends MobRenderer<ButterflyEntity, ButterflyModel> {
    private final ButterflySpecies species;

    public ButterflyRenderer(EntityRendererProvider.Context context, ButterflySpecies species) {
        super(context, new ButterflyModel(context.bakeLayer(ButterflyModel.layer(species))), 0.2f * species.scale());
        this.species = species;
    }

    @Override
    protected void scale(ButterflyEntity entity, PoseStack matrices, float tickDelta) {
        float scale = species.scale();
        matrices.scale(scale, scale, scale);
    }

    @Override
    public ResourceLocation getTextureLocation(ButterflyEntity entity) {
        return ButterflyModel.texture(species);
    }
}
