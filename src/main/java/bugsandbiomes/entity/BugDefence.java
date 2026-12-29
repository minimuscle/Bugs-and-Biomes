package bugsandbiomes.entity;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

/** Only the individual that took damage remembers its attacker. */
final class BugDefence {
    private static final int PURSUIT_TICKS = 200;
    private static final int ATTACK_INTERVAL = 30;
    private static final double MAX_DISTANCE = 16;
    private final Mob bug;
    private Player attacker;
    private int expires;
    private int nextAttack;

    BugDefence(Mob bug) {
        this.bug = bug;
    }

    void provoke(Player player) {
        attacker = player;
        expires = bug.tickCount + PURSUIT_TICKS;
    }

    Player target() {
        if (attacker != null && (bug.tickCount >= expires || !attacker.isAlive()
                || attacker.level() != bug.level() || attacker.isCreative() || attacker.isSpectator()
                || !bug.canAttack(attacker) || bug.distanceToSqr(attacker) > MAX_DISTANCE * MAX_DISTANCE)) {
            attacker = null;
        }
        return attacker;
    }

    Player tick() {
        Player player = target();
        if (player != null && bug.tickCount >= nextAttack
                && bug.getBoundingBox().inflate(.45).intersects(player.getBoundingBox())
                && bug.hasLineOfSight(player)) {
            nextAttack = bug.tickCount + ATTACK_INTERVAL;
            player.hurt(bug.damageSources().mobAttack(bug), 2.0f);
        }
        return player;
    }
}
