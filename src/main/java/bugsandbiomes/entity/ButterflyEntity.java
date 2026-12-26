package bugsandbiomes.entity;

import bugsandbiomes.BugsAndBiomes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.FlyingEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;

public final class ButterflyEntity extends FlyingEntity {
    private static final TrackedData<Boolean> PANICKING =
            DataTracker.registerData(ButterflyEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final int PANIC_DURATION = 38;
    private static final double MAX_FLIGHT_HEIGHT = 4.0;

    private Vec3d flightTarget;
    private Vec3d dangerPosition;
    private int targetTicks;
    private int heightTargetTicks;
    private int panicTicks;
    private int terrainCheckTicks;
    private double groundHeight = Double.NaN;
    private double ceilingHeight = Double.POSITIVE_INFINITY;
    private double targetClearance;
    private boolean dodgeLeft;
    private boolean climbOnNextDodge;
    private float wingPhase;
    private boolean naturalSpawn;

    public ButterflyEntity(EntityType<? extends ButterflyEntity> type, World world) {
        super(type, world);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return createMobAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH, BugsAndBiomes.SMALL_BUG_HEALTH);
    }

    @Override
    protected void initDataTracker() {
        super.initDataTracker();
        dataTracker.startTracking(PANICKING, false);
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        boolean damaged = super.damage(source, amount);
        Entity attacker = source.getAttacker();
        if (damaged && isAlive() && attacker != null) {
            dangerPosition = attacker.getPos();
            panicTicks = PANIC_DURATION;
            targetTicks = 0;
            heightTargetTicks = 0;
            terrainCheckTicks = 0;
        }
        return damaged;
    }

    @Override
    protected void mobTick() {
        super.mobTick();
        boolean panicking = panicTicks > 0;
        dataTracker.set(PANICKING, panicking);
        if (--terrainCheckTicks <= 0) {
            updateTerrainHeights();
            terrainCheckTicks = 8;
        }

        Vec3d offset = horizontalFlightOffset();
        boolean reachedOrBlocked = flightTarget != null && (offset.lengthSquared() < 0.16 || horizontalCollision);
        if (--targetTicks <= 0 || reachedOrBlocked) {
            flightTarget = chooseFlightTarget(panicking);
            targetTicks = panicking ? 5 : 45 + random.nextInt(36);
            offset = horizontalFlightOffset();
        }

        Vec3d desiredVelocity = offset.normalize().multiply(panicking ? 0.23 : 0.085)
                .withAxis(Direction.Axis.Y, getDesiredVerticalSpeed(panicking));
        Vec3d velocity = getVelocity().lerp(desiredVelocity, panicking ? 0.68 : 0.22);
        velocity = velocity.withAxis(Direction.Axis.Y, limitVerticalSpeed(velocity.y));
        setVelocity(velocity);
        if (velocity.horizontalLengthSquared() > 0.0001) {
            float direction = (float) Math.toDegrees(MathHelper.atan2(velocity.z, velocity.x)) - 90.0f;
            setYaw(MathHelper.stepUnwrappedAngleTowards(getYaw(), direction, panicking ? 36.0f : 9.0f));
        }

        if (panicking && --panicTicks == 0) {
            targetTicks = 0;
            heightTargetTicks = 0;
            terrainCheckTicks = 0;
        }
    }

    private Vec3d horizontalFlightOffset() {
        return flightTarget == null ? Vec3d.ZERO : flightTarget.subtract(getPos()).withAxis(Direction.Axis.Y, 0);
    }

    private double getDesiredVerticalSpeed(boolean panicking) {
        double floor = Double.isNaN(groundHeight) ? getY() - MAX_FLIGHT_HEIGHT / 2 : groundHeight;
        if (--heightTargetTicks <= 0) {
            if (panicking) {
                if (panicTicks == PANIC_DURATION) {
                    climbOnNextDodge = getY() - floor < MAX_FLIGHT_HEIGHT / 2;
                }
                targetClearance = (climbOnNextDodge ? 3.45 : 0.15) + random.nextDouble() * 0.4;
                climbOnNextDodge = !climbOnNextDodge;
                heightTargetTicks = 7 + random.nextInt(4);
            } else {
                targetClearance = 0.2 + random.nextDouble() * 3.65;
                heightTargetTicks = 48 + random.nextInt(72);
            }
        }

        double targetHeight = Math.min(floor + targetClearance, ceilingHeight - getHeight() - 0.25);
        double correction = (targetHeight - getY()) * (panicking ? 0.4 : 0.12);
        double speedLimit = panicking ? 0.21 : 0.11;
        return MathHelper.clamp(correction, -speedLimit, speedLimit);
    }

