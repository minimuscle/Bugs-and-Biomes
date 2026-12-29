package bugsandbiomes.village;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.SpeciesProfile;
import bugsandbiomes.exhibit.Exhibits;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.phys.Vec3;
import java.util.List;
import java.util.Map;

/** The template marks only the left half of the table. All offsets rotate with it. */
public final class Cottage {
    private static final Map<String,List<String>> COLLECTIONS=Map.of(
            "plains",List.of("monarch_butterfly","common_blue","ladybug","monarch_butterfly"),
            "savanna",List.of("crimson_rose","australian_painted_lady","emperor_gum_moth","spiny_leaf_insect"),
            "desert",List.of("sacred_scarab","desert_locust","honeypot_ant"),
            "taiga",List.of("garden_tiger_moth","red_wood_ant","garden_tiger_moth"),
            "snowy",List.of("northern_grasshopper","northern_grasshopper","northern_grasshopper"));

    public static boolean ready(ServerLevel level,BlockPos table,Direction front) {
        var corner=table.relative(front,6).relative(front.getClockWise(),7);
        var opposite=table.relative(front,-1).relative(front.getClockWise(),-3);
        return level.hasChunksAt(new BlockPos(Math.min(corner.getX(),opposite.getX()),table.getY(),Math.min(corner.getZ(),opposite.getZ())),
                new BlockPos(Math.max(corner.getX(),opposite.getX()),table.getY(),Math.max(corner.getZ(),opposite.getZ())));
    }

    public static void furnish(ServerLevel level, BlockPos table, Direction front, String style) {
        var collection=COLLECTIONS.get(style);
        if (collection==null) return;
        Direction east=front.getClockWise();
        var core=table.relative(east,5).relative(front,2).below();
        var exhibits=Exhibits.get(level);
        if (exhibits.core(core)==null && exhibits.scan(level,core).valid()) {
            for (int i=0;i<collection.size();i++) {
                String species=collection.get(i);
                var spot=core.above().relative(east,i%2==0 ? -1 : 1).relative(front,i<2 ? 1 : -1);
                if (!(BuiltInRegistries.ENTITY_TYPE.get(BugsAndBiomes.id(species)).create(level) instanceof Mob bug)) continue;
                bug.setPos(Vec3.atBottomCenterOf(spot).add(0,SpeciesProfile.ALL.get(species).flies()?1.15:0,0));
                if (level.noCollision(bug)) exhibits.release(level,bug,null);
            }
        }

        Villager villager=EntityType.VILLAGER.create(level);
        if (villager==null) return;
        villager.setPos(Vec3.atBottomCenterOf(table.relative(front)));
        if (!level.noCollision(villager)) return;
        villager.finalizeSpawn(level,level.getCurrentDifficultyAt(table),MobSpawnType.STRUCTURE,null);
        var type=switch(style) {
            case "desert" -> VillagerType.DESERT;
            case "savanna" -> VillagerType.SAVANNA;
            case "snowy" -> VillagerType.SNOW;
            case "taiga" -> VillagerType.TAIGA;
            default -> VillagerType.PLAINS;
        };
        villager.setVillagerData(new VillagerData(type,Entomologist.JOB.get(),1));
        villager.refreshBrain(level);
        if (!level.addFreshEntity(villager)) return;
        level.getPoiManager().take(Entomologist.JOB.get().acquirableJobSite(),(site,pos)->pos.equals(table),table,1)
                .ifPresent(pos->villager.getBrain().setMemory(MemoryModuleType.JOB_SITE,GlobalPos.of(level.dimension(),pos)));
    }
}
