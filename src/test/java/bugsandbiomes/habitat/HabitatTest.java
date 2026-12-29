package bugsandbiomes.habitat;

import bugsandbiomes.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder
@PrefixGameTestTemplate(false)
public class HabitatTest {
    private static Map<BlockPos,BlockState> build(GameTestHelper helper, Habitat kind, BlockPos root, Rotation rotation) {
        var level=helper.getLevel();
        Map<BlockPos,BlockState> states=new LinkedHashMap<>();
        for (var cell:kind.cells) {
            var pos=kind.world(root,rotation,cell);
            var state=kind.block(cell.code()).defaultBlockState();
            if (state.is(Blocks.OAK_LEAVES)) state=state.setValue(LeavesBlock.PERSISTENT,true);
            level.setBlock(pos,state,18);
            states.put(pos,state);
        }
        return states;
    }

    @GameTest(template="bastion/mobs/empty")
    public static void roundTrip(GameTestHelper helper) {
        var level=helper.getLevel();
        var root=helper.absolutePos(BlockPos.ZERO).above(11);
        for (String id:List.of("entomologists_hammer","uv_lamp"))
            helper.assertTrue(level.getRecipeManager().byKey(BugsAndBiomes.id(id)).isPresent(),id);
        for (var kind:Habitat.values()) for (var rotation:Rotation.values()) {
            String name=kind+" "+rotation;
            var states=build(helper,kind,root,rotation);
            var plan=Hammer.match(level,root,rotation);
            helper.assertTrue(plan!=null && plan.kind()==kind && plan.rotation()==rotation && plan.errors().isEmpty(),"Match "+name);
            var missing=states.keySet().stream().filter(p->!p.equals(root) && !states.get(p).isAir()).findFirst().orElseThrow();
            level.setBlock(missing,Blocks.AIR.defaultBlockState(),18);
            helper.assertTrue(!Hammer.assemble(level,plan),"Partial structure "+name);
            level.setBlock(missing,states.get(missing),18);
            if (kind==Habitat.SHEET) helper.assertTrue(level.getLightEmission(root)==15,"Standalone UV lamp brightness");
            helper.assertTrue(Hammer.assemble(level,plan),"Form "+name);
            var part=(HabitatPart)level.getBlockEntity(root);
            helper.assertTrue(!HabitatModel.of(kind).shape(kind.anchor,rotation).isEmpty(),"Controller collision "+name);
            for (var cell:kind.cells) {
                var pos=plan.pos(cell);
                var piece=(HabitatPart)level.getBlockEntity(pos);
                var copy=new HabitatPart(pos,piece.getBlockState());
                copy.loadWithComponents(piece.saveWithoutMetadata(level.registryAccess()),level.registryAccess());
                helper.assertTrue(copy.kind==kind && copy.root.equals(root) && copy.local.equals(cell.local())
                        && copy.original==states.get(pos),"Saved state "+name+" "+cell);
            }
            if (kind==Habitat.SHEET) {
                long time=level.getDayTime();
                try {
                    for (int clock : new int[]{12999,13000,22999,23000}) {
                        helper.setDayTime(clock);
                        HabitatPart.tick(level,root,level.getBlockState(root),part);
                        helper.assertTrue(level.getBlockState(root).getValue(HabitatBlock.LIT)==(clock==13000 || clock==22999),"Lamp at "+clock);
                        helper.assertTrue(level.getLightEmission(root)==(clock==13000 || clock==22999 ? 15 : 0),"Sheet brightness at "+clock);
                    }
                } finally {level.setDayTime(time);}
            }
            var food=new ItemStack(kind.booster,1);
            part.boost(helper.makeMockPlayer(GameType.SURVIVAL),food);
            helper.assertTrue(food.isEmpty() && part.remaining()==24000,"Booster "+name);
            ((HabitatPart)level.getBlockEntity(missing)).dismantle(level,null);
            for(var entry:states.entrySet()) helper.assertTrue(level.getBlockState(entry.getKey())==entry.getValue(),
                    "Restore "+name+" "+entry.getKey());
            for(var pos:states.keySet()) level.setBlock(pos,Blocks.AIR.defaultBlockState(),18);
        }
        helper.succeed();
    }

    @GameTest(template="bastion/mobs/empty")
    public static void breakingPart(GameTestHelper helper) {
        var level=helper.getLevel();
        var root=helper.absolutePos(BlockPos.ZERO).above(7);
        var states=build(helper,Habitat.SHEET,root,Rotation.NONE);
        var plan=Hammer.match(level,root,Rotation.NONE);
        Hammer.assemble(level,plan);
        level.destroyBlock(root.below(),true);
        for (var pos:states.keySet()) helper.assertTrue(level.getBlockState(pos).isAir(),"Stranded part "+pos);
        var drops=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(root).inflate(4));
        helper.assertTrue(drops.stream().mapToInt(item->item.getItem().getCount()).sum()==20,"One set of drops");
        helper.succeed();
    }

    @GameTest(template="bastion/mobs/empty")
    public static void nightSheet(GameTestHelper helper) {
        var level=helper.getLevel();
        var pos=helper.absolutePos(BlockPos.ZERO);
        helper.setBiome(Biomes.PLAINS);
        level.setBlockAndUpdate(pos.below(),Blocks.GRASS_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState());
        for(var species:SpeciesProfile.ALL.values()) {
            helper.assertTrue(Habitat.SHEET.attracts(species)==Set.of("Butterflies","Moths").contains(species.group()),species.id());
            helper.assertTrue(Arrays.stream(Habitat.values()).anyMatch(kind->kind.attracts(species)),"No habitat "+species.id());
        }
        helper.runAtTickTime(14,()->{
            long before=level.getDayTime();
            try {
                var monarch=SpeciesProfile.ALL.get("monarch_butterfly");
                helper.setDayTime(6000);
                helper.assertTrue(!WildSpawns.eligible(level,pos,monarch,true),"Daylight sheet");
                helper.setDayTime(15000);
                helper.assertTrue(WildSpawns.eligible(level,pos,monarch,true),"Night butterfly");
                helper.assertTrue(!WildSpawns.eligible(level,pos,SpeciesProfile.ALL.get("blue_morpho"),true),"Wrong biome");
                helper.assertTrue(!WildSpawns.eligible(level,pos,SpeciesProfile.ALL.get("scarlet_mormon"),true),"Wrong dimension");
                helper.assertTrue(!WildSpawns.eligible(level,pos,SpeciesProfile.ALL.get("ladybug"),true),"Wrong group");
                // Biome sampling can pick a neighbouring quart outside this tiny template.
                var biomes=level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
                net.minecraft.server.commands.FillBiomeCommand.fill(level,pos.offset(-5,-3,-5),pos.offset(5,6,5),
                        biomes.getHolderOrThrow(Biomes.BIRCH_FOREST));
                helper.assertTrue(level.getBiome(pos).is(Biomes.BIRCH_FOREST),"Birch test site");
                helper.assertTrue(WildSpawns.eligible(level,pos,SpeciesProfile.ALL.get("peppered_moth"),true),"Night moth");
                helper.setDayTime(23000);
                helper.assertTrue(!Habitat.SHEET.active(level.getDayTime()),"Dawn");
            } finally {
                level.setDayTime(before);
                net.minecraft.server.commands.FillBiomeCommand.fill(level,pos.offset(-5,-3,-5),pos.offset(5,6,5),
                        level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME).getHolderOrThrow(Biomes.PLAINS));
            }
            helper.succeed();
        });
    }
}
