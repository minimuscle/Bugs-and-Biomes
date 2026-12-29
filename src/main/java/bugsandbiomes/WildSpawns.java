package bugsandbiomes;

import bugsandbiomes.entity.BeetleEntity;
import bugsandbiomes.entity.BugRelease;
import bugsandbiomes.habitat.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import bugsandbiomes.entity.ButterflyEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;

public final class WildSpawns {
    private static final Map<String, List<SpeciesProfile>> BY_BIOME = new HashMap<>();
    static {
        for (var bug : SpeciesProfile.ALL.values()) for (String biome : bug.biomes())
            BY_BIOME.computeIfAbsent("minecraft:" + biome, key -> new ArrayList<>()).add(bug);
    }

    static boolean wild(Mob mob) {
        return mob instanceof BugRelease.Tracked tracked && !tracked.releaseState().released()
                && !mob.isPersistenceRequired() && mob.isAlive();
    }

    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 40 != 0
                || !level.getServer().isSpawningAnimals() || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        var random = level.random;
        for (var player : level.players()) {
            if (!player.isAlive() || player.isSpectator()) continue;
            var origin = player.blockPosition();
            int room = 24 - level.getEntitiesOfClass(Mob.class, new AABB(origin).inflate(64), WildSpawns::wild).size();
            if (room <= 0) continue;
            for (int attempt = 0; attempt < 6; attempt++) {
                double angle = random.nextDouble() * Math.PI * 2;
                int distance = random.nextIntBetweenInclusive(18, 46);
                var column = origin.offset((int)(Math.cos(angle)*distance), 0, (int)(Math.sin(angle)*distance));
                if (!level.hasChunksAt(column.offset(-8,0,-8), column.offset(8,0,8))
                        || !level.shouldTickBlocksAt(new ChunkPos(column).toLong())) continue;
                BlockPos site = findSurface(level, column, attempt);
                if (site == null || !inRange(level, site)) continue;
                var candidates = BY_BIOME.getOrDefault(level.getBiome(site).unwrapKey().orElseThrow().location().toString(), List.of());
                var eligible = candidates.stream().filter(bug -> eligible(level, site, bug)).toList();
                if (eligible.isEmpty()) continue;
                var selected = choose(eligible, random);
                if (selected == null) break;
                int count = switch (selected.tier()) {
                    case 1 -> random.nextIntBetweenInclusive(2,5);
                    case 2 -> random.nextIntBetweenInclusive(1,3);
                    case 3 -> random.nextIntBetweenInclusive(1,2);
                    default -> 1;
                };
                for (int i = 0; i < Math.min(room, count); i++) {
                    var pos = i == 0 ? site : findSurface(level, site.offset(random.nextInt(7)-3,0,random.nextInt(7)-3), 3);
                    if (pos != null && inRange(level, pos) && eligible(level,pos,selected)) spawn(level,pos,selected);
                }
                break;
            }
        }
    }

    private static boolean inRange(ServerLevel level, BlockPos pos) {
        return level.getWorldBorder().isWithinBounds(pos)
                && !level.hasNearbyAlivePlayer(pos.getX()+.5,pos.getY(),pos.getZ()+.5,16);
    }

    // Leave a chance of no encounter in biomes with only rare residents.
    public static SpeciesProfile choose(List<SpeciesProfile> candidates, RandomSource random) {
        int total = candidates.stream().mapToInt(SpeciesProfile::weight).sum();
        int roll = random.nextInt(Math.max(80, total));
        for (var bug : candidates) if ((roll -= bug.weight()) < 0) return bug;
        return null;
    }

    private static BlockPos findSurface(ServerLevel level, BlockPos column, int attempt) {
        if (attempt < 2 && !level.dimensionType().hasCeiling()) {
            var height = attempt == 0 ? Heightmap.Types.MOTION_BLOCKING_NO_LEAVES : Heightmap.Types.MOTION_BLOCKING;
            var top = level.getHeightmapPos(height, column);
            if (Math.abs(top.getY()-column.getY()) <= 32 && surface(level,top)) return top;
        }
        int reach = attempt == 3 ? 3 : 14;
        for (int y=reach; y>=-reach; y--) {
            var pos = column.above(y);
            if (surface(level,pos)) return pos;
        }
        return null;
    }

    private static boolean surface(ServerLevel level, BlockPos pos) {
        if (bugsandbiomes.exhibit.Exhibits.get(level).at(pos)!=null) return false;
        if (!level.isInWorldBounds(pos) || !level.getFluidState(pos).isEmpty()
                || level.getBlockState(pos).is(BlockTags.FIRE)
                || !level.getBlockState(pos).getCollisionShape(level,pos).isEmpty()) return false;
        var floor = pos.below();
        var block = level.getBlockState(floor);
        return block.is(Blocks.WATER) || block.is(BugsAndBiomes.HABITAT.get()) && !block.getFluidState().isEmpty() || block.is(BlockTags.LEAVES)
                || block.isFaceSturdy(level,floor,Direction.UP) && !block.is(Blocks.MAGMA_BLOCK)
                && !block.is(Blocks.CACTUS) && !block.is(Blocks.BEDROCK);
    }

    public static boolean active(ServerLevel level, BlockPos pos, SpeciesProfile bug) {
        boolean exposed = level.canSeeSky(pos);
        boolean bright = level.getMaxLocalRawBrightness(pos) >= 9;
        // Dark-active island species respond to block light even under the open End sky.
        if (bug.activity().equals("dark") && bright) return false;
        // The End has no skylight. Exposed End stone is its daylight equivalent.
        if (level.dimension() == Level.END && !bright) {
            bright = level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) <= pos.getY();
        }
        if (bug.activity().equals("light") && !bright) return false;
        if (level.dimension() == Level.OVERWORLD && exposed && !bug.activity().equals("any")
                && level.isDay() != bug.activity().equals("light")) return false;
        return true;
    }

    public static boolean eligible(ServerLevel level, BlockPos pos, SpeciesProfile bug) {
        return eligible(level,pos,bug,false);
    }

    public static boolean eligible(ServerLevel level, BlockPos pos, SpeciesProfile bug, boolean sheet) {
        if (sheet && (!bug.broadWings() || !Habitat.night(level.getDayTime()))) return false;
        if (!level.dimension().location().toString().equals("minecraft:" + bug.dimension())
                || !bug.biomes().contains(level.getBiome(pos).unwrapKey().orElseThrow().location().getPath())
                || !surface(level,pos)) return false;
        boolean water = level.getFluidState(pos.below()).is(FluidTags.WATER);
        if (!bug.flies() && water != bug.aquatic()) return false;
        if (!sheet && !active(level, pos, bug)) return false;
        if (level.dimension() == Level.OVERWORLD && level.isRaining() && level.canSeeSky(pos) && bug.motion().equals("flutter")) return false;
        if (bug.tier() >= 4) {
            var type = BuiltInRegistries.ENTITY_TYPE.get(BugsAndBiomes.id(bug.id()));
            int limit = bug.tier() == 5 ? 1 : 2;
            if (level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(64),
                    mob -> mob.getType() == type && wild(mob)).size() >= limit) return false;
        }
        return habitat(level,pos,bug.habitat(),sheet);
    }

    private static boolean habitat(ServerLevel level, BlockPos pos, String habitat, boolean sheet) {
        if (habitat.equals("open")) return true;
        if (habitat.equals("canopy")) return level.getBlockState(pos.below()).is(BlockTags.LEAVES)
                && (sheet || level.getDayTime() % 24000L < 6000);
        if (habitat.equals("clear")) return !level.isRaining();
        if (!level.hasChunksAt(pos.offset(-4,-3,-4),pos.offset(4,3,4))) return false;
        for (var near : BlockPos.betweenClosed(pos.offset(-4,-3,-4),pos.offset(4,3,4))) {
            var block = underlying(level,near);
            if (switch (habitat) {
                case "foliage" -> block.is(BlockTags.LEAVES) || block.is(BlockTags.FLOWERS) || block.is(Blocks.BAMBOO);
                case "wood" -> block.is(BlockTags.LOGS) || block.is(Blocks.PODZOL);
                case "water" -> block.getFluidState().is(FluidTags.WATER);
                default -> false;
            }) return true;
        }
        return false;
    }

    public static int attractionWeight(SpeciesProfile species) {
        return switch (species.tier()) { case 1 -> 80; case 2 -> 60; case 3 -> 48; case 4 -> 24; default -> 10; };
    }

    private static BlockState underlying(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.is(BugsAndBiomes.HABITAT.get()) && level.getBlockEntity(pos) instanceof HabitatPart part
                ? part.original : state;
    }

    private static BlockPos nearbySite(ServerLevel level, HabitatPart part, int x, int z) {
        var pos = part.root.offset(x,-part.kind.anchor.getY(),z);
        if (!level.hasChunksAt(pos.offset(-4,0,-4),pos.offset(4,0,4))
                || !level.shouldTickBlocksAt(new ChunkPos(pos).toLong())) return null;
        for (int dy=4;dy>=-3;dy--) {
            var site=pos.above(dy);
            if (level.getWorldBorder().isWithinBounds(site) && surface(level,site)) return site;
        }
        return null;
    }

    public static List<SpeciesProfile> candidates(ServerLevel level, HabitatPart part, BlockPos site) {
        if (!part.kind.active(level.getDayTime())) return List.of();
        return BY_BIOME.getOrDefault(level.getBiome(site).unwrapKey().orElseThrow().location().toString(),List.of())
                .stream().filter(part.kind::attracts).filter(bug -> eligible(level,site,bug,part.kind==Habitat.SHEET)).toList();
    }

    public static int[] survey(ServerLevel level, HabitatPart part) {
        var residents = new java.util.HashSet<SpeciesProfile>();
        for (int x=-6;x<=6;x+=2) for (int z=-6;z<=6;z+=2) {
            var site = nearbySite(level,part,x,z);
            if (site!=null) residents.addAll(candidates(level,part,site));
        }
        int[] counts=new int[5];
        for (var bug:residents) counts[bug.tier()-1]++;
        return counts;
    }

    public static void attract(ServerLevel level, HabitatPart part) {
        if (!level.getServer().isSpawningAnimals() || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        var origin = part.root;
        var player = level.getNearestPlayer(origin.getX()+.5,origin.getY(),origin.getZ()+.5,64,false);
        if (player==null || !player.isAlive() || player.isSpectator()) return;
        var nearby = level.getEntitiesOfClass(Mob.class,new AABB(origin).inflate(64),WildSpawns::wild);
        for (var mob:nearby) {
            if (!origin.closerToCenterThan(mob.position(),32) || !part.kind.attracts(SpeciesProfile.of(mob.getType()))) continue;
            lure(level,part,mob);
        }
        if (nearby.size()>=24 || level.getEntitiesOfClass(Mob.class,new AABB(player.blockPosition()).inflate(64),WildSpawns::wild).size()>=24) return;
        var random=level.random;
        for (int attempt=0;attempt<6;attempt++) {
            int radius = attempt<4 ? 7 : 20;
            int x=random.nextIntBetweenInclusive(-radius,radius), z=random.nextIntBetweenInclusive(-radius,radius);
            if (attempt==0 && part.kind==Habitat.POND) {
                var water = new BlockPos(random.nextInt(3)-1,0,-1-random.nextInt(3)).rotate(part.rotation);
                x=water.getX();
                z=water.getZ();
            }
            var site=nearbySite(level,part,x,z);
            if (site==null || level.hasNearbyAlivePlayer(site.getX()+.5,site.getY(),site.getZ()+.5,3)) continue;
            var bugs=candidates(level,part,site);
            if (bugs.isEmpty()) continue;
            int roll=random.nextInt(Math.max(80,bugs.stream().mapToInt(WildSpawns::attractionWeight).sum()));
            for (var bug:bugs) if ((roll-=attractionWeight(bug))<0) {
                spawn(level,site,bug,part);
                break;
            }
            return;
        }
    }

    private static void lure(ServerLevel level, HabitatPart part, Mob mob) {
        var kind=part.kind;
        var center=part.root.getCenter().add(0,-kind.anchor.getY(),0);
        if (mob instanceof ButterflyEntity flyer) {
            double x=(Math.floorMod(mob.getId()*31,101)/100.0-.5)*(kind==Habitat.SHEET?2.7:1.5);
            double y=kind==Habitat.SHEET ? .24 + Math.floorMod(mob.getId()*13,17)*.08 : .85;
            float angle = part.rotation.ordinal()*Mth.HALF_PI;
            double side = mob.position().subtract(center).yRot(angle).z;
            var offset = new Vec3(x,y,kind==Habitat.SHEET ? Math.copySign(.43,side) : 1.02).yRot(-angle);
            flyer.attractTo(center.add(offset),kind==Habitat.SHEET);
        } else if (mob instanceof BeetleEntity crawler && !SpeciesProfile.of(mob.getType()).aquatic()) {
            crawler.attractTo(center);
        }
    }

    public static boolean spawn(ServerLevel level, BlockPos pos, SpeciesProfile bug) {
        return spawn(level,pos,bug,null);
    }

    private static boolean spawn(ServerLevel level, BlockPos pos, SpeciesProfile bug, HabitatPart part) {
        var type = BuiltInRegistries.ENTITY_TYPE.get(BugsAndBiomes.id(bug.id()));
        if (!(type.create(level) instanceof Mob mob)) return false;
        mob.moveTo(pos.getX()+.5,pos.getY()+(bug.flies() ? .42 : 0),pos.getZ()+.5,level.random.nextFloat()*360,0);
        if (!level.noCollision(mob) || !level.isUnobstructed(mob) || !mob.checkSpawnObstruction(level)) return false;
        mob.finalizeSpawn(level,level.getCurrentDifficultyAt(pos),MobSpawnType.NATURAL,null);
        if (!level.addFreshEntity(mob)) return false;
        if (part!=null) lure(level,part,mob);
        return true;
    }
}
