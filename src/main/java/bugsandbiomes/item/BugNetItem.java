package bugsandbiomes.item;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.FieldGuide;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;

public final class BugNetItem extends Item {
    public static final ResourceLocation SWIPE_PACKET = BugsAndBiomes.id("bug_net_swipe");
    public static final int SWIPE_COOLDOWN = 10;
    private static final double REACH = 3.5;
    private static final double SWIPE_RADIUS = 0.42;

    public BugNetItem() {
        super(new Properties().stacksTo(1));
    }

    public record Swipe() implements CustomPacketPayload {
        public static final Type<Swipe> TYPE = new Type<>(SWIPE_PACKET);

        @Override
        public Type<Swipe> type() { return TYPE; }
    }

    public static void registerPayload(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(Swipe.TYPE, StreamCodec.unit(new Swipe()),
                (packet, context) -> swipe((ServerPlayer) context.player()));
    }

    public static void preventAttack(AttackEntityEvent event) {
        if (event.getEntity().getMainHandItem().getItem() instanceof BugNetItem) {
            event.setCanceled(true);
        }
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level world, BlockPos pos, Player miner) {
        return false;
    }

    private static void swipe(ServerPlayer player) {
        Item held = player.getMainHandItem().getItem();
        if (!(held instanceof BugNetItem) || !player.isAlive() || player.isSpectator()
                || player.isPassenger() || player.isUsingItem() || player.getCooldowns().isOnCooldown(held)) {
            return;
        }

        player.getCooldowns().addCooldown(held, SWIPE_COOLDOWN);
        ServerLevel world = player.serverLevel();
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.35f, 1.25f);

        Vec3 origin = player.getEyePosition();
        Vec3 direction = player.getViewVector(1.0f);
        Vec3 end = origin.add(direction.scale(REACH));
        AABB sweep = new AABB(origin, end).inflate(SWIPE_RADIUS);
        Entity target = null;
        BugItem caughtItem = null;
        double nearestDistance = REACH * REACH;

        for (Entity candidate : world.getEntities(player, sweep, Entity::isAlive)) {
            if (candidate instanceof bugsandbiomes.entity.BeetleEntity helper && helper.summoned()) continue;
            Item item = BuiltInRegistries.ITEM.get(BuiltInRegistries.ENTITY_TYPE.getKey(candidate.getType()));
            if (!(item instanceof BugItem bugItem) || !bugItem.represents(candidate.getType())) {
                continue;
            }
            Vec3 center = candidate.getBoundingBox().getCenter();
            double distance = origin.distanceToSqr(center);
            AABB catchBox = candidate.getBoundingBox().inflate(SWIPE_RADIUS);
            if (distance > nearestDistance || direction.dot(center.subtract(origin)) <= 0
                    || (!catchBox.contains(origin) && catchBox.clip(origin, end).isEmpty())
                    || !player.hasLineOfSight(candidate)) {
                continue;
            }
            target = candidate;
            caughtItem = bugItem;
            nearestDistance = distance;
        }

        if (target == null) {
            return;
        }

        // Bug items are unstackable. In Creative, add alone can consume an item even with no free slot.
        ItemStack catchStack = new ItemStack(caughtItem);
        if (player.getInventory().getFreeSlot() < 0 || !player.getInventory().add(catchStack)) {
            player.displayClientMessage(Component.translatable("item.bugsandbiomes.bug_net.inventory_full"), true);
            return;
        }

        Vec3 hit = target.getBoundingBox().getCenter();
        target.discard();
        FieldGuide.recordCatch(player, BuiltInRegistries.ITEM.getKey(caughtItem));
        world.sendParticles(ParticleTypes.POOF, hit.x, hit.y, hit.z, 6, 0.11, 0.08, 0.11, 0.025);
        world.playSound(null, hit.x, hit.y, hit.z,
                SoundEvents.BUNDLE_INSERT, SoundSource.PLAYERS, 0.6f, 1.2f);
        player.displayClientMessage(Component.translatable("item.bugsandbiomes.bug_net.caught", caughtItem.getDescription()), true);
    }
}
