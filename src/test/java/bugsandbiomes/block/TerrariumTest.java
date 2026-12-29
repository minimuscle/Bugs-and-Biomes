package bugsandbiomes.block;

import bugsandbiomes.Breeding;
import bugsandbiomes.Research;
import bugsandbiomes.Dissection;
import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.SpeciesProfile;
import bugsandbiomes.screen.TerrariumMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder
@PrefixGameTestTemplate(false)
public class TerrariumTest {
    @GameTest(template = "bastion/mobs/empty")
    public static void breeding(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(BlockPos.ZERO).above(5);
        var state = BugsAndBiomes.TERRARIUM.get().defaultBlockState().setValue(TerrariumBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(pos, state);
        var tank = (TerrariumEntity) level.getBlockEntity(pos);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var menu = (TerrariumMenu) tank.createMenu(1, player.getInventory(), player);
        var monarch = BuiltInRegistries.ITEM.get(BugsAndBiomes.id("monarch_butterfly"));
        var ladybug = BuiltInRegistries.ITEM.get(BugsAndBiomes.id("ladybug"));
        helper.assertTrue(level.getRecipeManager().byKey(BugsAndBiomes.id("breeding_terrarium")).isPresent(), "Recipe");
        for (var species : SpeciesProfile.ALL.values()) {
            var rule = Breeding.of(species);
            helper.assertTrue(!rule.preferredBlock().defaultBlockState().isAir(), "Habitat " + species.id());
            var food = rule.food() == null ? Items.OAK_LEAVES : rule.food();
            helper.assertTrue(food != Items.AIR && rule.accepts(new ItemStack(food)), "Food " + species.id());
            if (species.dimension().equals("the_nether")) helper.assertTrue(food == Items.NETHER_WART, species.id());
            if (species.dimension().equals("the_end")) helper.assertTrue(food == Items.CHORUS_FRUIT, species.id());
        }
        for (var facing : Direction.Plane.HORIZONTAL) {
            var rotated = new TerrariumEntity(pos, state.setValue(TerrariumBlock.FACING, facing));
            helper.assertTrue(rotated.getSlotsForFace(facing.getClockWise())[0] == 2
                    && rotated.getSlotsForFace(facing.getCounterClockWise())[0] == 3
                    && rotated.getSlotsForFace(facing).length == 0, "Rotation " + facing);
        }
        player.getInventory().setItem(9, new ItemStack(monarch));
        player.getInventory().setItem(10, new ItemStack(ladybug));
        menu.quickMoveStack(player, 4);
        menu.quickMoveStack(player, 5);
        helper.assertTrue(tank.getItem(0).is(monarch) && tank.getItem(1).isEmpty()
                && player.getInventory().getItem(10).is(ladybug), "Shift-click restrictions");
        menu.quickMoveStack(player, 0);
        helper.assertTrue(HopperBlockEntity.addItem(null, tank, new ItemStack(monarch), Direction.UP).isEmpty(), "First parent");
        helper.assertTrue(!HopperBlockEntity.addItem(null, tank, new ItemStack(ladybug), Direction.UP).isEmpty(), "Mixed pair");
        helper.assertTrue(HopperBlockEntity.addItem(null, tank, new ItemStack(monarch), Direction.UP).isEmpty(), "Second parent");
        helper.assertTrue(!menu.knowsFood() && !menu.knowsBase(), "Research initially hidden");
        var journal = Research.journal(player);
        journal.putInt("monarch_butterfly", Research.COMPLETE);
        helper.assertTrue(menu.knowsFood() && !menu.knowsBase(), "Examination reveals only food");
        for (int i = 0; i < 4; i++) Dissection.record(journal, "monarch_butterfly", i);
        helper.assertTrue(menu.knowsBase(), "Dissection reveals base");
        var visitor = helper.makeMockPlayer(GameType.SURVIVAL);
        var visitorMenu = (TerrariumMenu) tank.createMenu(2, visitor.getInventory(), visitor);
        helper.assertTrue(!visitorMenu.knowsFood() && !visitorMenu.knowsBase(), "Research belongs to viewer");
        helper.assertTrue(HopperBlockEntity.addItem(null, tank, new ItemStack(Items.APPLE), Direction.EAST).isEmpty()
                && menu.wrongFood(), "Accept mismatched food from hopper");
        tank.removeItem(2, 1);
        helper.assertTrue(HopperBlockEntity.addItem(null, tank, new ItemStack(Items.DANDELION, 2), Direction.EAST).isEmpty(), "Food");
        helper.assertTrue(tank.canTakeItemThroughFace(3, new ItemStack(monarch), Direction.WEST)
                && tank.getSlotsForFace(Direction.DOWN).length == 0, "Output face");
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        Runnable tick = () -> TerrariumEntity.tick(level, pos, state, tank);
        tick.run();
        tick.run();
        helper.assertTrue(menu.progress() == 2 && !menu.wrongFood(), "Standard speed");
        ItemStack correctFood = tank.removeItem(2, 2);
        player.getInventory().setItem(11, new ItemStack(Items.APPLE, 3));
        menu.quickMoveStack(player, 6);
        tick.run();
        helper.assertTrue(menu.wrongFood() && menu.progress() == 2 && tank.getItem(2).getCount() == 3,
                "Shift-clicked wrong food must pause without consumption");
        tank.removeItem(2, 3);
        tank.setItem(2, correctFood);
        level.setBlockAndUpdate(pos.below(), Blocks.GRASS_BLOCK.defaultBlockState());
        tick.run();
        helper.assertTrue(menu.progress() == 4, "Boost");
        level.setBlockAndUpdate(pos.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        tick.run();
        level.removeBlock(pos.above(), false);
        helper.assertTrue(menu.progress() == 4, "Powered pause");
        var saved = tank.saveWithoutMetadata(level.registryAccess());
        tank.clearContent();
        tank.loadAdditional(saved, level.registryAccess());
        helper.assertTrue(menu.progress() == 4, "Save and reload");
        for (int i = 0; i < 1198; i++) tick.run();
        helper.assertTrue(tank.getItem(3).is(monarch) && tank.getItem(2).getCount() == 1
                && tank.getItem(0).is(monarch) && tank.getItem(1).is(monarch), "Production");
        tick.run();
        helper.assertTrue(menu.progress() == 0, "Output pause");
        level.setBlockAndUpdate(pos.west(), Blocks.HOPPER.defaultBlockState());
        helper.runAfterDelay(10, () -> {
            var hopper = (HopperBlockEntity) level.getBlockEntity(pos.west());
            helper.assertTrue(hopper.getItem(0).is(monarch) && tank.getItem(3).isEmpty(), "Hopper export");
            tank.removeItem(2, 1);
            int elapsed = menu.progress();
            tick.run();
            helper.assertTrue(elapsed > 0 && menu.progress() == elapsed, "No food");
            tank.removeItem(0, 1);
            helper.assertTrue(menu.progress() == 0, "Parent removed");
            helper.assertTrue(menu.knowsBase(), "Second parent still identifies species");
            tank.removeItem(1, 1);
            tank.setItem(0, new ItemStack(ladybug));
            helper.assertTrue(!menu.knowsFood() && !menu.knowsBase(), "Changing species updates research");
            helper.succeed();
        });
    }
}
