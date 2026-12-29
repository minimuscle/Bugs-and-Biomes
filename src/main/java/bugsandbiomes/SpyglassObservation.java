package bugsandbiomes;

import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraft.world.entity.EquipmentSlot;
import bugsandbiomes.item.ArmourTrait;
import bugsandbiomes.entity.BeetleEntity;
import bugsandbiomes.entity.ButterflyEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;

import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

public final class SpyglassObservation {
    private static final String TARGET = "bugsandbiomes:focus";
    private static final int DURATION = 30;

    private SpyglassObservation() {}

    public static void tick(LivingEntityUseItemEvent.Tick event) {
        if (!event.getItem().is(Items.SPYGLASS) || !(event.getEntity() instanceof ServerPlayer player)) return;
        observe(player, event.getDuration() == event.getItem().getUseDuration(player), event.getDuration() % 20 == 0);
    }

    public static void goggles(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()
                || !ArmourTrait.OBSERVATION_GOGGLES.installed(player.getItemBySlot(EquipmentSlot.HEAD))
                || player.getUseItem().is(Items.SPYGLASS)) return;
        observe(player, false, false);
    }

    private static void observe(ServerPlayer player, boolean starting, boolean remind) {
        Level level = player.level();
        var eye = player.getEyePosition();
        var end = level.clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(32)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
        LivingEntity target = null;
        double nearest = Double.MAX_VALUE;
        for (LivingEntity bug : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(0.3),
                entity -> entity.isAlive() && (entity instanceof ButterflyEntity || entity instanceof BeetleEntity))) {
            if (bug instanceof BeetleEntity helper && helper.summoned()) continue;
            var hit = bug.getBoundingBox().inflate(.18).clip(eye, end);
            if (hit.isEmpty() || !player.hasLineOfSight(bug)) continue;
            double distance = hit.get().distanceToSqr(eye);
            if (distance < nearest) {
                nearest = distance;
                target = bug;
            }
        }
        var data = player.getPersistentData();
        if (target == null) {
            data.remove(TARGET);
            return;
        }
        String species = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).getPath();
        var journal = Research.journal(player);
        if ((journal.getInt(species) & Research.OBSERVED) != 0) {
            if (remind) player.displayClientMessage(Component.literal("Observed ").append(target.getType().getDescription()), true);
            return;
        }
        if (starting || !target.getUUID().toString().equals(data.getString(TARGET))
                || data.getInt(TARGET + "_last") != player.tickCount - 1) {
            data.putString(TARGET, target.getUUID().toString());
            data.putInt(TARGET + "_start", player.tickCount);
        }
        data.putInt(TARGET + "_last", player.tickCount);
        int ticks = player.tickCount - data.getInt(TARGET + "_start") + 1;
        if (ticks >= DURATION) {
            journal.putInt(species, journal.getInt(species) | Research.OBSERVED);
            player.displayClientMessage(Component.literal("Observed ").append(target.getType().getDescription()), true);
            data.remove(TARGET);
        } else if (ticks % 3 == 0) {
            player.displayClientMessage(Component.literal("Observing  " + ticks * 100 / DURATION + "%"), true);
        }
    }
}