    private double limitVerticalSpeed(double speed) {
        if (!Double.isNaN(groundHeight)) {
            double remainingClimb = groundHeight + MAX_FLIGHT_HEIGHT - getY();
            if (remainingClimb < 0) {
                return MathHelper.clamp(speed, -0.065, -0.018);
            }
            speed = Math.min(speed, remainingClimb * 0.25);
        }
        double clearance = ceilingHeight - getHeight() - 0.1 - getY();
        return Math.min(speed, Math.max(0, clearance * 0.25));
    }

    private void updateTerrainHeights() {
        World world = getWorld();
        Vec3d origin = getPos().add(0, getHeight() * 0.5, 0);
        Vec3d groundProbe = origin.withAxis(Direction.Axis.Y, Math.min(origin.y, world.getTopY()));
        BlockHitResult below = world.raycast(new RaycastContext(groundProbe,
                origin.withAxis(Direction.Axis.Y, world.getBottomY()), RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.ANY, this));
        groundHeight = below.getType() == HitResult.Type.MISS ? Double.NaN : below.getPos().y;

        BlockHitResult above = world.raycast(new RaycastContext(origin, origin.add(0, 4.5, 0),
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, this));
        ceilingHeight = above.getType() == HitResult.Type.MISS ? Double.POSITIVE_INFINITY : above.getPos().y;
    }

    private Vec3d chooseFlightTarget(boolean panicking) {
        Vec3d position = getPos();
        Vec3d away = Vec3d.ZERO;
        if (panicking) {
            away = position.subtract(dangerPosition).withAxis(Direction.Axis.Y, 0).normalize();
            if (away.lengthSquared() == 0) {
                away = Vec3d.fromPolar(0, getYaw());
            }
            dodgeLeft = !dodgeLeft;
        }

        Vec3d centerOffset = new Vec3d(0, getHeight() * 0.5, 0);
        World world = getWorld();
        for (int attempt = 0; attempt < 6; attempt++) {
            Vec3d target;
            if (panicking && attempt < 4) {
                float turn = (dodgeLeft ? -1 : 1) * (0.6f + random.nextFloat() * 0.45f);
                Vec3d dodge = away.rotateY(attempt < 2 ? turn : -turn);
                target = position.add(dodge.multiply(3.0));
            } else {
                Vec3d heading = getVelocity().withAxis(Direction.Axis.Y, 0);
                if (heading.lengthSquared() < 0.0001) {
                    heading = Vec3d.fromPolar(0, getYaw()).withAxis(Direction.Axis.Y, 0);
                }
                heading = heading.normalize();
                float turn = (float) (random.nextDouble() * MathHelper.TAU);
                double distance = 5.0 + random.nextDouble() * 4.0;
                target = position.add(heading.rotateY(turn).multiply(distance))
                        .withAxis(Direction.Axis.Y, position.y);
            }

            if (squaredDistanceTo(target) > 0.25 && world.isInBuildLimit(BlockPos.ofFloored(target))
                    && world.isSpaceEmpty(this, getBoundingBox().offset(target.subtract(position)))
                    && world.raycast(new RaycastContext(position.add(centerOffset), target.add(centerOffset),
                            RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, this)).getType()
                            == HitResult.Type.MISS) {
                return target;
            }
        }
        return null;
    }

    @Override
    public void tickMovement() {
        super.tickMovement();
        wingPhase = (wingPhase + wingSpeed()) % MathHelper.TAU;
    }

    private float wingSpeed() {
        return isPanicking() ? 1.22f : 0.53f;
    }

    public float getWingPhase(float tickDelta) {
        return wingPhase - (1.0f - tickDelta) * wingSpeed();
    }

    public boolean isPanicking() {
        return dataTracker.get(PANICKING);
    }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) {
        return naturalSpawn;
    }

    @Override
    public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason reason,
                                 EntityData data, NbtCompound nbt) {
        naturalSpawn = reason == SpawnReason.NATURAL || reason == SpawnReason.CHUNK_GENERATION;
        return super.initialize(world, difficulty, reason, data, nbt);
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putBoolean("NaturalSpawn", naturalSpawn);
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        naturalSpawn = nbt.getBoolean("NaturalSpawn");
    }
}
