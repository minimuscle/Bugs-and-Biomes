package bugsandbiomes.entity;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.SpeciesProfile;
import bugsandbiomes.BugSounds;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.Level;

public final class ButterflyEntity extends FlyingMob implements BugRelease.Tracked {
    private static final EntityDataAccessor<Boolean> PANICKING =
            SynchedEntityData.defineId(ButterflyEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int PANIC_DURATION = 38;
    private static final double MAX_FLIGHT_HEIGHT = 6.0;
    private final BugDefence defence = new BugDefence(this);
    private final boolean retaliates;
    private final String motion;
    private final boolean flowerVisitor;
    private BlockPos blossom;
    private int flowerCooldown;
    private int visitTicks;

    private Vec3 attraction;
    private int attractionUntil;
    private boolean nightOnly;
    public void attractTo(Vec3 point, boolean sheet) {
        if (attractionUntil > tickCount && attraction != null && distanceToSqr(attraction) < distanceToSqr(point)) return;
        nightOnly = sheet;
        attraction = point;
        attractionUntil = tickCount + 50;
    }

    private Vec3 flightTarget;
    private Vec3 dangerPosition;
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
    private final BugSounds sounds = new BugSounds(this);

    public ButterflyEntity(EntityType<? extends ButterflyEntity> type, Level world) {
        super(type, world);
        var species = SpeciesProfile.of(type);
        motion = species.motion();
        retaliates = species.retaliates();
        flowerVisitor = motion.equals("flutter") || species.group().equals("Bees & wasps")
                || species.group().equals("Flies") || species.id().equals("hummingbird_hawk_moth");
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, BugsAndBiomes.SMALL_BUG_HEALTH);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PANICKING, false);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        float previousHealth = getHealth();
        boolean damaged = super.hurt(source, amount);
        Entity attacker = source.getEntity();
        if (damaged && isAlive() && attacker != null) {
            if (retaliates && getHealth() < previousHealth && attacker instanceof Player player && !level().isClientSide) {
                defence.provoke(player);
                panicTicks = 0;
                blossom = null;
                flightTarget = null;
            } else {
                dangerPosition = attacker.position();
                panicTicks = PANIC_DURATION;
            }
            targetTicks = 0;
            heightTargetTicks = 0;
            terrainCheckTicks = 0;
        }
        return damaged;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        Player target = defence.tick();
        if (target != null) {
            entityData.set(PANICKING, false);
            Vec3 offset = target.getBoundingBox().getCenter().subtract(position());
            Vec3 velocity = getDeltaMovement().lerp(offset.normalize().scale(Math.min(.24, offset.length())), .55);
            setDeltaMovement(velocity);
            faceVelocity(velocity, 36.0f);
            return;
        }
        boolean panicking = panicTicks > 0;
        entityData.set(PANICKING, panicking);
        if (--terrainCheckTicks <= 0) {
            updateTerrainHeights();
            terrainCheckTicks = 8;
        }

        if (nightOnly && attraction != null && !bugsandbiomes.habitat.Habitat.night(level().getDayTime())) attraction = null;
        if (!panicking && attraction != null && tickCount < attractionUntil && !horizontalCollision) {
            blossom = null;
            targetTicks = 0;
            Vec3 offset = attraction.subtract(position());
            Vec3 velocity = getDeltaMovement().lerp(offset.normalize().scale(Math.min(.15,offset.length()*.25)),.32);
            setDeltaMovement(velocity);
            faceVelocity(velocity,15);
            return;
        }
        if (flowerCooldown > 0) flowerCooldown--;
        if (blossom != null && (panicking || horizontalCollision || --visitTicks <= 0
                || !level().getBlockState(blossom).is(BlockTags.FLOWERS))) {
            blossom = null;
            targetTicks = heightTargetTicks = 0;
        }
        if (!panicking && flowerCooldown == 0 && flowerVisitor) {
            flowerCooldown = 175 + random.nextInt(140);
            seekFlower();
        }
        Vec3 move = horizontalFlightOffset();
        boolean reachedOrBlocked = flightTarget != null && (move.lengthSqr() < 0.16 || horizontalCollision);
        if (blossom == null && (--targetTicks <= 0 || reachedOrBlocked)) {
            flightTarget = chooseFlightTarget(panicking);
            targetTicks = panicking ? 5 : motion.equals("dart") ? 12 + random.nextInt(23) : 45 + random.nextInt(36);
            move = horizontalFlightOffset();
        }

