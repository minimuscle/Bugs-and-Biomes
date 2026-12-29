package bugsandbiomes.mixin.client;

import bugsandbiomes.item.BugNetItem;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ItemInHandRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.InteractionHand;
import net.minecraft.util.Mth;
import com.mojang.math.Axis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ItemInHandRenderer.class)
abstract class HeldItemRendererMixin {
    @Shadow
    private void applyItemArmAttackTransform(PoseStack matrices, HumanoidArm arm, float progress) {
        throw new AssertionError();
    }

    @Redirect(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;applyItemArmAttackTransform(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/entity/HumanoidArm;F)V",
            ordinal = 1))
    private void bugsandbiomes$animateNet(ItemInHandRenderer renderer, PoseStack matrices, HumanoidArm arm, float progress,
                                        AbstractClientPlayer player, float tickDelta, float pitch, InteractionHand hand,
                                        float swingProgress, ItemStack stack, float equipProgress,
                                        PoseStack renderMatrices, MultiBufferSource consumers, int light) {
        if (hand != InteractionHand.MAIN_HAND || !(stack.getItem() instanceof BugNetItem)) {
            applyItemArmAttackTransform(matrices, arm, progress);
            return;
        }

        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float windup = Mth.sin(Mth.PI * Mth.clamp(progress / 0.32f, 0, 1));
        float stroke = Mth.sin(Mth.PI * Mth.clamp((progress - 0.12f) / 0.88f, 0, 1));
        stroke *= stroke;
        // Vanilla already moves the hand inward and down. Pitch the hoop over the target.
        matrices.translate(0, 0.09f * windup + 0.1f * stroke, -0.12f * stroke);
        matrices.mulPose(Axis.YP.rotationDegrees(-side * 58 * stroke));
        matrices.mulPose(Axis.XP.rotationDegrees(14 * windup - 69 * stroke));
        matrices.mulPose(Axis.ZP.rotationDegrees(side * 12 * stroke));
    }
}
