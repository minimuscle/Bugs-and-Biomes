package bugsandbiomes.entity;

import bugsandbiomes.BugsAndBiomes;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.EscapeDangerGoal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public final class LadybugEntity extends PathAwareEntity {
    private static final double PANIC_SPEED = 1.65;
    private static final int ESCAPE_FLIGHT_TICKS = 30;
    private static final int TAKEOFF_TICKS = 7;
    private static final TrackedData<Boolean> FLUTTERING =
            DataTracker.registerData(LadybugEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    private int escapeFlightTicks;
    private Vec3d escapeDirection = Vec3d.ZERO;
    private float shellOpening;
    private float previousShellOpening;

    public LadybugEntity(EntityType<? extends LadybugEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, BugsAndBiomes.SMALL_BUG_HEALTH)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.18);
    }

    @Override
    protected void initDataTracker() {
        super.initDataTracker();
        dataTracker.startTracking(FLUTTERING, false);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new EscapeDangerGoal(this, PANIC_SPEED));
        goalSelector.add(2, new WanderAroundFarGoal(this, 1.0));
        goalSelector.add(3, new LookAroundGoal(this));
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        boolean damaged = super.damage(source, amount);
        if (damaged && canFlutter() && source.getAttacker() != null) {
            Vec3d away = getPos().subtract(source.getAttacker().getPos()).withAxis(Direction.Axis.Y, 0).normalize();
            escapeDirection = away.lengthSquared() > 0 ? away : Vec3d.fromPolar(0, getYaw());
            escapeFlightTicks = ESCAPE_FLIGHT_TICKS;
        }
        return damaged;
    }

    @Override
    public void travel(Vec3d movementInput) {
        if (escapeFlightTicks > 0 && canFlutter()) {
            double runInput = getAttributeValue(EntityAttributes.GENERIC_MOVEMENT_SPEED) * PANIC_SPEED;
            // Match vanilla's sustained running speed on ordinary ground, including input damping and ground drag.
            double flightSpeed = runInput * runInput * 0.98 / (1.0 - 0.6 * 0.91);
            double lift = escapeFlightTicks > ESCAPE_FLIGHT_TICKS - TAKEOFF_TICKS ? 0.16 : 0;
            setVelocity(escapeDirection.multiply(flightSpeed).withAxis(Direction.Axis.Y, lift));
            setYaw((float) Math.toDegrees(MathHelper.atan2(escapeDirection.z, escapeDirection.x)) - 90.0f);
            super.travel(Vec3d.ZERO);
            escapeFlightTicks--;
            return;
        }

        escapeFlightTicks = 0;
        super.travel(movementInput);
    }

    @Override
    public void tickMovement() {
        super.tickMovement();

        if (!getWorld().isClient) {
            Vec3d velocity = getVelocity();
            boolean airborne = canFlutter() && !isOnGround();
            boolean descending = airborne && velocity.y < 0;
            if (descending) {
                setVelocity(velocity.multiply(1.0, 0.6, 1.0));
            }
            dataTracker.set(FLUTTERING, airborne && (descending || escapeFlightTicks > 0));
        }

        previousShellOpening = shellOpening;
        shellOpening = MathHelper.clamp(shellOpening + (dataTracker.get(FLUTTERING) ? 0.35f : -0.25f), 0.0f, 1.0f);
    }

    public float getShellOpening(float tickDelta) {
        return MathHelper.lerp(tickDelta, previousShellOpening, shellOpening);
    }

    private boolean canFlutter() {
        return isAlive() && !isTouchingWater() && !isInLava() && !hasVehicle();
    }

    @Override
    public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) {
        return false;
    }
}
