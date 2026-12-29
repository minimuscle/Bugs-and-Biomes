package bugsandbiomes.exhibit;

import bugsandbiomes.SpeciesProfile;
import bugsandbiomes.entity.BeetleEntity;
import bugsandbiomes.entity.ButterflyEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkDataEvent;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.*;
import java.util.function.Supplier;

public final class ExhibitBlock extends Block {
    public static Supplier<ExhibitBlock> CORE;
    public static Supplier<IronBarsBlock> MESH;
    public enum Kind {
        HABITAT_CORE(Shapes.block()),
        BUTTERFLY_FEEDER(box(1,0,1,15,4,15)), BEETLE_JELLY_STAND(box(1,0,1,15,6,15)),
        MINIATURE_INSECT_HOTEL(box(2,0,6,14,15,14)), BASKING_ROCK(box(1,0,1,15,4,15)),
        INFORMATION_PLAQUE(box(0,0,6,16,16,10)),
        HOLLOW_LOG(Shapes.or(box(1,0,0,4,12,16),box(12,0,0,15,12,16),box(4,9,0,12,12,16))),
        HANGING_BRANCH(box(0,10,5,16,14,11));
        final VoxelShape shape;
        Kind(VoxelShape shape) { this.shape=shape; }
    }
    private final Kind kind;
    private ExhibitBlock(Kind kind) {
        super(properties(kind));
        this.kind=kind;
    }

    private static Properties properties(Kind kind) {
        var properties = Properties.of().strength(1.2f).sound(kind==Kind.BASKING_ROCK ? SoundType.STONE : SoundType.WOOD);
        if (kind==Kind.HABITAT_CORE) return properties.pushReaction(PushReaction.BLOCK);
        return properties.noOcclusion();
    }

    public static void register(DeferredRegister.Blocks blocks, DeferredRegister.Items items) {
        MESH=blocks.register("insect_mesh",()->new IronBarsBlock(Properties.ofFullCopy(Blocks.GLASS_PANE)
                .strength(1.2f).sound(SoundType.METAL)));
        items.registerSimpleBlockItem("insect_mesh",MESH);
        NeoForge.EVENT_BUS.addListener((ChunkDataEvent.Load event) -> reconnectMesh(event.getChunk()));
        for (Kind kind : Kind.values()) {
            String name=kind.name().toLowerCase(Locale.ROOT);
            Supplier<ExhibitBlock> block=blocks.register(name,()->new ExhibitBlock(kind));
            if (kind==Kind.HABITAT_CORE) CORE=block;
            items.registerSimpleBlockItem(name,block);
        }
    }

    @Override protected VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) {
        return kind.shape;
    }

    // Old full-block mesh has no saved connection properties. Let vanilla update it once
    // neighbours are available, including panes across chunk boundaries.
    static void reconnectMesh(ChunkAccess chunk) {
        var disconnected=MESH.get().defaultBlockState();
        chunk.findBlocks(state->state==disconnected,(pos,state)->
                chunk.addPackedPostProcess(ProtoChunk.packOffsetCoordinates(pos),chunk.getSectionIndex(pos.getY())));
    }

    @Override protected void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moved) {
        if (kind==Kind.HABITAT_CORE && level instanceof ServerLevel server && !next.is(this))
            Exhibits.get(server).remove(pos);
        super.onRemove(state,level,pos,next,moved);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
        if (player.getMainHandItem().getItem() instanceof bugsandbiomes.item.BugItem) return InteractionResult.PASS;
        if (kind!=Kind.HABITAT_CORE && kind!=Kind.INFORMATION_PLAQUE) return InteractionResult.PASS;
        if (player instanceof ServerPlayer reader) ExhibitInfo.open(reader,pos,kind==Kind.INFORMATION_PLAQUE);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    static void visit(ServerLevel level,Mob bug,Exhibits.Room room) {
        var profile=SpeciesProfile.of(bug.getType());
        if (profile.aquatic()) return;
        for (var pos : BlockPos.withinManhattan(bug.blockPosition(),5,3,5)) {
            if (!room.cells.contains(pos) || !level.hasChunkAt(pos)
                    || !(level.getBlockState(pos).getBlock() instanceof ExhibitBlock block)) continue;
            boolean suits=switch (block.kind) {
                case BUTTERFLY_FEEDER -> profile.broadWings();
                case BEETLE_JELLY_STAND -> profile.group().equals("Beetles");
                case MINIATURE_INSECT_HOTEL -> profile.group().equals("Bees & wasps");
                case HANGING_BRANCH -> profile.group().equals("Phasmids") || profile.group().equals("Mantises");
                case HOLLOW_LOG -> !profile.flies();
                case BASKING_ROCK -> level.isDay() && level.canSeeSky(pos.above());
                default -> false;
            };
            if (!suits) continue;
            Vec3 point=Vec3.atBottomCenterOf(pos).add(0,switch(block.kind) {
                case HOLLOW_LOG -> 0;
                case MINIATURE_INSECT_HOTEL -> .55;
                case HANGING_BRANCH -> .625-bug.getBbHeight();
                default -> block.kind.shape.max(net.minecraft.core.Direction.Axis.Y);
            },block.kind==Kind.MINIATURE_INSECT_HOTEL ? -.36 : 0);
            if (bug instanceof ButterflyEntity flyer) flyer.attractTo(point,false);
            if (bug instanceof BeetleEntity crawler) crawler.visit(point,block.kind==Kind.HANGING_BRANCH);
            return;
        }
    }
}
