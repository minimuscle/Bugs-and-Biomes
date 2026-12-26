package bugsandbiomes.client;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.entity.LadybugEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

public final class LadybugRenderer extends MobEntityRenderer<LadybugEntity, LadybugModel> {
    private static final Identifier TEXTURE = BugsAndBiomes.id("textures/entity/ladybug.png");

    public LadybugRenderer(EntityRendererFactory.Context context) {
        super(context, new LadybugModel(context.getPart(LadybugModel.LAYER)), 0.2f * BugsAndBiomes.SMALL_BUG_SCALE);
    }

    @Override
    protected void scale(LadybugEntity entity, MatrixStack matrices, float tickDelta) {
        float size = BugsAndBiomes.SMALL_BUG_SCALE;
        matrices.scale(size, size, size);
    }

    @Override
    public Identifier getTexture(LadybugEntity entity) {
        return TEXTURE;
    }
}
