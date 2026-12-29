package bugsandbiomes.entity;

import bugsandbiomes.BugsAndBiomes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder
@PrefixGameTestTemplate(false)
public class DefenceTest {
    @GameTest(template = "bastion/mobs/empty")
    public static void onlyRetaliateAgainstAttacker(GameTestHelper helper) {
        var level = helper.getLevel();
        var position = helper.absolutePos(BlockPos.ZERO).above(5).getCenter();
        for (String id : new String[]{"redback_spider", "common_wasp", "raft_spider",
                "house_centipede", "emperor_scorpion", "ladybug", "bee_fly", "pill_millipede"}) {
            var player = helper.makeMockPlayer(GameType.SURVIVAL);
            var bystander = helper.makeMockPlayer(GameType.SURVIVAL);
            player.setPos(position.add(.4, 0, 0));
            bystander.setPos(position);
            var bug = (Mob) BuiltInRegistries.ENTITY_TYPE.get(BugsAndBiomes.id(id)).create(level);
            bug.setPos(position);
            bug.setNoGravity(true);
            level.addFreshEntity(bug);
            float health = player.getHealth();
            bug.tick();
            helper.assertTrue(player.getHealth() == health, id + " attacked unprovoked");
            bug.hurt(level.damageSources().playerAttack(player), 1);
            for (int tick = 0; tick < 6; tick++) {
                bug.setPos(position);
                bug.tick();
            }
            boolean passive = id.equals("ladybug") || id.equals("bee_fly") || id.equals("pill_millipede");
            helper.assertTrue((player.getHealth() < health) != passive, id + " wrong response");
            helper.assertTrue(bystander.getHealth() == bystander.getMaxHealth(), id + " hit a bystander");
            bug.discard();
        }
        helper.succeed();
    }
}
