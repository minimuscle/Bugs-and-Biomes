package bugsandbiomes.exhibit;

import bugsandbiomes.BugsAndBiomes;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.gametest.*;
import java.util.Locale;

@GameTestHolder
@PrefixGameTestTemplate(false)
public class ExhibitTest {
    private static void build(ServerLevel level, BlockPos core, int width) {
        for (int x=-1;x<=width;x++) for (int y=0;y<=3;y++) for (int z=-1;z<=2;z++) {
            boolean wall=x==-1 || x==width || y==0 || y==3 || z==-1 || z==2;
            level.setBlock(core.offset(x,y,z),(wall?Blocks.GLASS:Blocks.AIR).defaultBlockState(),18);
        }
        level.setBlock(core,ExhibitBlock.CORE.get().defaultBlockState(),18);
    }

    @GameTest(template="bastion/mobs/empty")
    public static void meshPanes(GameTestHelper helper) {
        var level=helper.getLevel();
        var pos=helper.absolutePos(BlockPos.ZERO).above(54);
        var mesh=ExhibitBlock.MESH.get();
        helper.assertTrue(level.getRecipeManager().byKey(BugsAndBiomes.id("insect_mesh")).isPresent(),"Mesh recipe");
        level.setBlockAndUpdate(pos,mesh.defaultBlockState());
        for (int mask=0;mask<16;mask++) {
            int bit=1;
            for (Direction direction:Direction.Plane.HORIZONTAL) {
                var neighbour=pos.relative(direction);
                level.setBlockAndUpdate(neighbour,(mask&bit)==0 ? Blocks.AIR.defaultBlockState()
                        : Block.updateFromNeighbourShapes(mesh.defaultBlockState(),level,neighbour));
                bit<<=1;
            }
            var actual=level.getBlockState(pos);
            var expected=Block.updateFromNeighbourShapes(Blocks.GLASS_PANE.defaultBlockState(),level,pos);
            helper.assertTrue(!actual.isCollisionShapeFullBlock(level,pos),"Full cube "+mask);
            helper.assertTrue(actual.getCollisionShape(level,pos).toAabbs().equals(expected.getCollisionShape(level,pos).toAabbs()),
                    "Pane collision "+mask);
            for (Direction direction:Direction.Plane.HORIZONTAL) {
                var adjacent=level.getBlockState(pos.relative(direction));
                helper.assertTrue(actual.skipRendering(adjacent,direction)==adjacent.is(mesh),"Shared edge "+direction+" "+mask);
            }
        }
        var state=level.getBlockState(pos);
        helper.assertTrue(state.skipRendering(state,Direction.UP) && state.skipRendering(state,Direction.DOWN),"Stacked seams");
        level.setBlockAndUpdate(pos.west(),Blocks.GLASS_PANE.defaultBlockState());
        level.setBlockAndUpdate(pos.east(),Blocks.STONE.defaultBlockState());
        state=level.getBlockState(pos);
        helper.assertTrue(state.getValue(IronBarsBlock.WEST) && state.getValue(IronBarsBlock.EAST),"Pane or solid connection");
        helper.assertTrue(Block.getDrops(state,level,pos,null).stream().anyMatch(stack->stack.is(mesh.asItem())),"Mesh drop");
        helper.succeed();
    }

