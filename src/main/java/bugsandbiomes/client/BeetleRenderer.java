package bugsandbiomes.client;

import bugsandbiomes.entity.BeetleEntity;
import bugsandbiomes.entity.BeetleSpecies;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class BeetleRenderer extends MobRenderer<BeetleEntity, BeetleModel> {
    private final float size;
    private final ResourceLocation texture;

    public BeetleRenderer(EntityRendererProvider.Context context, BeetleSpecies species) {
        super(context, new BeetleModel(context.bakeLayer(BeetleModel.layer(species))), 0.23f * species.scale());
        size = species.scale();
        texture = BeetleModel.texture(species);
    }

    @Override
    protected void scale(BeetleEntity entity, PoseStack pose, float partialTick) {
        pose.scale(size, size, size);
    }

    @Override
    public ResourceLocation getTextureLocation(BeetleEntity entity) {
        return texture;
    }
}
