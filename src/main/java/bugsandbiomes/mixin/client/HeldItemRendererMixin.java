package bugsandbiomes.mixin.client;

import bugsandbiomes.item.BugNetItem;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(HeldItemRenderer.class)
abstract class HeldItemRendererMixin {
    @Shadow
    protected abstract void applySwingOffset(MatrixStack matrices, Arm arm, float progress);

    @Redirect(method = "renderFirstPersonItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/HeldItemRenderer;applySwingOffset(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/util/Arm;F)V",
            ordinal = 1))
    private void bugsandbiomes$animateNet(HeldItemRenderer renderer, MatrixStack matrices, Arm arm, float progress,
                                        AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                                        float swingProgress, ItemStack stack, float equipProgress,
                                        MatrixStack renderMatrices, VertexConsumerProvider consumers, int light) {
        if (hand != Hand.MAIN_HAND || !(stack.getItem() instanceof BugNetItem)) {
            applySwingOffset(matrices, arm, progress);
            return;
        }

        int side = arm == Arm.RIGHT ? 1 : -1;
        float windup = MathHelper.sin(MathHelper.PI * MathHelper.clamp(progress / 0.2f, 0.0f, 1.0f));
        float sweep = MathHelper.sin(MathHelper.PI * MathHelper.clamp((progress - 0.1f) / 0.9f, 0.0f, 1.0f));
        matrices.translate(side * (0.10f * windup - 0.34f * sweep), 0.04f * windup + 0.11f * sweep, -0.17f * sweep);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (19.0f * windup - 32.0f * sweep)));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(12.0f * windup - 44.0f * sweep));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * (64.0f * sweep - 12.0f * windup)));
    }
}
