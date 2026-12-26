package bugsandbiomes.mixin.client;

import bugsandbiomes.client.FieldGuideClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vazkii.patchouli.client.book.BookCategory;

@Mixin(value = BookCategory.class, remap = false)
abstract class FieldGuideCategoryMixin {
    @Shadow private boolean locked;

    @Inject(method = "updateLockStatus", at = @At("RETURN"))
    private void bugsandbiomes$keepCatalogOpen(boolean rootOnly, CallbackInfo callback) {
        if (FieldGuideClient.isCatalog((BookCategory) (Object) this)) {
            locked = false;
        }
    }
}
