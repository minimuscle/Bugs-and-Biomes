package bugsandbiomes.client;

import bugsandbiomes.SpeciesProfile;
import bugsandbiomes.block.TerrariumBlock;
import bugsandbiomes.block.TerrariumEntity;
import bugsandbiomes.item.BugItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.RenderShape;

public final class TerrariumRenderer implements BlockEntityRenderer<TerrariumEntity> {
    private final DomeDisplay models;
    private final BlockRenderDispatcher blocks;
    private final ItemRenderer items;

    public TerrariumRenderer(BlockEntityRendererProvider.Context context) {
        models = new DomeDisplay(context::bakeLayer);
        blocks = context.getBlockRenderDispatcher();
        items = context.getItemRenderer();
    }

    @Override public void render(TerrariumEntity tank, float partialTick, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay) {
        var level = tank.getLevel();
        if (level == null) return;
        var pos = tank.getBlockPos();
        var below = level.getBlockState(pos.below());
        // Avoid rendering another block entity or an oversized multipart block inside the tray.
        if (below.getRenderShape() == RenderShape.MODEL && !below.hasBlockEntity()
                && below.isCollisionShapeFullBlock(level, pos.below())) {
            pose.pushPose();
            pose.translate(.085, .14, .085);
            pose.scale(.83f, .035f, .83f);
            blocks.renderSingleBlock(below, pose, buffers, light, overlay);
            pose.popPose();
        }
        pose.pushPose();
        pose.translate(.5, .175, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-tank.getBlockState().getValue(TerrariumBlock.FACING).toYRot()));
        var food = tank.getItem(2);
        if (!food.isEmpty()) {
            pose.pushPose();
            pose.translate(0, .13, -.14);
            pose.mulPose(Axis.YP.rotationDegrees(-18));
            pose.scale(.32f, .32f, .32f);
            items.renderStatic(food, ItemDisplayContext.NONE, light, overlay, pose, buffers, level, 0);
            pose.popPose();
        }
        float time = (level.getGameTime() % 72000) + partialTick + (pos.asLong() & 255);
        for (int slot = 0; slot < 2; slot++) {
            if (!(tank.getItem(slot).getItem() instanceof BugItem parent)) continue;
            boolean flying = SpeciesProfile.of(parent.bugType()).flies();
            float age = time + slot * 43;
            float phase = time * (flying ? .037f : .018f) + slot * Mth.PI;
            float height = flying ? .24f + slot * .18f + .058f * Mth.sin(age * .084f) : 0;
            pose.pushPose();
            float radiusX = .216f, radiusZ = .202f;
            float sine = Mth.sin(phase), cosine = Mth.cos(phase);
            pose.translate(radiusX * cosine, height, radiusZ * sine + .034);
            // DomeDisplay faces +Z. Align it with the tangent of the elliptical path.
            pose.mulPose(Axis.YP.rotation((float) Math.atan2(-radiusX * sine, radiusZ * cosine)));
            models.livingBug(parent, age, pose, buffers, light, overlay);
            pose.popPose();
        }
        pose.popPose();
    }
}
