package bugsandbiomes.mixin.client;

import bugsandbiomes.item.BugNetItem;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.item.Item;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
abstract class MinecraftClientMixin {
    @Shadow public ClientPlayerEntity player;
    @Shadow public ClientPlayerInteractionManager interactionManager;

    @Unique private int bugsandbiomes$netWindup;

    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    private void bugsandbiomes$swipeNet(CallbackInfoReturnable<Boolean> callback) {
        if (player == null) {
            return;
        }
        Item held = player.getMainHandStack().getItem();
        if (!(held instanceof BugNetItem)) {
            return;
        }

        callback.setReturnValue(false);
        if (player.isSpectator() || !player.isAlive() || player.hasVehicle() || player.isUsingItem()
                || player.getItemCooldownManager().isCoolingDown(held)
                || !ClientPlayNetworking.canSend(BugNetItem.SWIPE_PACKET)) {
            return;
        }

        player.getItemCooldownManager().set(held, BugNetItem.SWIPE_COOLDOWN);
        player.swingHand(Hand.MAIN_HAND);
        // The first tick is the click itself. Send the catch request as the hoop starts crossing the aim point.
        bugsandbiomes$netWindup = 3;
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void bugsandbiomes$finishNetWindup(CallbackInfo callback) {
        if (bugsandbiomes$netWindup == 0) {
            return;
        }
        if (player == null || !(player.getMainHandStack().getItem() instanceof BugNetItem)) {
            bugsandbiomes$netWindup = 0;
            return;
        }
        if (--bugsandbiomes$netWindup == 0 && ClientPlayNetworking.canSend(BugNetItem.SWIPE_PACKET)) {
            // The hotbar slot may have changed during this same input tick.
            player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(player.getInventory().selectedSlot));
            ClientPlayNetworking.send(BugNetItem.SWIPE_PACKET, PacketByteBufs.empty());
        }
    }

    @Inject(method = "handleBlockBreaking", at = @At("HEAD"), cancellable = true)
    private void bugsandbiomes$stopMiningWithNet(boolean breaking, CallbackInfo callback) {
        if (breaking && player != null && player.getMainHandStack().getItem() instanceof BugNetItem) {
            interactionManager.cancelBlockBreaking();
            callback.cancel();
        }
    }
}
