package bugsandbiomes.client;

import bugsandbiomes.block.DomeBlock;
import bugsandbiomes.block.DomeBlockEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

public final class DomeRenderer implements BlockEntityRenderer<DomeBlockEntity> {
    private final DomeDisplay display;

    public DomeRenderer(BlockEntityRendererFactory.Context context) {
        display = new DomeDisplay(context::getLayerModelPart);
    }

    @Override
    public void render(DomeBlockEntity dome, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertices, int light, int overlay) {
        matrices.push();
        matrices.translate(0.5, 3.0 / 16, 0.5);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-dome.getCachedState().get(DomeBlock.FACING).asRotation()));
        display.render(dome.getStack(0), matrices, vertices, light, overlay, DomeDisplay.View.PLACED);
        matrices.pop();
    }
}
