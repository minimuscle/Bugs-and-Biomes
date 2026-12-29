package bugsandbiomes.entity;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.SpeciesProfile;
import bugsandbiomes.BugSounds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;

public final class BeetleEntity extends PathfinderMob implements BugRelease.Tracked {
    private static final double PANIC_SPEED = 1.65;
    private static final int ESCAPE_FLIGHT_TICKS = 30;
    private static final int TAKEOFF_TICKS = 7;
    private static final EntityDataAccessor<Boolean> FLUTTERING =
            SynchedEntityData.defineId(BeetleEntity.class, EntityDataSerializers.BOOLEAN);

    private final BugDefence defence = new BugDefence(this);
    private int escapeFlightTicks;
    private int hopCooldown;
    private boolean wild;
    private SwarmTask task;

    void assign(SwarmTask task) {
        this.task = task;
        goalSelector.removeAllGoals(goal -> true);
    }

    public boolean summoned() { return task != null; }

    @Override public boolean shouldBeSaved() { return !summoned() && super.shouldBeSaved(); }

    private SpeciesProfile profile;
    private final BugSounds sounds = new BugSounds(this);
    private SpeciesProfile profile() {
        if (profile == null) profile = SpeciesProfile.of(getType());
        return profile;
    }
    private Vec3 escapeDirection = Vec3.ZERO;
    private float shellOpening;
    private float previousShellOpening;

