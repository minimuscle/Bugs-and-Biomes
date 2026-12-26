package bugsandbiomes.client;

import bugsandbiomes.entity.ButterflyEntity;
import bugsandbiomes.entity.ButterflySpecies;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

public final class ButterflyRenderer extends MobEntityRenderer<ButterflyEntity, ButterflyModel> {
    private final ButterflySpecies species;

    public ButterflyRenderer(EntityRendererFactory.Context context, ButterflySpecies species) {
        super(context, new ButterflyModel(context.getPart(ButterflyModel.layer(species))), 0.2f * species.scale());
        this.species = species;
    }

    @Override
    protected void scale(ButterflyEntity entity, MatrixStack matrices, float tickDelta) {
        float scale = species.scale();
        matrices.scale(scale, scale, scale);
    }

    @Override
    public Identifier getTexture(ButterflyEntity entity) {
        return ButterflyModel.texture(species);
    }
}
