package bugsandbiomes.item;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.FieldGuide;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public final class BugNetItem extends Item {
    public static final Identifier SWIPE_PACKET = BugsAndBiomes.id("bug_net_swipe");
    public static final int SWIPE_COOLDOWN = 10;
    private static final double REACH = 3.5;
    private static final double SWIPE_RADIUS = 0.42;

    public BugNetItem() {
        super(new Settings().maxCount(1));
    }

    public static void registerInteractions() {
        ServerPlayNetworking.registerGlobalReceiver(SWIPE_PACKET, (server, player, handler, buf, sender) -> {
            if (!buf.isReadable()) {
                server.execute(() -> swipe(player));
            }
        });
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
                player.getStackInHand(hand).getItem() instanceof BugNetItem ? ActionResult.FAIL : ActionResult.PASS);
    }

    @Override
    public boolean canMine(BlockState state, World world, BlockPos pos, PlayerEntity miner) {
        return false;
    }

    private static void swipe(ServerPlayerEntity player) {
        Item held = player.getMainHandStack().getItem();
        if (!(held instanceof BugNetItem) || !player.isAlive() || player.isSpectator()
                || player.hasVehicle() || player.isUsingItem() || player.getItemCooldownManager().isCoolingDown(held)) {
            return;
        }

        player.getItemCooldownManager().set(held, SWIPE_COOLDOWN);
        ServerWorld world = player.getServerWorld();
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 0.35f, 1.25f);

        Vec3d origin = player.getEyePos();
        Vec3d direction = player.getRotationVec(1.0f);
        Vec3d end = origin.add(direction.multiply(REACH));
        Box sweep = new Box(origin, end).expand(SWIPE_RADIUS);
        Entity target = null;
        BugItem caughtItem = null;
        double nearestDistance = REACH * REACH;

        for (Entity candidate : world.getOtherEntities(player, sweep, Entity::isAlive)) {
            Item item = Registries.ITEM.get(Registries.ENTITY_TYPE.getId(candidate.getType()));
            if (!(item instanceof BugItem bugItem) || !bugItem.represents(candidate.getType())) {
                continue;
            }
            Vec3d center = candidate.getBoundingBox().getCenter();
            double distance = origin.squaredDistanceTo(center);
            Box catchBox = candidate.getBoundingBox().expand(SWIPE_RADIUS);
            if (distance > nearestDistance || direction.dotProduct(center.subtract(origin)) <= 0
                    || (!catchBox.contains(origin) && catchBox.raycast(origin, end).isEmpty())
                    || !player.canSee(candidate)) {
                continue;
            }
            target = candidate;
            caughtItem = bugItem;
            nearestDistance = distance;
        }

        if (target == null) {
            return;
        }

        // Bug items are unstackable. In Creative, insertStack alone can consume an item even with no free slot.
        ItemStack catchStack = new ItemStack(caughtItem);
        if (player.getInventory().getEmptySlot() < 0 || !player.getInventory().insertStack(catchStack)) {
            player.sendMessage(Text.translatable("item.bugsandbiomes.bug_net.inventory_full"), true);
            return;
        }

        Vec3d hit = target.getBoundingBox().getCenter();
        target.discard();
        FieldGuide.recordCatch(player, Registries.ITEM.getId(caughtItem));
        world.spawnParticles(ParticleTypes.POOF, hit.x, hit.y, hit.z, 6, 0.11, 0.08, 0.11, 0.025);
        world.playSound(null, hit.x, hit.y, hit.z,
                SoundEvents.ITEM_BUNDLE_INSERT, SoundCategory.PLAYERS, 0.6f, 1.2f);
        player.sendMessage(Text.translatable("item.bugsandbiomes.bug_net.caught", caughtItem.getName()), true);
    }
}
