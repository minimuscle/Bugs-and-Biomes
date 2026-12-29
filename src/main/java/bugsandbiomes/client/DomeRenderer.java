package bugsandbiomes.client;

import bugsandbiomes.block.DomeBlock;
import bugsandbiomes.block.DomeBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

public final class DomeRenderer implements BlockEntityRenderer<DomeBlockEntity> {
    private final DomeDisplay display;

    public DomeRenderer(BlockEntityRendererProvider.Context context) {
        display = new DomeDisplay(context::bakeLayer);
    }

    @Override
    public void render(DomeBlockEntity dome, float tickDelta, PoseStack matrices,
                       MultiBufferSource vertices, int light, int overlay) {
        matrices.pushPose();
        matrices.translate(0.5, 3.0 / 16, 0.5);
        matrices.mulPose(Axis.YP.rotationDegrees(-dome.getBlockState().getValue(DomeBlock.FACING).toYRot()));
        display.render(dome.getItem(0), matrices, vertices, light, overlay, DomeDisplay.View.PLACED);
        matrices.popPose();
    }
}
