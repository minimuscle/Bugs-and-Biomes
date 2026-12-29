package bugsandbiomes.habitat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;
import java.util.*;

public final class Hammer extends Item {
    public Hammer() { super(new Properties().stacksTo(1)); }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal("Use on the marked block to assemble."));
        lines.add(Component.literal("Sneak and use to restore the blocks."));
    }

    public record Plan(Habitat kind, BlockPos root, Rotation rotation, List<Habitat.Cell> errors) {
        public BlockPos pos(Habitat.Cell cell) { return kind.world(root,rotation,cell); }
        public boolean permitted(Level level, Player player) {
            for (var cell : kind.cells) {
                var position = pos(cell);
                if (!level.isInWorldBounds(position) || !level.hasChunkAt(position) || !level.mayInteract(player,position)
                        || !level.getWorldBorder().isWithinBounds(position)) return false;
            }
            return true;
        }
    }

    public static Plan match(Level level, BlockPos root, Rotation preferred) {
        var target = level.getBlockState(root);
        Plan best = null;
        for (var kind : Habitat.values()) {
            if (!target.is(kind.block('*'))) continue;
            for (var turn : Rotation.values()) {
                var rotation = preferred.getRotated(turn);
                List<Habitat.Cell> errors = new ArrayList<>();
                for (var cell : kind.cells) {
                    var pos = kind.world(root,rotation,cell);
                    if (!level.hasChunkAt(pos) || !kind.matches(cell,level.getBlockState(pos))) errors.add(cell);
                }
                if (best == null || best.errors.size() > errors.size()) best = new Plan(kind,root,rotation,errors);
                if (errors.isEmpty()) return best;
            }
        }
        return best;
    }

    public static Rotation facing(Player player) {
        return switch (player.getDirection()) {
            case NORTH -> Rotation.NONE;
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            default -> Rotation.COUNTERCLOCKWISE_90;
        };
    }

    @Override public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(context.getPlayer() instanceof ServerPlayer player) || !player.mayBuild()) return InteractionResult.FAIL;
        var server = player.serverLevel();
        if (level.getBlockEntity(pos) instanceof HabitatPart part) {
            if (player.isShiftKeyDown()) {
                if (new Plan(part.kind,part.root,part.rotation,List.of()).permitted(level, player))
                    part.dismantle(server,null);
            } else if (level.getBlockEntity(part.root) instanceof HabitatPart root) HabitatInfo.open(player,root);
            return InteractionResult.CONSUME;
        }
        var plan = match(level,pos,facing(player));
        if (plan == null) {
            player.displayClientMessage(Component.literal("Use the marked activation block in Field Guide → Structures"),true);
        } else if (!plan.errors.isEmpty()) {
            var first = plan.errors.getFirst();
            String action = first.code() == '.' ? "Clear space" : "Need " + plan.kind.block(first.code()).getName().getString();
            player.displayClientMessage(Component.literal(plan.kind.title + " · " + action + " at " + plan.pos(first).toShortString()
                    + " (" + plan.errors.size() + " incorrect)"),true);
            for (var cell : plan.errors) {
                var point = plan.pos(cell).getCenter();
                server.sendParticles(new DustParticleOptions(new Vector3f(1,.04f,.02f),1.7f),point.x,point.y,point.z,18,.33,.33,.33,.01);
            }
            HabitatInfo.highlight(player,plan);
        } else if (plan.permitted(level,player)) {
            if (!assemble(server,plan)) player.displayClientMessage(Component.literal("Empty the barrel before assembly"),true);
        }
        return InteractionResult.CONSUME;
    }

    public static boolean assemble(ServerLevel level, Plan plan) {
        Map<BlockPos,BlockState> originals = new LinkedHashMap<>();
        for (var cell : plan.kind.cells) {
            var pos = plan.pos(cell);
            if (!level.hasChunkAt(pos)) return false;
            var state = level.getBlockState(pos);
            if (!plan.kind.matches(cell,state)) return false;
            if (level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel &&
                    (barrel.getLootTable()!=null || !barrel.isEmpty() || barrel.hasCustomName())) return false;
            originals.put(pos,state);
        }
        for (var cell : plan.kind.cells) {
            var pos = plan.pos(cell);
            var state = bugsandbiomes.BugsAndBiomes.HABITAT.get().defaultBlockState()
                    .setValue(HabitatBlock.LIT,plan.kind==Habitat.SHEET && pos.equals(plan.root) && Habitat.night(level.getDayTime()))
                    .setValue(HabitatBlock.ROOT,pos.equals(plan.root)).setValue(HabitatBlock.WATER,cell.code()=='~');
            level.setBlock(pos,state,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            var part = (HabitatPart) level.getBlockEntity(pos);
            part.init(plan,cell,originals.get(pos));
        }
        for (var pos : originals.keySet()) level.updateNeighborsAt(pos, level.getBlockState(pos).getBlock());
        level.playSound(null,plan.root,SoundEvents.ANVIL_USE,SoundSource.BLOCKS,.65f,1.32f);
        var center = plan.root.getCenter();
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER,center.x,center.y,center.z,32,1,.65,1,.03);
        return true;
    }
}