    @GameTest(template="bastion/mobs/empty")
    public static void steppedMeshRails(GameTestHelper helper) {
        var mesh=ExhibitBlock.MESH.get().defaultBlockState();
        for (Direction along : Direction.Plane.HORIZONTAL) {
            var away=along.getOpposite();
            var outer=mesh.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(away),true);
            var straight=outer.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(along),true);
            int full=MeshRail.CENTER | MeshRail.arm(along) | MeshRail.arm(away);
            helper.assertTrue(MeshRail.exposed(straight,Blocks.DIRT.defaultBlockState())==full,"Ground rail "+along);
            helper.assertTrue(MeshRail.exposed(straight,Blocks.AIR.defaultBlockState())==full,"Open rail "+along);
            helper.assertTrue(MeshRail.exposed(straight,straight)==0,"Internal seam "+along);
            helper.assertTrue(MeshRail.exposed(straight,outer)==(MeshRail.CENTER | MeshRail.arm(along)),"Inside corner "+along);
            helper.assertTrue(MeshRail.exposed(outer,straight)==0,"Extra rail on upper post "+along);
        }
        helper.succeed();
    }

    @GameTest(template="bastion/mobs/empty")
    public static void existingMesh(GameTestHelper helper) {
        var level=helper.getLevel();
        var pos=helper.absolutePos(BlockPos.ZERO).above(56);
        var chunk=new net.minecraft.world.level.chunk.LevelChunk(level,new net.minecraft.world.level.ChunkPos(pos));
        var legacy=new CompoundTag();
        legacy.putString("Name","bugsandbiomes:insect_mesh");
        var mesh=net.minecraft.nbt.NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(),legacy);
        level.setBlock(pos.east(),mesh,18);
        level.setBlock(pos,mesh,18);
        chunk.getSection(chunk.getSectionIndex(pos.getY())).setBlockState(pos.getX()&15,pos.getY()&15,pos.getZ()&15,mesh);
        ExhibitBlock.reconnectMesh(chunk);
        chunk.postProcessGeneration();
        helper.assertTrue(level.getBlockState(pos).getValue(IronBarsBlock.EAST),"Legacy mesh did not reconnect");
        helper.succeed();
    }

    @GameTest(template="bastion/mobs/empty")
    public static void enclosedOnly(GameTestHelper helper) {
        var level=helper.getLevel();
        var core=helper.absolutePos(BlockPos.ZERO).above(44);
        var exhibits=Exhibits.get(level);
        for (var kind:ExhibitBlock.Kind.values()) {
            String id=kind.name().toLowerCase(Locale.ROOT);
            helper.assertTrue(level.getRecipeManager().byKey(BugsAndBiomes.id(id)).isPresent(),id);
        }
        build(level,core,4);
        var roof=core.above(3);
        level.setBlock(roof,Blocks.AIR.defaultBlockState(),18);
        helper.assertTrue(!exhibits.scan(level,core).valid() && exhibits.core(core)==null,"Open roof registered");
        var mesh=BuiltInRegistries.BLOCK.get(BugsAndBiomes.id("insect_mesh"));
        level.setBlock(roof,mesh.defaultBlockState(),18);
        var gate=core.offset(-1,1,0);
        level.setBlock(gate,Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.OPEN,true),18);
        helper.assertTrue(exhibits.scan(level,core).valid(),"Mesh and gate");
        var room=exhibits.core(core);
        helper.assertTrue(room.capacity()==2 && room.volume()==16,"Volume");
        var second=core.east();
        level.setBlock(second,ExhibitBlock.CORE.get().defaultBlockState(),18);
        helper.assertTrue(!exhibits.scan(level,second).valid(),"Overlap");
        level.setBlock(roof,Blocks.AIR.defaultBlockState(),18);
        helper.assertTrue(!exhibits.scan(level,core).valid() && exhibits.at(core.above())==room,"Boundary lost");
        var bug=BugsAndBiomes.LADYBUG.get().create(level);
        bug.setPos(core.above().getCenter());
        helper.assertTrue(!exhibits.release(level,bug,null),"Released into broken enclosure");
        level.setBlock(core,Blocks.AIR.defaultBlockState(),18);
        helper.assertTrue(exhibits.at(core.above())==null,"Boundary left behind");
        helper.succeed();
    }

    @GameTest(template="bastion/mobs/empty")
    public static void residentLifecycle(GameTestHelper helper) {
        var level=helper.getLevel();
        var core=helper.absolutePos(BlockPos.ZERO).above(30);
        var exhibits=Exhibits.get(level);
        build(level,core,4);
        helper.assertTrue(exhibits.scan(level,core).valid(),"Registration");
        var room=exhibits.core(core);
        var first=BugsAndBiomes.LADYBUG.get().create(level);
        var second=BugsAndBiomes.LADYBUG.get().create(level);
        first.setPos(core.above().getCenter());
        second.setPos(core.east(3).above().getCenter());
        helper.assertTrue(exhibits.release(level,first,null) && exhibits.release(level,second,null),"Release");
        helper.assertTrue(first.isPersistenceRequired() && room.size()==2,"Persistence");
        var player=helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(BuiltInRegistries.ITEM.get(BugsAndBiomes.id("monarch_butterfly"))));
        var hit=new BlockHitResult(core.east().getCenter(),Direction.UP,core.east(),false);
        var context=new UseOnContext(player,InteractionHand.MAIN_HAND,hit);
        helper.assertTrue(!player.getMainHandItem().useOn(context).consumesAction() && !player.getMainHandItem().isEmpty(),"Full room consumed item");
        var copy=Exhibits.load(exhibits.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
        helper.assertTrue(copy.at(core.above()).size()==2 && copy.core(core).capacity()==2,"Saved room");
        for (int y=1;y<=2;y++) for (int z=0;z<2;z++)
            level.setBlock(core.offset(2,y,z),Blocks.GLASS.defaultBlockState(),18);
        helper.assertTrue(exhibits.scan(level,core).valid() && room.size()==2 && room.capacity()==1,"Shrink");
        helper.runAtTickTime(3,()->{
            helper.assertTrue(exhibits.at(second.blockPosition())==room,"Resident escaped");
            first.discard();
            second.discard();
            helper.assertTrue(room.size()==0,"Recapture");
            helper.assertTrue(player.getMainHandItem().useOn(context).consumesAction() && room.size()==1,"Captured bug release");
            var resident=level.getEntity(room.residents.keySet().iterator().next());
            var tick=new net.neoforged.neoforge.event.tick.EntityTickEvent.Post(resident);
            for (int i=0;i<1300;i++) Exhibits.tick(tick);
            helper.assertTrue(((net.minecraft.world.entity.Mob)resident).isPersistenceRequired(),"Habitat protection expired");
            level.setBlock(core,Blocks.AIR.defaultBlockState(),18);
            helper.assertTrue(resident.isAlive() && ((net.minecraft.world.entity.Mob)resident).isPersistenceRequired(),"Core removal");
            for (int i=0;i<1200;i++) Exhibits.tick(tick);
            helper.assertTrue(!((net.minecraft.world.entity.Mob)resident).isPersistenceRequired(),"Former resident permanently protected");
            level.setBlock(core,ExhibitBlock.CORE.get().defaultBlockState(),18);
            helper.assertTrue(exhibits.scan(level,core).valid() && exhibits.core(core).size()==1,"Replacement core bypass");
            helper.assertTrue(((net.minecraft.world.entity.Mob)resident).isPersistenceRequired(),"Re-registration");
            resident.discard();
            level.setBlock(core,Blocks.AIR.defaultBlockState(),18);
            helper.succeed();
        });
    }
}
