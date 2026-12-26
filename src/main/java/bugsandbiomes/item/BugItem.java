package bugsandbiomes.item;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.event.GameEvent;

public final class BugItem extends Item {
    private final EntityType<? extends MobEntity> bugType;

    public BugItem(EntityType<? extends MobEntity> bugType) {
        super(new Settings().maxCount(1));
        this.bugType = bugType;
    }

    public boolean represents(EntityType<?> type) {
        return bugType == type;
    }

    public EntityType<? extends MobEntity> bugType() {
        return bugType;
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        if (!(context.getWorld() instanceof ServerWorld world)) {
            return ActionResult.SUCCESS;
        }

        BlockPos clickedPos = context.getBlockPos();
        Direction side = context.getSide();
        boolean hasCollision = !world.getBlockState(clickedPos).getCollisionShape(world, clickedPos).isEmpty();
        BlockPos spawnPos = hasCollision ? clickedPos.offset(side) : clickedPos;
        PlayerEntity player = context.getPlayer();
        if (player != null && !world.canPlayerModifyAt(player, spawnPos)) {
            return ActionResult.FAIL;
        }

        MobEntity bug = bugType.create(world, null, null, spawnPos,
                SpawnReason.TRIGGERED, true, hasCollision && side == Direction.UP);
        if (bug == null || !world.isSpaceEmpty(bug) || !world.spawnEntity(bug)) {
            return ActionResult.FAIL;
        }

        if (player == null || !player.isCreative()) {
            context.getStack().decrement(1);
        }
        world.emitGameEvent(player, GameEvent.ENTITY_PLACE, bug.getBlockPos());
        return ActionResult.CONSUME;
    }
}
