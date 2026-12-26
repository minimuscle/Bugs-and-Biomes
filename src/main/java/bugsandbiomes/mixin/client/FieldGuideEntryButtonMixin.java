package bugsandbiomes.mixin.client;

import bugsandbiomes.client.FieldGuideClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vazkii.patchouli.client.book.BookEntry;
import vazkii.patchouli.client.book.gui.button.GuiButtonEntry;

@Mixin(GuiButtonEntry.class)
abstract class FieldGuideEntryButtonMixin {
    @Shadow(remap = false) @Final private BookEntry entry;

    @Inject(method = "renderButton", at = @At("HEAD"), cancellable = true)
    private void bugsandbiomes$drawUnknownBug(DrawContext context, int mouseX, int mouseY, float delta,
                                             CallbackInfo callback) {
        if (!FieldGuideClient.isDiscovery(entry)) {
            return;
        }

        GuiButtonEntry button = (GuiButtonEntry) (Object) this;
        button.active = !entry.isLocked();
        if (button.active) {
            return;
        }
        if (button.visible) {
            context.drawText(MinecraftClient.getInstance().textRenderer,
                    entry.getName().fillStyle(entry.getBook().getFontStyle()),
                    button.getX() + 12, button.getY(), entry.getBook().textColor, false);
        }
        callback.cancel();
    }
}
