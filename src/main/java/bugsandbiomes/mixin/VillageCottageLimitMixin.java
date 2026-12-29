package bugsandbiomes.mixin;

import bugsandbiomes.village.CottageElement;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(targets = "net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement$Placer")
abstract class VillageCottageLimitMixin {
    @Shadow @Final private List<? super PoolElementStructurePiece> pieces;

    // Each placer owns one structure. Only accepted pieces count, so a failed fit can retry elsewhere.
    @ModifyExpressionValue(method = "tryPlacingChildren", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/structure/pools/StructureTemplatePool;getShuffledTemplates(Lnet/minecraft/util/RandomSource;)Ljava/util/List;"))
    private List<StructurePoolElement> bugsandbiomes$limitCottages(List<StructurePoolElement> candidates) {
        for (var candidate : candidates) {
            if (!(candidate instanceof CottageElement)) continue;
            for (var piece : pieces) {
                if (piece instanceof PoolElementStructurePiece placed && placed.getElement() instanceof CottageElement) {
                    return candidates.stream().filter(element -> !(element instanceof CottageElement)).toList();
                }
            }
            break;
        }
        return candidates;
    }
}
