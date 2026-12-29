package bugsandbiomes.client;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.entity.BeetleEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.resources.ResourceLocation;

public final class LadybugRenderer extends MobRenderer<BeetleEntity, LadybugModel> {
    private static final ResourceLocation TEXTURE = BugsAndBiomes.id("textures/entity/ladybug.png");

    public LadybugRenderer(EntityRendererProvider.Context context) {
        super(context, new LadybugModel(context.bakeLayer(LadybugModel.LAYER)), 0.2f * BugsAndBiomes.SMALL_BUG_SCALE);
    }

    @Override
    protected void scale(BeetleEntity entity, PoseStack matrices, float tickDelta) {
        float size = BugsAndBiomes.SMALL_BUG_SCALE;
        matrices.scale(size, size, size);
    }

    @Override
    public ResourceLocation getTextureLocation(BeetleEntity entity) {
        return TEXTURE;
    }
}
