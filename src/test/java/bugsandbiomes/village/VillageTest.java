package bugsandbiomes.village;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.block.*;
import bugsandbiomes.exhibit.Exhibits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder
@PrefixGameTestTemplate(false)
public class VillageTest {
    @GameTest(template="bastion/mobs/empty")
    public static void workstation(GameTestHelper helper) {
        for (var state:BugsAndBiomes.TABLE.get().getStateDefinition().getPossibleStates()) {
            var poi=PoiTypes.forState(state);
            helper.assertTrue(poi.isPresent()==(state.getValue(ExaminationBlock.PART)!=ChestType.RIGHT),"Wrong half");
            poi.ifPresent(site->helper.assertTrue(site.is(PoiTypeTags.ACQUIRABLE_JOB_SITE)
                    && Entomologist.JOB.get().heldJobSite().test(site) && site.value().maxTickets()==1,"Job site"));
        }
        helper.assertTrue(PoiTypes.forState(BugsAndBiomes.DISSECTION.get().defaultBlockState()).isEmpty(),"Dissection POI");
        var villager=new Villager(net.minecraft.world.entity.EntityType.VILLAGER,helper.getLevel());
        var level=helper.getLevel();
        var pos=helper.absolutePos(BlockPos.ZERO).above(23);
        level.setBlock(pos,BugsAndBiomes.TABLE.get().defaultBlockState().setValue(ExaminationBlock.PART,ChestType.LEFT),18);
        villager.setPos(pos.above().getCenter());
        villager.getBrain().setMemory(MemoryModuleType.POTENTIAL_JOB_SITE,net.minecraft.core.GlobalPos.of(level.dimension(),pos));
        net.minecraft.world.entity.ai.behavior.AssignProfessionFromJobSite.create().tryStart(level,villager,level.getGameTime());
        helper.assertTrue(villager.getVillagerData().getProfession()==Entomologist.JOB.get(),"Job assignment");
        level.setBlock(pos,Blocks.AIR.defaultBlockState(),18);
        for(int rank=1;rank<=5;rank++) {
            villager.setVillagerData(new VillagerData(VillagerType.PLAINS,Entomologist.JOB.get(),rank));
            var offers=VillagerTrades.TRADES.get(Entomologist.JOB.get()).get(rank);
            helper.assertTrue(offers.length==2,"Trade count "+rank);
            for(var listing:offers) {
                var trade=listing.getOffer(villager,helper.getLevel().random);
                helper.assertTrue(trade!=null && !trade.getResult().isEmpty() && !trade.getCostA().isEmpty(),"Offer "+rank);
            }
        }
        helper.succeed();
    }

    @GameTest(template="bastion/mobs/empty")
    public static void villageCottageLimit(GameTestHelper helper) {
        var level=helper.getLevel();
        var chunks=level.getChunkSource();
        var generator=chunks.getGenerator();
        var structures=level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (String style:Entomologist.STYLES) {
            var village=structures.get(ResourceLocation.withDefaultNamespace("village_"+style));
            int withCottage=0;
            for (int seed=0;seed<12;seed++) {
                var context=new Structure.GenerationContext(level.registryAccess(),generator,generator.getBiomeSource(),
                        chunks.randomState(),level.getStructureManager(),seed,new ChunkPos(0,0),level,biome->true);
                var pieces=village.findValidGenerationPoint(context).orElseThrow().getPiecesBuilder().build().pieces();
                long count=pieces.stream().filter(piece->piece instanceof PoolElementStructurePiece part
                        && part.getElement() instanceof CottageElement).count();
                helper.assertTrue(count<=1,"Duplicate cottage in "+style+" seed "+seed);
                if (count==1) withCottage++;
            }
            helper.assertTrue(withCottage>0,"No cottages generated in "+style);
        }
        helper.succeed();
    }

