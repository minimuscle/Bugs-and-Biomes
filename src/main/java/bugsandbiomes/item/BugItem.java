package bugsandbiomes.item;

import bugsandbiomes.SpeciesProfile;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.gameevent.GameEvent;

public final class BugItem extends Item {
    private final EntityType<? extends Mob> bugType;

    public BugItem(EntityType<? extends Mob> bugType) {
        super(new Properties().stacksTo(1));
        this.bugType = bugType;
    }

    public boolean represents(EntityType<?> type) {
        return bugType == type;
    }

    public EntityType<? extends Mob> bugType() {
        return bugType;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(SpeciesProfile.of(bugType).rarityTooltip());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel world)) {
            return InteractionResult.SUCCESS;
        }

        BlockPos clickedPos = context.getClickedPos();
        Direction side = context.getClickedFace();
        boolean hasCollision = !world.getBlockState(clickedPos).getCollisionShape(world, clickedPos).isEmpty();
        BlockPos spawnPos = hasCollision ? clickedPos.relative(side) : clickedPos;
        Player player = context.getPlayer();
        if (player != null && !world.mayInteract(player, spawnPos)) {
            return InteractionResult.FAIL;
        }

        Mob bug = bugType.create(world, null, spawnPos,
                MobSpawnType.TRIGGERED, true, hasCollision && side == Direction.UP);
        if (bug == null || !world.noCollision(bug)) {
            return InteractionResult.FAIL;
        }
        if (!bugsandbiomes.exhibit.Exhibits.get(world).release(world,bug,player)) {
            return InteractionResult.FAIL;
        }

        if (player == null || !player.isCreative()) {
            context.getItemInHand().shrink(1);
        }
        world.gameEvent(player, GameEvent.ENTITY_PLACE, bug.blockPosition());
        return InteractionResult.CONSUME;
    }
}
