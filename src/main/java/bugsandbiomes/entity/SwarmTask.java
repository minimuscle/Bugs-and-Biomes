package bugsandbiomes.entity;

import bugsandbiomes.BugsAndBiomes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Queue;

/** Short-lived helpers keep their goals on the server. Items remain real drops until picked up. */
public final class SwarmTask {
    private final ServerPlayer owner;
    private final ItemEntity drop;
    private final Queue<BlockPos> crops;
    private boolean returning;
    private BlockPos destination;

    private SwarmTask(ServerPlayer owner, ItemEntity drop, Queue<BlockPos> crops) {
        this.owner = owner;
        this.drop = drop;
        this.crops = crops;
    }

    private boolean summon(ServerLevel level, String species) {
        var type = BuiltInRegistries.ENTITY_TYPE.get(BugsAndBiomes.id(species));
        if (!(type.create(level) instanceof BeetleEntity helper)) return false;
        helper.moveTo(owner.getX(), owner.getY() + (drop == null ? 1 : 0), owner.getZ(), owner.getYRot(), 0);
        helper.assign(this);
        helper.setInvulnerable(true);
        helper.setSilent(true);
        helper.setPersistenceRequired();
        helper.setNoGravity(drop == null);
        return level.addFreshEntity(helper);
    }

    private static boolean available(ItemEntity entity, ServerPlayer owner) {
        return entity.isAlive() && !entity.hasPickUpDelay() && !entity.getItem().isEmpty()
                && (entity.getTarget() == null || entity.getTarget().equals(owner.getUUID()));
    }

    public static boolean gather(ServerLevel level, ServerPlayer owner) {
        var drops = level.getEntitiesOfClass(ItemEntity.class, owner.getBoundingBox().inflate(12),
                item -> available(item, owner) && owner.distanceToSqr(item) <= 144);
        drops.sort(Comparator.comparingDouble(owner::distanceToSqr));
        int count = 0;
        for (var item : drops) {
            if (new SwarmTask(owner, item, null).summon(level, "leafcutter_ant") && ++count == 6) break;
        }
        if (count == 0) owner.displayClientMessage(Component.literal("No available drops within 12 blocks"), true);
        return count > 0;
    }

    private static boolean mature(ServerLevel level, BlockPos pos, ServerPlayer owner) {
        if (!level.hasChunkAt(pos) || !level.mayInteract(owner, pos)) return false;
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
    }

    public static boolean harvest(ServerLevel level, ServerPlayer owner) {
        if (!owner.mayBuild()) return false;
        var targets = new ArrayList<BlockPos>();
        var origin = owner.blockPosition();
        for (var pos : BlockPos.betweenClosed(origin.offset(-8,-2,-8), origin.offset(8,2,8))) {
            if (pos.distSqr(origin) <= 64 && mature(level, pos, owner)) targets.add(pos.immutable());
        }
        targets.sort(Comparator.comparingDouble(origin::distSqr));
        Queue<BlockPos> crops = new ArrayDeque<>(targets.subList(0, Math.min(24, targets.size())));
        int count = 0;
        for (int i = 0; i < Math.min(6, crops.size()); i++) {
            if (new SwarmTask(owner, null, crops).summon(level, "desert_locust")) count++;
        }
        if (count == 0) owner.displayClientMessage(Component.literal("No ripe crops within 8 blocks"), true);
        return count > 0;
    }


    void tick(BeetleEntity helper, ServerLevel level) {
        if (!owner.isAlive() || owner.isSpectator() || owner.level() != level || owner.distanceToSqr(helper) > 576
                || helper.tickCount > 150 || (drop == null ? !harvestNext(helper, level) : !retrieve(helper, level))) {
            level.sendParticles(ParticleTypes.POOF, helper.getX(), helper.getY(), helper.getZ(), 3, .08, .08, .08, .01);
            helper.discard();
        }
    }

    private boolean harvestNext(BeetleEntity helper, ServerLevel level) {
        if (destination == null) destination = crops.poll();
        if (destination == null || !owner.mayBuild()) return false;
        Vec3 offset = Vec3.atBottomCenterOf(destination).add(0, .8, 0).subtract(helper.position());
        if (offset.lengthSqr() < .36) {
            if (mature(level, destination, owner)) owner.gameMode.destroyBlock(destination);
            destination = null;
            helper.setDeltaMovement(Vec3.ZERO);
        } else {
            helper.setDeltaMovement(offset.normalize().scale(.36));
            helper.setYRot((float) Math.toDegrees(Mth.atan2(offset.z, offset.x)) - 90);
            helper.setYBodyRot(helper.getYRot());
        }
        return true;
    }

    private boolean retrieve(BeetleEntity helper, ServerLevel level) {
        if (drop.level() != level || !available(drop, owner)) return false;
        if (!returning && helper.distanceToSqr(drop) < .81 && helper.hasLineOfSight(drop)) {
            returning = true;
            helper.getNavigation().stop();
        }
        if (returning) {
            if (helper.distanceToSqr(drop) > 4) return false;
            drop.setPos(helper.getX(), helper.getY() + helper.getBbHeight(), helper.getZ());
            drop.setDeltaMovement(Vec3.ZERO);
            if (helper.distanceToSqr(owner) < 1.44 && helper.hasLineOfSight(owner)) {
                drop.playerTouch(owner);
                return false;
            }
        }
        var target = returning ? owner : drop;
        // Entity navigation normally stops a block short. Walk the final stretch to the actual drop.
        if (helper.distanceToSqr(target) < 4 && helper.hasLineOfSight(target)) {
            helper.getNavigation().stop();
            helper.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.75);
        } else if (helper.tickCount % 8 == 1) {
            helper.getNavigation().moveTo(helper.getNavigation().createPath(target.blockPosition(), 0), 1.75);
        }
        return true;
    }
}