    @GameTest(template="bastion/mobs/empty")
    public static void fieldCottages(GameTestHelper helper) {
        var level=helper.getLevel();
        var pools=level.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL);
        int index=0;
        for(String style:Entomologist.STYLES) {
            var pool=pools.get(ResourceLocation.withDefaultNamespace("village/"+style+"/houses"));
            var key=Entomologist.cottage(style);
            var houses=pool.getShuffledTemplates(level.random).stream()
                    .filter(entry->entry.toString().contains(key.toString())).toList();
            helper.assertTrue(houses.size()==(style.equals("snowy") ? 3 : 12),"Pool "+style);
            var streets=pools.get(ResourceLocation.withDefaultNamespace("village/"+style+"/streets"));
            var manager=level.getStructureManager();
            var entry=houses.getFirst().getShuffledJigsawBlocks(manager,BlockPos.ZERO,Rotation.NONE,level.random).getFirst();
            boolean attached=streets.getShuffledTemplates(level.random).stream().distinct()
                    .flatMap(road->java.util.Arrays.stream(Rotation.values())
                            .flatMap(turn->road.getShuffledJigsawBlocks(manager,BlockPos.ZERO,turn,level.random).stream()))
                    .anyMatch(link->link.nbt().getString("pool").equals("minecraft:village/"+style+"/houses")
                            && JigsawBlock.canAttach(link,entry));
            helper.assertTrue(attached,"Road connection "+style);
            var template=level.getStructureManager().get(key).orElseThrow();
            var rotation=Rotation.values()[index%4];
            // Keep each table in the GameTest chunk even when the front faces away from it.
            var origin=helper.absolutePos(BlockPos.ZERO).above(66+index++*14)
                    .subtract(new BlockPos(4,2,6).rotate(rotation));
            var settings=new StructurePlaceSettings().setRotation(rotation).setKnownShape(true).addProcessor(JigsawReplacementProcessor.INSTANCE);
            helper.assertTrue(template.placeInWorld(level,origin,origin,settings,level.random,18),"Placement "+style);
            var table=origin.offset(new BlockPos(4,2,6).rotate(rotation));
            var state=level.getBlockState(table);
            helper.assertTrue(level.getBlockEntity(table) instanceof ExaminationTable
                    && level.getBlockState(ExaminationBlock.partner(table,state)).is(BugsAndBiomes.TABLE.get()),"Table "+style);
            var core=origin.offset(new BlockPos(9,1,4).rotate(rotation));
            var chest=origin.offset(new BlockPos(6,2,2).rotate(rotation));
            var banner=origin.offset(new BlockPos(3,4,0).rotate(rotation));
            var dome=origin.offset(new BlockPos(2,3,6).rotate(rotation));
            helper.assertTrue(level.getBlockEntity(chest) instanceof ChestBlockEntity box && !box.isEmpty(),"Chest "+style);
            helper.assertTrue(level.getBlockEntity(banner) instanceof BannerBlockEntity sign && !sign.getPatterns().layers().isEmpty(),"Banner "+style);
            helper.assertTrue(level.getBlockEntity(dome) instanceof DomeBlockEntity display && !display.isEmpty(),"Dome "+style);
            helper.runAtTickTime(25,()->{
                var room=Exhibits.get(level).core(core);
                helper.assertTrue(room!=null && room.size()>=3 && room.size()<=room.capacity(),"Conservatory "+style+" "+(room==null?"missing":room.size()));
                var villagers=level.getEntitiesOfClass(Villager.class,new AABB(table).inflate(6));
                helper.assertTrue(villagers.size()==1 && villagers.getFirst().getVillagerData().getProfession()==Entomologist.JOB.get(),"Villager "+style);
                helper.assertTrue(villagers.getFirst().getBrain().getMemory(MemoryModuleType.JOB_SITE).orElseThrow().pos().equals(table),"Workstation "+style);
            });
        }
        helper.runAtTickTime(26,helper::succeed);
    }
}
