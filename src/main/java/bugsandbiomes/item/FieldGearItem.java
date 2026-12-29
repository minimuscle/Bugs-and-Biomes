package bugsandbiomes.item;

import bugsandbiomes.entity.SwarmTask;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class FieldGearItem extends Item {
    private final FieldGear gear;
    private record Anchor(BlockPos block, Vec3 point) {}
    private final Map<ServerPlayer, Anchor> anchors = new WeakHashMap<>();
    private static final DustParticleOptions SILK = new DustParticleOptions(new Vector3f(.89f, .96f, 1), .55f);

    public FieldGearItem(FieldGear gear) {
        super(new Properties().durability(256));
        this.gear = gear;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal(gear.description).withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal("Cooldown: " + gear.cooldown / 20 + "s").withStyle(ChatFormatting.AQUA));
    }

    @Override public boolean isValidRepairItem(ItemStack stack, ItemStack ingredient) {
        return ingredient.is(gear.component().getItem());
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSpectator() || player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
        if (level instanceof ServerLevel server && player instanceof ServerPlayer user) {
            boolean used = switch (gear) {
                case HOOK -> attach(server, user, hand);
                case CANNON -> blast(server, user);
                case HORN -> pulse(server, user);
                case STAFF -> SwarmTask.gather(server, user);
                case FLUTE -> SwarmTask.harvest(server, user);
            };
            if (!used) return InteractionResultHolder.fail(stack);
            SoundEvent sound = switch (gear) {
                case HOOK -> SoundEvents.FISHING_BOBBER_THROW;
                case CANNON -> SoundEvents.FIRECHARGE_USE;
                case HORN -> SoundEvents.WARDEN_SONIC_BOOM;
                case STAFF -> SoundEvents.BEEHIVE_EXIT;
                case FLUTE -> SoundEvents.NOTE_BLOCK_FLUTE.value();
            };
            server.playSound(null, user.blockPosition(), sound, SoundSource.PLAYERS, .85f, gear == FieldGear.HORN ? 1.6f : 1f);
            player.getCooldowns().addCooldown(this, gear.cooldown);
            stack.hurtAndBreak(1, user, LivingEntity.getSlotForHand(hand));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private boolean attach(ServerLevel level, ServerPlayer player, InteractionHand hand) {
        var eye = player.getEyePosition();
        var hit = level.clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(24)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK || player.isPassenger() || eye.distanceTo(hit.getLocation()) < 1) {
            player.displayClientMessage(Component.literal("Aim at a solid surface within 24 blocks"), true);
            return false;
        }
        anchors.put(player, new Anchor(hit.getBlockPos(), hit.getLocation()));
        player.startUsingItem(hand);
        return true;
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return gear == FieldGear.HOOK ? 40 : 0; }

    @Override public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        if (user instanceof ServerPlayer player) anchors.remove(player);
    }

    @Override public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!(user instanceof ServerPlayer player) || !(level instanceof ServerLevel server)) return;
        Anchor anchor = anchors.get(player);
        Vec3 eye = player.getEyePosition();
        if (anchor == null || remaining <= 1 || player.isPassenger() || !level.hasChunkAt(anchor.block())
                || eye.distanceTo(anchor.point()) > 26 || eye.distanceTo(anchor.point()) < 1.25
                || !stillAttached(level, player, eye, anchor)) {
            anchors.remove(player);
            player.stopUsingItem();
            return;
        }
        Vec3 offset = anchor.point().subtract(eye);
        Vec3 pull = offset.normalize().scale(Math.min(1.25, offset.length() * .28));
        player.setDeltaMovement(player.getDeltaMovement().lerp(pull, .65));
        player.hurtMarked = true;
        player.fallDistance = 0;
        if (remaining % 2 == 0) {
            Vec3 start = eye.add(0, -.32, 0);
            int steps = (int) Math.ceil(offset.length() * 2);
            for (int i = 1; i <= steps; i++) {
                Vec3 point = start.lerp(anchor.point(), i / (double)steps);
                server.sendParticles(SILK, point.x, point.y, point.z, 1, 0, 0, 0, 0);
            }
        }
    }

    private boolean stillAttached(Level level, Player player, Vec3 eye, Anchor anchor) {
        var end = anchor.point().add(anchor.point().subtract(eye).normalize().scale(.03));
        var hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(anchor.block());
    }

    private boolean blast(ServerLevel level, ServerPlayer player) {
        Vec3 origin = player.getEyePosition();
        Vec3 aim = player.getLookAngle();
        for (int i = 1; i <= 8; i++) {
            Vec3 point = origin.add(aim.scale(i));
            if (level.clip(new ClipContext(origin, point, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) break;
            double spread = i * .095;
            level.sendParticles(ParticleTypes.FLAME, point.x, point.y, point.z, 9, spread, spread, spread, .025);
            level.sendParticles(ParticleTypes.CLOUD, point.x, point.y, point.z, 3, spread, spread, spread, .03);
        }
        for (var target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(8))) {
            Vec3 offset = target.getBoundingBox().getCenter().subtract(origin);
            if (target == player || target.isAlliedTo(player) || target.isSpectator() || offset.lengthSqr() > 64
                    || offset.normalize().dot(aim) < .91 || !player.hasLineOfSight(target)
                    || target instanceof Player other && !player.canHarmPlayer(other)) continue;
            if (target.hurt(level.damageSources().playerAttack(player), 10)) {
                target.knockback(1.4, -offset.x, -offset.z);
                target.igniteForSeconds(3);
            }
        }
        return true;
    }

    private boolean pulse(ServerLevel level, ServerPlayer player) {
        for (var target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(24))) {
            if (target == player || target.isSpectator() || player.distanceToSqr(target) > 576) continue;
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 160, 0, false, false), player);
            if (target instanceof Enemy && player.distanceToSqr(target) <= 144) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2), player);
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80), player);
            }
        }
        for (int i = 0; i < 36; i++) {
            double angle = i * Math.PI / 18;
            level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1, player.getZ(),
                    0, Math.cos(angle), .03, Math.sin(angle), .42);
        }
        return true;
    }
}
