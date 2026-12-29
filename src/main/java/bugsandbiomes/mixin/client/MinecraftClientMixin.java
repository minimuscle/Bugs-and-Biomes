package bugsandbiomes.mixin.client;

import bugsandbiomes.item.BugNetItem;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.item.Item;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class MinecraftClientMixin {
    @Shadow public LocalPlayer player;
    @Shadow public MultiPlayerGameMode gameMode;

    @Unique private int bugsandbiomes$netWindup;

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void bugsandbiomes$swipeNet(CallbackInfoReturnable<Boolean> callback) {
        if (player == null) {
            return;
        }
        Item held = player.getMainHandItem().getItem();
        if (!(held instanceof BugNetItem)) {
            return;
        }

        callback.setReturnValue(false);
        if (player.isSpectator() || !player.isAlive() || player.isPassenger() || player.isUsingItem()
                || player.getCooldowns().isOnCooldown(held)) {
            return;
        }

        player.getCooldowns().addCooldown(held, BugNetItem.SWIPE_COOLDOWN);
        player.swing(InteractionHand.MAIN_HAND);
        // The first tick is the click itself. Send the catch request as the hoop starts crossing the aim point.
        bugsandbiomes$netWindup = 3;
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void bugsandbiomes$finishNetWindup(CallbackInfo callback) {
        if (bugsandbiomes$netWindup == 0) {
            return;
        }
        if (player == null || !(player.getMainHandItem().getItem() instanceof BugNetItem)) {
            bugsandbiomes$netWindup = 0;
            return;
        }
        if (--bugsandbiomes$netWindup == 0) {
            // The hotbar slot may have changed during this same input tick.
            player.connection.send(new ServerboundSetCarriedItemPacket(player.getInventory().selected));
            PacketDistributor.sendToServer(new BugNetItem.Swipe());
        }
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void bugsandbiomes$stopMiningWithNet(boolean breaking, CallbackInfo callback) {
        if (breaking && player != null && player.getMainHandItem().getItem() instanceof BugNetItem) {
            gameMode.stopDestroyBlock();
            callback.cancel();
        }
    }
}