    public BeetleEntity(EntityType<? extends BeetleEntity> type, Level world) {
        super(type, world);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes()
                .add(Attributes.MAX_HEALTH, BugsAndBiomes.SMALL_BUG_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, 0.18);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FLUTTERING, false);
    }

    @Override
    protected void registerGoals() {
        if (!profile().aquatic()) goalSelector.addGoal(0, new FloatGoal(this));
        if (profile().retaliates()) goalSelector.addGoal(1, new PursueAttacker());
        goalSelector.addGoal(2, new PanicGoal(this, PANIC_SPEED));
        if (!profile().aquatic()) {
            double pace = switch (profile().motion()) {
                case "creep" -> .38; case "scuttle" -> 1.38; case "hop" -> 1.16; default -> .88;
            };
            goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, pace,
                    profile().motion().equals("scuttle") ? 18 : 44));
        }
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
    }

    private final class PursueAttacker extends Goal {
        PursueAttacker() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override public boolean canUse() { return defence.target() != null; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void stop() { getNavigation().stop(); }

        @Override public void tick() {
            Player target = defence.tick();
            if (target == null) return;
            getLookControl().setLookAt(target, 30, 30);
            if (!onWater() && (getNavigation().isDone() || tickCount % 8 == 0)) {
                getNavigation().moveTo(target, PANIC_SPEED);
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        float previousHealth = getHealth();
        boolean damaged = super.hurt(source, amount);
        if (damaged && getHealth() < previousHealth && isAlive() && !level().isClientSide && profile().retaliates()
                && source.getEntity() instanceof Player player) {
            defence.provoke(player);
        } else if (damaged && canFlutter() && source.getEntity() != null) {
            Vec3 away = position().subtract(source.getEntity().position()).with(Direction.Axis.Y, 0).normalize();
            escapeDirection = away.lengthSqr() > 0 ? away : Vec3.directionFromRotation(0, getYRot());
            escapeFlightTicks = ESCAPE_FLIGHT_TICKS;
        }
        return damaged;
    }

    private Vec3 exhibitTarget;
    private int visitTicks;
    private boolean climbing;
    public void visit(Vec3 point, boolean hanging) {
        climbing=hanging;
        exhibitTarget=point;
        visitTicks=100;
    }

    public void attractTo(Vec3 point) {
        if (!summoned() && defence.target()==null && distanceToSqr(point)>3 && getLastDamageSource()==null)
            getNavigation().moveTo(point.x,point.y,point.z,1.05);
    }

    private boolean onWater() {
        return profile().aquatic() && (isInWater()
                || level().getFluidState(blockPosition().below()).is(net.minecraft.tags.FluidTags.WATER));
    }

    @Override
    public void travel(Vec3 movementInput) {
        if (onWater()) {
            if (!level().isClientSide) {
                Player target = defence.target();
                if (target != null) {
                    Vec3 offset = target.position().subtract(position());
                    Vec3 direction = offset.with(Direction.Axis.Y, 0).normalize().scale(.17);
                    double lift = profile().motion().equals("swim") && target.isInWater()
                            ? Mth.clamp(offset.y, -.12, .12) : isInWater() ? .064 : -.03;
                    setDeltaMovement(direction.with(Direction.Axis.Y, lift));
                    move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
                    return;
                }
                if (horizontalCollision || tickCount % 30 == 0) setYRot(getYRot()+random.nextFloat()*160-80);
                boolean dive = profile().motion().equals("swim") && tickCount % 120 < 48;
                var direction = Vec3.directionFromRotation(0,getYRot()).scale(.066);
                var next = net.minecraft.core.BlockPos.containing(position().add(direction.scale(8)).add(0,-.3,0));
                if (!level().getFluidState(next).is(net.minecraft.tags.FluidTags.WATER)) {
                    setYRot(getYRot()+150);
                    direction = direction.reverse();
                }
                double lift = dive ? -.029 : isInWater() ? .064 : -.03;
                setDeltaMovement(direction.with(Direction.Axis.Y, lift));
                move(net.minecraft.world.entity.MoverType.SELF,getDeltaMovement());
            }
            return;
        }
        if (escapeFlightTicks > 0 && canFlutter()) {
            double runInput = getAttributeValue(Attributes.MOVEMENT_SPEED) * PANIC_SPEED;
            // Match vanilla's sustained running speed on ordinary ground, including input damping and ground drag.
            double flightSpeed = runInput * runInput * 0.98 / (1.0 - 0.6 * 0.91);
            double lift = escapeFlightTicks > ESCAPE_FLIGHT_TICKS - TAKEOFF_TICKS ? 0.16 : 0;
            setDeltaMovement(escapeDirection.scale(flightSpeed).with(Direction.Axis.Y, lift));
            setYRot((float) Math.toDegrees(Mth.atan2(escapeDirection.z, escapeDirection.x)) - 90.0f);
            super.travel(Vec3.ZERO);
            escapeFlightTicks--;
            return;
        }

        escapeFlightTicks = 0;
        super.travel(movementInput);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (task != null && level() instanceof net.minecraft.server.level.ServerLevel server) {
            task.tick(this, server);
            return;
        }
        sounds.tick(this);

        if (!level().isClientSide) {
            if (visitTicks>0) {
                if (defence.target()!=null || hurtTime>0) visitTicks=0;
                else {
                    visitTicks--;
                    var offset=exhibitTarget.subtract(position());
                    if (offset.horizontalDistanceSqr()>.36) {
                        if (visitTicks%10==9) getNavigation().moveTo(exhibitTarget.x,exhibitTarget.y,exhibitTarget.z,.95);
                    } else if (climbing || Math.abs(offset.y)<1.5) {
                        getNavigation().stop();
                        setDeltaMovement(offset.scale(.25).with(Direction.Axis.Y,Mth.clamp(offset.y*.25,-.1,.1)+.08));
                    }
                }
            }
            if (profile().aquatic()) setAirSupply(getMaxAirSupply());
            if (profile().motion().equals("hop") && defence.target() == null && onGround() && --hopCooldown <= 0) {
                hopCooldown = 35 + random.nextInt(55);
                setDeltaMovement(Vec3.directionFromRotation(0,getYRot()).scale(.19).with(Direction.Axis.Y,.34));
                hasImpulse = true;
            }
            Vec3 velocity = getDeltaMovement();
            boolean airborne = canFlutter() && !onGround();
            boolean descending = airborne && velocity.y < 0;
            if (descending) {
                setDeltaMovement(velocity.multiply(1.0, 0.6, 1.0));
            }
            entityData.set(FLUTTERING, airborne && (descending || escapeFlightTicks > 0));
        }

        previousShellOpening = shellOpening;
        shellOpening = Mth.clamp(shellOpening + (entityData.get(FLUTTERING) ? 0.35f : -0.25f), 0.0f, 1.0f);
    }

    public float getShellOpening(float tickDelta) {
        return Mth.lerp(tickDelta, previousShellOpening, shellOpening);
    }

    private boolean canFlutter() {
        return profile().motion().equals("beetle") && isAlive() && !isInWater() && !isInLava() && !isPassenger();
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float damageMultiplier, DamageSource source) {
        return false;
    }

    private final BugRelease release = new BugRelease();

    @Override public BugRelease releaseState() { return release; }

    @Override public boolean isPersistenceRequired() {
        return super.isPersistenceRequired() || release.protectedNow();
    }

    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        return wild || (release.released() && !release.protectedNow());
    }


    @Override public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor level,
            net.minecraft.world.DifficultyInstance difficulty, net.minecraft.world.entity.MobSpawnType reason,
            net.minecraft.world.entity.SpawnGroupData data) {
        wild = reason == net.minecraft.world.entity.MobSpawnType.NATURAL || reason == net.minecraft.world.entity.MobSpawnType.CHUNK_GENERATION;
        return super.finalizeSpawn(level,difficulty,reason,data);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        release.save(tag);
        tag.putBoolean("NaturalSpawn",wild);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(release.load(tag));
        wild = tag.contains("NaturalSpawn") ? tag.getBoolean("NaturalSpawn") : getType() != BugsAndBiomes.LADYBUG.get();
    }
}
