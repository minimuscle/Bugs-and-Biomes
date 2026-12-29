package bugsandbiomes.block;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.Dissection;
import bugsandbiomes.Research;
import bugsandbiomes.entity.BeetleEntity;
import bugsandbiomes.item.FieldGear;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.UUID;

@GameTestHolder
@PrefixGameTestTemplate(false)
public class FieldGearTest {
    private static ServerPlayer tester(GameTestHelper helper) {
        var player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "GearTester"));
        var pos = helper.absolutePos(BlockPos.ZERO).above(5);
        player.moveTo(pos.getX()+.5, pos.getY(), pos.getZ()+.5, 0, 0);
        player.setYHeadRot(0);
        return player;
    }

    private static void activate(GameTestHelper helper, ServerPlayer player, FieldGear gear) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(gear.item()));
        gear.item().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getCooldowns().isOnCooldown(gear.item()), "Activation " + gear.id);
    }

    @GameTest(template = "bastion/mobs/empty")
    public static void equipment(GameTestHelper helper) {
        var player = tester(helper);
        var level = helper.getLevel();
        var origin = player.blockPosition();
        var target = EntityType.HUSK.create(level);
        target.moveTo(origin.south(4).getCenter());
        target.setNoAi(true);
        level.addFreshEntity(target);
        level.setBlockAndUpdate(origin.south(2).above(), Blocks.STONE.defaultBlockState());
        activate(helper, player, FieldGear.HORN);
        helper.assertTrue(target.hasEffect(MobEffects.GLOWING) && target.hasEffect(MobEffects.WEAKNESS), "Pulse across wall");
        activate(helper, player, FieldGear.CANNON);
        helper.assertTrue(target.getHealth() == target.getMaxHealth(), "Spray blocked");
        level.removeBlock(origin.south(2).above(), false);
        player.getCooldowns().removeCooldown(FieldGear.CANNON.item());
        activate(helper, player, FieldGear.CANNON);
        helper.assertTrue(target.getHealth() < target.getMaxHealth() && target.isOnFire(), "Hot spray");
        level.setBlockAndUpdate(origin.south(7).above(), Blocks.STONE.defaultBlockState());
        activate(helper, player, FieldGear.HOOK);
        player.getMainHandItem().onUseTick(level, player, 39);
        helper.assertTrue(player.getDeltaMovement().z > .5, "Hook pulls toward anchor");
        player.releaseUsingItem();
        helper.assertTrue(!player.isUsingItem() && player.getDeltaMovement().z > .5, "Release retains momentum");
        target.discard();
        helper.succeed();
    }

    @GameTest(template = "bastion/mobs/empty", timeoutTicks = 200)
    public static void swarm(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = tester(helper);
        var origin = player.blockPosition();
        for (var pos : BlockPos.betweenClosed(origin.offset(-2,-1,-2), origin.offset(2,-1,6)))
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        var crop = origin.north(2);
        level.setBlockAndUpdate(crop.below(), Blocks.FARMLAND.defaultBlockState());
        level.setBlockAndUpdate(crop.east().below(), Blocks.FARMLAND.defaultBlockState());
        level.setBlockAndUpdate(crop, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
        level.setBlockAndUpdate(crop.east(), Blocks.WHEAT.defaultBlockState());
        var drop = new ItemEntity(level, player.getX(), player.getY(), player.getZ()+4, new ItemStack(Items.DIAMOND));
        drop.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        level.addFreshEntity(drop);
        activate(helper, player, FieldGear.STAFF);
        activate(helper, player, FieldGear.FLUTE);
        var helpers = level.getEntitiesOfClass(BeetleEntity.class, player.getBoundingBox().inflate(2), BeetleEntity::summoned);
        helper.assertTrue(helpers.size() == 2 && helpers.stream().noneMatch(BeetleEntity::shouldBeSaved), "Temporary swarm");
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(level.getBlockState(crop).isAir() && level.getBlockState(crop.east()).is(Blocks.WHEAT), "Ripe crops only");
            helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 1 && !drop.isAlive(), "One drop delivered");
            helper.assertTrue(helpers.stream().noneMatch(BeetleEntity::isAlive), "Helpers dismissed");
            helper.succeed();
        });
    }

    @GameTest(template = "bastion/mobs/empty")
    public static void components(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = tester(helper);
        var pos = player.blockPosition();
        var block = BugsAndBiomes.DISSECTION.get();
        var state = block.defaultBlockState().setValue(ExaminationBlock.PART, ChestType.LEFT);
        level.setBlockAndUpdate(pos, state);
        block.setPlacedBy(level, pos, state, null, new ItemStack(block));
        var table = (ExaminationTable) level.getBlockEntity(pos);
        var journal = Research.journal(player);
        for (var gear : FieldGear.values()) {
            var recipe = level.getRecipeManager().byKey(BugsAndBiomes.id(gear.id)).orElseThrow().value();
            helper.assertTrue(recipe.getResultItem(level.registryAccess()).is(gear.item()), "Recipe " + gear.id);
            helper.assertTrue(Dissection.reward(gear.species, 2).is(gear.component().getItem()), gear.part);
            journal.putInt(gear.species, Research.COMPLETE);
            for (int i = 0; i < 3; i++) Dissection.record(journal, gear.species, i);
            var specimen = new ItemStack(BuiltInRegistries.ITEM.get(BugsAndBiomes.id(gear.species)));
            table.setItem(3, new ItemStack(BuiltInRegistries.ITEM.get(BugsAndBiomes.id("copper_probe"))));
            table.setItem(4, Dissection.tray(specimen, 7));
            table.setItem(7, new ItemStack(Items.STONE));
            helper.assertTrue(!table.request(player, 15), "Blocked bonus slot");
            table.removeItem(7, 1);
            helper.assertTrue(table.request(player, 15), "Final finding");
            for (int tick = 0; tick < 60; tick++) table.advance(level, player);
            helper.assertTrue(table.getItem(4).isEmpty() && !table.getItem(5).isEmpty() && !table.getItem(6).isEmpty(), "Normal drops");
            helper.assertTrue(table.getItem(7).isEmpty() || table.getItem(7).is(gear.component().getItem()), "Bonus drop");
            table.clearContent();
        }
        helper.succeed();
    }
}
