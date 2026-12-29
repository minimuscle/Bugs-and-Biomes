package bugsandbiomes.mixin.client;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.village.Entomologist;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.VillagerDataHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(VillagerProfessionLayer.class)
abstract class EntomologistPinMixin {
    @ModifyExpressionValue(method="render",at=@At(value="INVOKE",ordinal=2,
            target="Lnet/minecraft/client/renderer/entity/layers/VillagerProfessionLayer;getResourceLocation(Ljava/lang/String;Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/resources/ResourceLocation;"))
    private ResourceLocation bugsandbiomes$pin(ResourceLocation original,@Local(argsOnly=true) LivingEntity wearer) {
        if (wearer instanceof VillagerDataHolder holder && holder.getVillagerData().getProfession()==Entomologist.JOB.get()) {
            return BugsAndBiomes.id("textures/entity/entomologist/pin_"+holder.getVillagerData().getLevel()+".png");
        }
        return original;
    }
}
