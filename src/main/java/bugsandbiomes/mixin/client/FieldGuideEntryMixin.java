package bugsandbiomes.mixin.client;

import bugsandbiomes.client.FieldGuideClient;
import net.minecraft.item.ItemStack;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vazkii.patchouli.client.book.BookEntry;
import vazkii.patchouli.client.book.BookIcon;

@Mixin(value = BookEntry.class, remap = false)
abstract class FieldGuideEntryMixin {
    @Shadow private boolean locked;

    @Inject(method = "isLocked", at = @At("HEAD"), cancellable = true)
    private void bugsandbiomes$requireDiscovery(CallbackInfoReturnable<Boolean> callback) {
        if (FieldGuideClient.isDiscovery((BookEntry) (Object) this)) {
            callback.setReturnValue(locked);
        }
    }

    @Inject(method = "getName", at = @At("HEAD"), cancellable = true)
    private void bugsandbiomes$hideUnknownName(CallbackInfoReturnable<MutableText> callback) {
        if (locked && FieldGuideClient.isDiscovery((BookEntry) (Object) this)) {
            callback.setReturnValue(Text.literal(FieldGuideClient.UNKNOWN_BUG));
        }
    }

    @Inject(method = "getIcon", at = @At("HEAD"), cancellable = true)
    private void bugsandbiomes$hideUnknownIcon(CallbackInfoReturnable<BookIcon> callback) {
        if (locked && FieldGuideClient.isDiscovery((BookEntry) (Object) this)) {
            callback.setReturnValue(new BookIcon.StackIcon(ItemStack.EMPTY));
        }
    }

    @Inject(method = "isFoundByQuery", at = @At("HEAD"), cancellable = true)
    private void bugsandbiomes$hideUnknownFromSearch(String query, CallbackInfoReturnable<Boolean> callback) {
        if (locked && FieldGuideClient.isDiscovery((BookEntry) (Object) this)) {
            callback.setReturnValue(FieldGuideClient.UNKNOWN_BUG.contains(query));
        }
    }
}