        double cruise = switch (motion) {
            case "dart" -> targetTicks < 7 ? .015 : .17;
            case "hover" -> tickCount % 56 < 19 ? .008 : .12;
            case "glow" -> .043;
            case "moth" -> .068;
            default -> .085;
        };
        if (blossom != null) cruise = Math.min(.105, move.length() * .2);
        Vec3 desiredVelocity = move.normalize().scale(panicking ? 0.23 : cruise)
                .with(Direction.Axis.Y, getDesiredVerticalSpeed(panicking));
        Vec3 velocity = getDeltaMovement().lerp(desiredVelocity, panicking ? 0.68 : 0.22);
        velocity = velocity.with(Direction.Axis.Y, limitVerticalSpeed(velocity.y));
        setDeltaMovement(velocity);
        faceVelocity(velocity, panicking ? 36.0f : 9.0f);

        if (panicking && --panicTicks == 0) {
            targetTicks = 0;
            heightTargetTicks = 0;
            terrainCheckTicks = 0;
        }
    }

    private void faceVelocity(Vec3 velocity, float turnSpeed) {
        if (velocity.horizontalDistanceSqr() > 0.0001) {
            float direction = (float) Math.toDegrees(Mth.atan2(velocity.z, velocity.x)) - 90.0f;
            setYRot(Mth.approachDegrees(getYRot(), direction, turnSpeed));
        }
    }

    private void seekFlower() {
        BlockPos origin = blockPosition();
        if (!level().hasChunksAt(origin.offset(-5,-6,-5), origin.offset(5,2,5))) return;
        for (var pos : BlockPos.withinManhattan(origin,5,6,5)) {
            if (pos.getY() > origin.getY()+2 || !level().getBlockState(pos).is(BlockTags.FLOWERS)) continue;
            Vec3 target = Vec3.atBottomCenterOf(pos).add(0,.83,0);
            if (!level().noCollision(this,getBoundingBox().move(target.subtract(position())))
                    || level().clip(new ClipContext(position(),target,ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,this)).getType() != HitResult.Type.MISS) continue;
            flightTarget = target;
            blossom = pos.immutable();
            visitTicks = 90 + random.nextInt(40);
            break;
        }
    }

    private Vec3 horizontalFlightOffset() {
        return flightTarget == null ? Vec3.ZERO : flightTarget.subtract(position()).with(Direction.Axis.Y, 0);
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
                double range = switch (motion) {
                    case "dart", "glow" -> 1.6;
                    case "hover" -> 2.5;
                    default -> 5.25;
                };
                targetClearance = .28 + random.nextDouble() * range;
                heightTargetTicks = 48 + random.nextInt(72);
            }
        }

        double desired = blossom == null ? floor + targetClearance : flightTarget.y;
        if (!panicking) desired += Math.sin((tickCount + getId()) * .18) * (blossom == null ? .23 : .045);
        double targetHeight = Math.min(desired, ceilingHeight - getBbHeight() - 0.14);
        if (isInWater() || isInLava()) return .16;
        double correction = (targetHeight - getY()) * (panicking ? 0.4 : 0.12);
        double speedLimit = panicking ? 0.21 : 0.11;
        return Mth.clamp(correction, -speedLimit, speedLimit);
    }

    private double limitVerticalSpeed(double speed) {
        if (!Double.isNaN(groundHeight)) {
            double remainingClimb = groundHeight + MAX_FLIGHT_HEIGHT - getY();
            if (remainingClimb < 0) {
                return Mth.clamp(speed, -0.065, -0.018);
            }
            speed = Math.min(speed, remainingClimb * 0.25);
        }
        double clearance = ceilingHeight - getBbHeight() - 0.1 - getY();
        return Math.min(speed, Math.max(0, clearance * 0.25));
    }

    private void updateTerrainHeights() {
        Level world = level();
        Vec3 origin = position().add(0, getBbHeight() * 0.5, 0);
        Vec3 groundProbe = origin.with(Direction.Axis.Y, Math.min(origin.y, world.getMaxBuildHeight()));
        BlockHitResult below = world.clip(new ClipContext(groundProbe,
                origin.add(0,-12,0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.ANY, this));
        groundHeight = below.getType() == HitResult.Type.MISS ? origin.y - 12 : below.getLocation().y;

        BlockHitResult above = world.clip(new ClipContext(origin, origin.add(0, 4.5, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        ceilingHeight = above.getType() == HitResult.Type.MISS ? Double.POSITIVE_INFINITY : above.getLocation().y;
    }

    private Vec3 chooseFlightTarget(boolean panicking) {
        Vec3 position = position();
        Vec3 away = Vec3.ZERO;
        if (panicking) {
            away = position.subtract(dangerPosition).with(Direction.Axis.Y, 0).normalize();
            if (away.lengthSqr() == 0) {
                away = Vec3.directionFromRotation(0, getYRot());
            }
            dodgeLeft = !dodgeLeft;
        }

        Vec3 centerOffset = new Vec3(0, getBbHeight() * 0.5, 0);
        Level world = level();
        for (int attempt = 0; attempt < 6; attempt++) {
            Vec3 target;
            if (panicking && attempt < 4) {
                float turn = (dodgeLeft ? -1 : 1) * (0.6f + random.nextFloat() * 0.45f);
                Vec3 dodge = away.yRot(attempt < 2 ? turn : -turn);
                target = position.add(dodge.scale(3.0));
            } else {
                Vec3 heading = getDeltaMovement().with(Direction.Axis.Y, 0);
                if (heading.lengthSqr() < 0.0001) {
                    heading = Vec3.directionFromRotation(0, getYRot()).with(Direction.Axis.Y, 0);
                }
                heading = heading.normalize();
                float turn = (float) (random.nextDouble() * Mth.TWO_PI);
                double distance = 5.0 + random.nextDouble() * 4.0;
                target = position.add(heading.yRot(turn).scale(distance))
                        .with(Direction.Axis.Y, position.y);
            }

            if (distanceToSqr(target) > 0.25 && world.isInWorldBounds(BlockPos.containing(target))
                    && world.hasChunkAt(BlockPos.containing(target))
                    && (world.dimension() != Level.END || world.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                    Mth.floor(target.x), Mth.floor(target.z)) > world.getMinBuildHeight())
                    && world.noCollision(this, getBoundingBox().move(target.subtract(position)))
                    && world.clip(new ClipContext(position.add(centerOffset), target.add(centerOffset),
                            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType()
                            == HitResult.Type.MISS) {
                return target;
            }
        }
        return null;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        sounds.tick(this);
        wingPhase = (wingPhase + wingSpeed()) % Mth.TWO_PI;
    }

    private float wingSpeed() {
        return isPanicking() ? 1.22f : motion.equals("hover") || motion.equals("dart") ? 1.45f : .53f;
    }

    public float getWingPhase(float tickDelta) {
        return wingPhase - (1.0f - tickDelta) * wingSpeed();
    }

    public boolean isPanicking() {
        return entityData.get(PANICKING);
    }

    private final BugRelease release = new BugRelease();

    @Override public BugRelease releaseState() { return release; }

    @Override public boolean isPersistenceRequired() {
        return super.isPersistenceRequired() || release.protectedNow();
    }

    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        return naturalSpawn || (release.released() && !release.protectedNow());
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty, MobSpawnType reason,
                                 SpawnGroupData data) {
        naturalSpawn = reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION;
        return super.finalizeSpawn(world, difficulty, reason, data);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag nbt) {
        super.addAdditionalSaveData(nbt);
        release.save(nbt);
        nbt.putBoolean("NaturalSpawn", naturalSpawn);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag nbt) {
        super.readAdditionalSaveData(release.load(nbt));
        naturalSpawn = nbt.getBoolean("NaturalSpawn");
    }
}
