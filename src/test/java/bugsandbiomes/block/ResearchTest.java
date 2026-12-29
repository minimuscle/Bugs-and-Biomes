package bugsandbiomes.block;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.Research;
import bugsandbiomes.Dissection;
import bugsandbiomes.entity.ButterflySpecies;
import bugsandbiomes.item.ResearchTool;
import bugsandbiomes.item.ArmourTrait;
import bugsandbiomes.screen.ArmourMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder
@PrefixGameTestTemplate(false)
public class ResearchTest {
    private static ItemStack fitted(String tier, ArmourTrait trait) {
        var stack = BuiltInRegistries.ITEM.get(BugsAndBiomes.id(tier + "_" + trait.piece.getName())).getDefaultInstance();
        stack.set(ArmourTrait.MASK.get(), trait.bit);
        return stack;
    }

    @GameTest(template = "bastion/mobs/empty")
    public static void travelTraits(GameTestHelper helper) {
        var player = FakePlayerFactory.get(helper.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Traveller"));
        player.setPos(helper.absolutePos(BlockPos.ZERO).above(5).getCenter());
        var wings = fitted("iridescent", ArmourTrait.FREE_FLIGHT);
        helper.assertTrue(!player.mayFly(), "Unexpected starting flight");
        player.setItemSlot(EquipmentSlot.CHEST, wings);
        player.doTick();
        helper.assertTrue(player.mayFly() && !player.getAbilities().mayfly, "Flight should be equipment based");
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        player.doTick();
        helper.assertTrue(!player.mayFly(), "Flight remained after unequipping");
        var boots = fitted("iridescent", ArmourTrait.SOFT_LANDING);
        boots.set(ArmourTrait.MASK.get(), ArmourTrait.SOFT_LANDING.bit | ArmourTrait.CLIMBER.bit);
        player.setItemSlot(EquipmentSlot.FEET, boots);
        player.doTick();
        helper.assertTrue(player.getAttributeValue(Attributes.FALL_DAMAGE_MULTIPLIER) == 0
                && !player.causeFallDamage(100, 1, player.damageSources().fall()) && player.getAttributeValue(Attributes.STEP_HEIGHT) >= 1,
                "Soft Landing and Climber should coexist");
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        var start = speed.getValue();
        player.setItemSlot(EquipmentSlot.LEGS, fitted("iridescent", ArmourTrait.QUICK_STRIDE));
        player.setOnGround(true);
        var tick = new net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre(player);
        ArmourTrait.stride(tick);
        ArmourTrait.stride(tick);
        helper.assertTrue(Math.abs(speed.getValue() - start * 1.1) < .00001, "Walking speed");
        player.setSprinting(true);
        ArmourTrait.stride(tick);
        helper.assertTrue(!speed.hasModifier(BugsAndBiomes.id("quick_stride")), "Walking bonus while sprinting");
        helper.succeed();
    }

    @GameTest(template = "bastion/mobs/empty")
    public static void observationGoggles(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Watcher"));
        var pos = helper.absolutePos(BlockPos.ZERO).above(5);
        player.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, 0, 0);
        var bug = BugsAndBiomes.butterflyType(ButterflySpecies.BLUE_MORPHO).create(level);
        bug.setPos(player.getX(), player.getEyeY() - .05, player.getZ() + 3);
        level.addFreshEntity(bug);
        var journal = Research.journal(player);
        player.setItemSlot(EquipmentSlot.HEAD, fitted("chitin", ArmourTrait.OBSERVATION_GOGGLES));
        var wall = pos.above().south();
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        for (int tick = 0; tick < 60; tick++) {
            if (tick == 30) level.removeBlock(wall, false);
            player.tickCount++;
            bugsandbiomes.SpyglassObservation.goggles(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
            helper.assertTrue(journal.getInt("blue_morpho") == (tick == 59 ? Research.OBSERVED : 0), "Goggle focus tick " + tick);
        }
        bug.discard();
        helper.succeed();
    }

    @GameTest(template = "bastion/mobs/empty")
    public static void traitEffects(GameTestHelper helper) {
        var player = FakePlayerFactory.get(helper.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Glider"));
        player.setPos(helper.absolutePos(BlockPos.ZERO).above(6).getCenter());
        var chest = BuiltInRegistries.ITEM.get(BugsAndBiomes.id("reinforced_chestplate")).getDefaultInstance();
        chest.set(ArmourTrait.MASK.get(), ArmourTrait.GLIDING.bit | ArmourTrait.HEAT_GUARD.bit);
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, chest);
        var damage = new net.neoforged.neoforge.common.damagesource.DamageContainer(player.damageSources().inFire(), 10f);
        var hit = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player, damage);
        NeoForge.EVENT_BUS.post(hit);
        helper.assertTrue(hit.getAmount() == 7f, "Heat guard");
        player.setOnGround(false);
        player.setShiftKeyDown(true);
        player.setDeltaMovement(0, -1, 0);
        player.fallDistance = 8;
        ArmourTrait.glide(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
        helper.assertTrue(player.getDeltaMovement().y == -.08 && player.fallDistance == 0, "Glide");
        player.setShiftKeyDown(false);
        player.setDeltaMovement(0, -1, 0);
        ArmourTrait.glide(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
        helper.assertTrue(player.getDeltaMovement().y == -1, "Glide did not stop");
        helper.succeed();
    }

    @GameTest(template = "bastion/mobs/empty")
    public static void armourTraits(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "TraitTester"));
        var menu = new ArmourMenu(1, player.getInventory());
        var module = menu.getSlot(ArmourMenu.MODULE);
        helper.assertTrue(!module.isActive() && menu.clickMenuButton(player, 1) && module.isActive(), "Traits tab");
        for (var trait : ArmourTrait.values()) {
            var recipe = level.getRecipeManager().byKey(BugsAndBiomes.id(trait.id + "_trait")).orElseThrow();
            helper.assertTrue(recipe.value().getResultItem(level.registryAccess()).is(trait.item()), "Missing recipe " + trait);
            int command = ArmourMenu.APPLY + trait.ordinal();
            module.set(new ItemStack(trait.item()));
            menu.getSlot(0).set(Items.DIAMOND_HELMET.getDefaultInstance());
            helper.assertTrue(!menu.clickMenuButton(player, command), "Vanilla armour accepted");
            if (trait.tier > 1) {
                String previousTier = new String[]{"field", "chitin", "reinforced"}[trait.tier - 2];
                menu.getSlot(0).set(BuiltInRegistries.ITEM.get(BugsAndBiomes.id(previousTier + "_" + trait.piece.getName())).getDefaultInstance());
                helper.assertTrue(!menu.clickMenuButton(player, command) && module.hasItem(), "Tier bypass");
            }
            menu.getSlot(0).set(BuiltInRegistries.ITEM.get(BugsAndBiomes.id("iridescent_" + trait.piece.getName())).getDefaultInstance());
            helper.assertTrue(menu.clickMenuButton(player, command) && trait.installed(menu.armour()) && !module.hasItem(), "Apply " + trait);
            if (trait != ArmourTrait.GLIDING && trait != ArmourTrait.HEAT_GUARD
                    && trait != ArmourTrait.OBSERVATION_GOGGLES && trait != ArmourTrait.QUICK_STRIDE)
                helper.assertTrue(menu.armour().getAttributeModifiers().modifiers().stream()
                        .anyMatch(entry -> entry.modifier().id().equals(BugsAndBiomes.id(trait.id))), "Missing effect " + trait);
            var restored = ItemStack.parseOptional(level.registryAccess(), (net.minecraft.nbt.CompoundTag)menu.armour().save(level.registryAccess()));
            helper.assertTrue(trait.installed(restored), "Save " + trait);
            module.set(new ItemStack(trait.item()));
            helper.assertTrue(!menu.clickMenuButton(player, command) && !menu.clickMenuButton(player, ArmourMenu.REMOVE + trait.ordinal()), "Duplicate");
            module.set(ItemStack.EMPTY);
            helper.assertTrue(menu.clickMenuButton(player, ArmourMenu.REMOVE + trait.ordinal())
                    && module.getItem().is(trait.item()) && !trait.installed(menu.armour()), "Remove " + trait);
        }
        for (var piece : java.util.List.of("helmet", "chestplate", "leggings", "boots")) {
            menu.getSlot(0).set(BuiltInRegistries.ITEM.get(BugsAndBiomes.id("field_" + piece)).getDefaultInstance());
            for (int tier = 1; tier <= 4; tier++) {
                menu.clickMenuButton(player, 1);
                for (var trait : ArmourTrait.values()) {
                    if (!trait.piece.getName().equals(piece) || trait.installed(menu.armour())) continue;
                    module.set(new ItemStack(trait.item()));
                    menu.clickMenuButton(player, ArmourMenu.APPLY + trait.ordinal());
                }
                helper.assertTrue(Integer.bitCount(ArmourTrait.mask(menu.armour())) == tier, "Capacity " + piece + tier);
                if (tier == 4) break;
                menu.clickMenuButton(player, 0);
                var step = menu.upgrade();
                menu.getSlot(1).set(new ItemStack(step.first().item(), step.first().count()));
                menu.getSlot(2).set(new ItemStack(step.second().item(), step.second().count()));
                int mask = ArmourTrait.mask(menu.armour());
                var upgraded = menu.quickMoveStack(player, ArmourMenu.RESULT);
                helper.assertTrue(ArmourTrait.mask(upgraded) == mask, "Upgrade lost traits");
                menu.getSlot(0).set(upgraded);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "bastion/mobs/empty")
    public static void armourStorage(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(BlockPos.ZERO).above(4);
        var block = BugsAndBiomes.ARMOUR_STATION.get();
        var state = block.defaultBlockState();
        var right = ExaminationBlock.partner(pos, state);
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Keeper"));
        player.setPos(pos.getCenter().add(0, 2, 0));
        var step = bugsandbiomes.item.InsectArmour.UPGRADES.getFirst();
        for (var target : new BlockPos[]{pos, right}) {
            level.setBlockAndUpdate(pos, state);
            block.setPlacedBy(level, pos, state, null, block.asItem().getDefaultInstance());
            var menu = state.getMenuProvider(level, pos).createMenu(1, player.getInventory(), player);
            var base = new ItemStack(step.base().get());
            base.setDamageValue(3);
            menu.getSlot(0).set(base);
            menu.getSlot(1).set(new ItemStack(step.first().item(), step.first().count() + 1));
            menu.getSlot(2).set(new ItemStack(step.second().item(), step.second().count()));
            menu.clickMenuButton(player, 1);
            menu.getSlot(ArmourMenu.MODULE).set(new ItemStack(ArmourTrait.SENSORY.item()));
            menu.removed(player);
            var tag = level.getBlockEntity(pos).saveWithoutMetadata(level.registryAccess());
            level.removeBlockEntity(pos);
            var restored = new ArmourStation(pos, state);
            restored.loadWithComponents(tag, level.registryAccess());
            level.setBlockEntity(restored);
            helper.assertTrue(restored.inputs.getItem(3).is(ArmourTrait.SENSORY.item()), "Lost saved trait");
            var other = level.getBlockState(right).getMenuProvider(level, right).createMenu(2, player.getInventory(), player);
            helper.assertTrue(other.getSlot(0).getItem().getDamageValue() == 3 && other.getSlot(3).hasItem(), "Saved inputs missing");
            var viewer = state.getMenuProvider(level, pos).createMenu(3, player.getInventory(), player);
            helper.assertTrue(viewer.getSlot(3).hasItem(), "Station did not share preview");
            if (target.equals(pos)) {
                helper.assertTrue(other.quickMoveStack(player, 3).is(step.output().get()), "Upgrade failed after reopening");
                helper.assertTrue(!viewer.getSlot(3).hasItem() && viewer.quickMoveStack(player, 3).isEmpty(), "Duplicate preview");
            }
            other.removed(player);
            viewer.removed(player);
            level.destroyBlock(target, true);
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3));
            int remaining = target.equals(pos) ? 1 : 2 + step.first().count() + step.second().count();
            helper.assertTrue(drops.stream().noneMatch(entity -> entity.getItem().is(step.output().get())), "Preview dropped");
            helper.assertTrue(drops.stream().mapToInt(entity -> entity.getItem().getCount()).sum() == remaining + 2,
                    "Lost or duplicated station contents");
            drops.forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    @GameTest(template = "bastion/mobs/empty")
    public static void armourProgression(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "UpgradeTester"));
        var protection = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.PROTECTION);
        var name = net.minecraft.network.chat.Component.literal("Field test");
        var patterns = java.util.Map.of("helmet", "SCSL L L ", "chestplate", "L LSCSLLL",
                "leggings", "LCLS SL L", "boots", "S SLCL");
        for (var entry : patterns.entrySet()) {
            var grid = entry.getValue().chars().mapToObj(symbol -> switch (symbol) {
                case 'L' -> Items.LEATHER.getDefaultInstance();
                case 'S' -> BuiltInRegistries.ITEM.get(BugsAndBiomes.id("silk")).getDefaultInstance();
                case 'C' -> BuiltInRegistries.ITEM.get(BugsAndBiomes.id("chitin")).getDefaultInstance();
                default -> ItemStack.EMPTY;
            }).toList();
            var input = net.minecraft.world.item.crafting.CraftingInput.of(3, grid.size()/3, grid);
            var recipe = level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, level).orElseThrow();
            var piece = recipe.value().assemble(input, level.registryAccess());
            helper.assertTrue(piece.is(BuiltInRegistries.ITEM.get(BugsAndBiomes.id("field_" + entry.getKey()))), "Wrong field armour");
            piece.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, name);
            piece.setDamageValue(7);
            piece.enchant(protection, 2);
            for (String tier : new String[]{"chitin", "reinforced", "iridescent"}) {
                var menu = new bugsandbiomes.screen.ArmourMenu(1, player.getInventory());
                menu.getSlot(0).set(piece);
                var step = menu.upgrade();
                var result = menu.getSlot(3);
                menu.getSlot(1).set(new ItemStack(step.first().item(), step.first().count()));
                menu.getSlot(2).set(new ItemStack(step.second().item(), step.second().count() - 1));
                helper.assertTrue(!result.hasItem() && !result.mayPickup(player), "Insufficient materials accepted");
                menu.getSlot(2).set(new ItemStack(step.second().item(), step.second().count() + 1));
                helper.assertTrue(result.mayPickup(player), "No upgrade preview");
                var upgraded = menu.quickMoveStack(player, 3);
                helper.assertTrue(upgraded.is(BuiltInRegistries.ITEM.get(BugsAndBiomes.id(tier + "_" + entry.getKey())))
                        && upgraded.getMaxDamage() > piece.getMaxDamage(), "Wrong tier or durability");
                helper.assertTrue(upgraded.getHoverName().equals(name) && upgraded.getDamageValue() == 7
                        && upgraded.getEnchantments().getLevel(protection) == 2, "Lost item data");
                helper.assertTrue(!menu.getSlot(0).hasItem() && !menu.getSlot(1).hasItem()
                        && menu.getSlot(2).getItem().getCount() == 1 && !result.hasItem(), "Incorrect upgrade cost");
                piece = upgraded;
            }
            helper.assertTrue(bugsandbiomes.item.InsectArmour.upgrade(piece) == null, "Unexpected fifth tier");
        }
        helper.succeed();
    }

    @GameTest(template = "bastion/mobs/empty")
    public static void armourStation(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(BlockPos.ZERO).above(4);
        var station = BugsAndBiomes.ARMOUR_STATION.get();
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "ArmourTester"));
        player.setPos(pos.getCenter().add(0, 2, 0));
        helper.assertTrue(level.getRecipeManager().byKey(BugsAndBiomes.id("armour_station")).isPresent(), "Station recipe missing");
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var state = station.defaultBlockState().setValue(ExaminationBlock.FACING, facing);
            var right = ExaminationBlock.partner(pos, state);
            for (var target : new BlockPos[]{pos, right}) {
                level.setBlockAndUpdate(pos, state);
                station.setPlacedBy(level, pos, state, null, station.asItem().getDefaultInstance());
                helper.assertTrue(level.getBlockState(right).equals(state.setValue(ExaminationBlock.PART, ChestType.RIGHT)), "Missing half");
                var menu = level.getBlockState(target).getMenuProvider(level, target).createMenu(1, player.getInventory(), player);
                helper.assertTrue(menu instanceof bugsandbiomes.screen.ArmourMenu && menu.stillValid(player), "Unable to craft");
                level.destroyBlock(target, true);
                helper.assertTrue(level.isEmptyBlock(pos) && level.isEmptyBlock(right) && !menu.stillValid(player), "Orphaned station");
                var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3), entity -> entity.getItem().is(station.asItem()));
                helper.assertTrue(drops.size() == 1 && drops.getFirst().getItem().getCount() == 1, "Incorrect station drop");
                drops.forEach(ItemEntity::discard);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "bastion/mobs/empty")
    public static void insectSounds(GameTestHelper helper) {
        var level = helper.getLevel();
        var drone = BugsAndBiomes.id("entity.bug.drone");
        helper.assertTrue(BuiltInRegistries.SOUND_EVENT.containsKey(BugsAndBiomes.id("entity.bug.chirp")), "Missing chirp");
        var hornet = (net.minecraft.world.entity.Mob) BuiltInRegistries.ENTITY_TYPE
                .get(BugsAndBiomes.id("european_hornet")).create(level);
        var sounds = new bugsandbiomes.BugSounds(hornet);
        var heard = new java.util.ArrayList<String>();
        java.util.function.Consumer<net.neoforged.neoforge.event.PlayLevelSoundEvent> listener =
                event -> heard.add(event.getSound().value().getLocation().toString());
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.PlayLevelSoundEvent.class, listener);
        try {
            hornet.setOnGround(true);
            for (int i = 0; i < 500; i++) sounds.tick(hornet);
            helper.assertTrue(heard.isEmpty(), "Grounded hornet buzzed");
            hornet.setOnGround(false);
            for (int i = 0; i < 500; i++) sounds.tick(hornet);
            helper.assertTrue(heard.size() >= 2 && heard.size() <= 5 && heard.stream().allMatch(drone.toString()::equals),
                    "Unexpected flight sounds " + heard);
            heard.clear();
            hornet.setSilent(true);
            for (int i = 0; i < 500; i++) sounds.tick(hornet);
            helper.assertTrue(heard.isEmpty(), "Silent hornet buzzed");
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
        helper.succeed();
    }

    @GameTest(template = "bastion/mobs/empty")
    public static void doubleTable(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(BlockPos.ZERO).above(4);
        var block = BugsAndBiomes.TABLE.get();
        var old = block.defaultBlockState();
        var neighbour = ExaminationBlock.partner(pos, old);
        level.setBlockAndUpdate(pos, old);
        level.setBlockAndUpdate(neighbour, Blocks.STONE.defaultBlockState());
        var table = block.getContainer(old, level, pos);
        table.setItem(4, BuiltInRegistries.ITEM.get(BugsAndBiomes.id("ladybug")).getDefaultInstance());
        ExaminationBlock.expandLegacy(level, pos, old);
        helper.assertTrue(level.getBlockState(neighbour).is(Blocks.STONE), "Occupied neighbour overwritten");
        level.removeBlock(neighbour, false);
        ExaminationBlock.expandLegacy(level, pos, old);
        helper.assertTrue(level.getBlockEntity(pos) == table && !table.getItem(4).isEmpty(), "Migration lost inventory");
        helper.assertTrue(block.getContainer(level.getBlockState(neighbour), level, neighbour) == table, "Migration did not link");
        level.removeBlock(neighbour, false);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var state = old.setValue(ExaminationBlock.FACING, facing).setValue(ExaminationBlock.PART, ChestType.LEFT);
            var right = ExaminationBlock.partner(pos, state);
            var area = new AABB(pos).inflate(3);
            for (var destroy : new BlockPos[]{pos, right}) {
                level.getEntitiesOfClass(ItemEntity.class, area).forEach(ItemEntity::discard);
                level.setBlockAndUpdate(pos, state);
                block.setPlacedBy(level, pos, state, null, block.asItem().getDefaultInstance());
                var inventory = block.getContainer(state, level, pos);
                helper.assertTrue(inventory != null && block.getContainer(level.getBlockState(right), level, right) == inventory, "Separate inventories");
                inventory.setItem(0, BuiltInRegistries.ITEM.get(BugsAndBiomes.id("iron_magnifying_glass")).getDefaultInstance());
                level.destroyBlock(destroy, true);
                helper.assertTrue(level.isEmptyBlock(pos) && level.isEmptyBlock(right), "Orphan half");
                var drops = level.getEntitiesOfClass(ItemEntity.class, area);
                helper.assertTrue(drops.size() == 2 && drops.stream().filter(item -> item.getItem().is(block.asItem())).count() == 1,
                        "Expected one table and one tool, got " + drops);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "bastion/mobs/empty")
    public static void examine(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var pos = helper.absolutePos(BlockPos.ZERO).above(3);
        level.setBlockAndUpdate(pos, BugsAndBiomes.TABLE.get().defaultBlockState());
        var table = (ExaminationTable) level.getBlockEntity(pos);
        var journal = Research.journal(player);
        String path = "blue_morpho";
        table.setItem(4, BuiltInRegistries.ITEM.get(BugsAndBiomes.id(path)).getDefaultInstance());
        var menu = new bugsandbiomes.screen.ExaminationMenu(1, player.getInventory(), table);
        menu.broadcastChanges();
        helper.assertTrue(menu.warning(0, 0).title().equals("Observation required"), "Prioritise observation over tools");
        helper.assertTrue(!table.request(player, 0), "Observation required");
        player.moveTo(pos.getX(), pos.getY() + 2, pos.getZ(), 0, 0);
        var bug = BugsAndBiomes.butterflyType(ButterflySpecies.BLUE_MORPHO).create(level);
        bug.setPos(player.getX(), player.getEyeY() - 0.05, player.getZ() + 3);
        level.addFreshEntity(bug);
        for (int tick = 0; tick < 30; tick++) {
            player.tickCount++;
            NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Tick(player, Items.SPYGLASS.getDefaultInstance(), 1200 - tick));
        }
        helper.assertTrue(journal.getInt(path) == 16, "Spyglass observation missing");
        menu.broadcastChanges();
        helper.assertTrue(menu.warning(0, 0).instruction().equals("Insert Magnifier"), "Name the missing instrument");
        for (int index = 0; index < 4; index++) {
            String tool = ResearchTool.TYPES[index];
            for (String material : new String[]{"copper", "iron", "gold", "diamond", "netherite"}) {
                var id = BugsAndBiomes.id(material + "_" + tool);
                helper.assertTrue(level.getRecipeManager().byKey(id).isPresent(), "Missing recipe " + id);
                var stack = BuiltInRegistries.ITEM.get(id).getDefaultInstance();
                int durability = switch (material) {
                    case "copper" -> 16;
                    case "iron", "gold" -> 32;
                    case "diamond" -> 64;
                    default -> 256;
                };
                helper.assertTrue(stack.getMaxDamage() == durability, "Wrong durability for " + id);
                helper.assertTrue(table.canPlaceItem(index, stack), "Wrong tool slot");
                if (material.equals("copper")) table.setItem(index, stack);
            }
        }
        helper.assertTrue(menu.warning(0, 0) == null, "Observation warning should clear");
        helper.assertTrue(!table.request(player, 32), "Automation requires expertise");
        helper.assertTrue(!table.request(player, 1), "Wrong tool");
        helper.assertTrue(table.request(player, 0), "Manual examination");
        for (int i = 0; i < 60; i++) table.advance(level, player);
        helper.assertTrue(journal.getInt(path) == 17 && table.getItem(0).getDamageValue() == 1, "Wear and finding");
        helper.assertTrue(!table.request(player, 0), "Duplicate examination");
        helper.assertTrue(Research.points(journal) == 1, "Observation must not grant examination XP");
        for (String butterfly : Research.BUTTERFLIES.stream().filter(name -> !name.equals(path)).limit(9).toList())
            journal.putInt(butterfly, Research.COMPLETE);
        journal.putInt("ladybug", Research.OBSERVED | 3);
        helper.assertTrue(Research.level(Research.points(journal)) == 4, "39 findings should reach level 4");
        helper.assertTrue(!table.request(player, 32), "Automatic unlocked too early");
        journal.putInt("ladybug", Research.OBSERVED | 7);
        helper.assertTrue(Research.level(Research.points(journal)) == 5, "40 combined findings should unlock level 5");
        helper.assertTrue(!table.request(player, 48), "Obsolete mode should be rejected");
        helper.assertTrue(table.request(player, 32), "Automatic locked");
        for (int i = 0; i < 181; i++) table.advance(level, player);
        helper.assertTrue(journal.getInt(path) == 31 && !table.getItem(5).isEmpty() && table.getItem(4).isEmpty(),
                "Automatic returns specimen");
        table.removeItem(5, 1);
        table.setItem(4, BuiltInRegistries.ITEM.get(BugsAndBiomes.id("ladybug")).getDefaultInstance());
        for (int i = 0; i < 61; i++) table.advance(level, player);
        helper.assertTrue(journal.getInt("ladybug") == 31 && !table.getItem(5).isEmpty(), "Automatic continues across groups");
        helper.assertTrue(table.getItem(0).getDamageValue() == 1 && table.getItem(3).getDamageValue() == 2,
                "Only new findings consume durability");
        helper.succeed();
    }

    @GameTest(template = "bastion/mobs/empty")
    public static void dissect(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "LabTester"));
        var pos = helper.absolutePos(BlockPos.ZERO).above(4);
        var block = BugsAndBiomes.DISSECTION.get();
        var state = block.defaultBlockState().setValue(ExaminationBlock.PART, ChestType.LEFT);
        level.setBlockAndUpdate(pos, state);
        block.setPlacedBy(level, pos, state, null, block.asItem().getDefaultInstance());
        var table = (ExaminationTable) level.getBlockEntity(pos);
        var right = ExaminationBlock.partner(pos, state);
        helper.assertTrue(block.getContainer(level.getBlockState(right), level, right) == table, "Disconnected halves");
        player.moveTo(pos.getX(), pos.getY(), pos.getZ(), 0, 0);
        var menu = new bugsandbiomes.screen.ExaminationMenu(1, player.getInventory(), table);
        var journal = Research.journal(player);
        String species = "blue_morpho";
        var bug = BuiltInRegistries.ITEM.get(BugsAndBiomes.id(species)).getDefaultInstance();
        table.setItem(4, bug.copy());
        for (int index = 0; index < 4; index++) {
            for (var material : ResearchTool.Material.values()) {
                var id = BugsAndBiomes.id(material.name().toLowerCase(java.util.Locale.ROOT) + "_" + Dissection.TOOLS[index]);
                helper.assertTrue(level.getRecipeManager().byKey(id).isPresent(), "Missing recipe " + id);
                var stack = BuiltInRegistries.ITEM.get(id).getDefaultInstance();
                helper.assertTrue(table.canPlaceItem(index, stack), "Invalid slot " + id);
                if (material == ResearchTool.Material.COPPER) table.setItem(index, stack);
            }
        }
        menu.broadcastChanges();
        helper.assertTrue(menu.warning(0, 0).title().equals("Examination required"), "Show prerequisite");
        journal.putInt(species, Research.OBSERVED | 7);
        menu.broadcastChanges();
        helper.assertTrue(menu.warning(2, 0).instruction().equals("3/4 features examined"), "Missing partial progress");
        helper.assertTrue(!table.request(player, 0), "Incomplete examination");
        journal.putInt(species, Research.COMPLETE);
        menu.broadcastChanges();
        helper.assertTrue(menu.warning(0, 0) == null, "Ready after four examinations");
        table.setItem(6, Items.STONE.getDefaultInstance());
        helper.assertTrue(menu.warning(0, 0).title().equals("Output full"), "Blocked yield warning");
        helper.assertTrue(!table.request(player, 0), "Blocked output");
        table.removeItem(6, 1);
        helper.assertTrue(!menu.clickMenuButton(player, 0), "Must confirm");
        helper.assertTrue(menu.clickMenuButton(player, 65) && table.getItem(4).is(bug.getItem()), "Premature consumption");
        for (int index = 0; index < 4; index++) {
            helper.assertTrue(menu.clickMenuButton(player, index * 5), "Start feature " + index);
            helper.assertTrue(Dissection.prepared(table.getItem(4)), "Expected prepared tray");
            for (int tick = 0; tick < 60; tick++) {
                if (index == 1 && tick == 30) {
                    var saved = table.saveWithoutMetadata(level.registryAccess());
                    table.clearContent();
                    table.loadAdditional(saved, level.registryAccess());
                }
                table.advance(level, player);
            }
            helper.assertTrue(table.getItem(index).getDamageValue() == 1, "Wrong wear");
            helper.assertTrue(Dissection.findings(journal, species) == (2 << index) - 1, "Finding lost");
        }
        helper.assertTrue(table.getItem(4).isEmpty() && Research.points(journal) == 8, "One specimen, four new findings");
        for (int slot = 0; slot < 2; slot++)
            helper.assertTrue(table.removeItem(5 + slot, 1).is(Dissection.reward(true, slot).getItem()), "Butterfly output");
        table.setItem(4, bug.copy());
        helper.assertTrue(!table.request(player, 32), "Automatic unlocked early");
        for (String name : Research.BUTTERFLIES) journal.putInt(name, Research.COMPLETE);
        journal.putInt("ladybug", Research.COMPLETE);
        int points = Research.points(journal);
        helper.assertTrue(menu.clickMenuButton(player, 97) && menu.clickMenuButton(player, 32), "Automatic start");
        for (int tick = 0; tick < 240; tick++) table.advance(level, player);
        helper.assertTrue(Research.points(journal) == points, "Duplicate XP");
        table.setItem(4, BuiltInRegistries.ITEM.get(BugsAndBiomes.id("ladybug")).getDefaultInstance());
        table.advance(level, player);
        helper.assertTrue(!Dissection.prepared(table.getItem(4)), "Incompatible drops must pause");
        table.removeItem(5, 1);
        table.removeItem(6, 1);
        for (int tick = 0; tick < 240; tick++) table.advance(level, player);
        for (int slot = 0; slot < 2; slot++)
            helper.assertTrue(table.getItem(5 + slot).is(Dissection.reward(false, slot).getItem()), "Beetle output");
        helper.assertTrue(menu.clickMenuButton(player, 64) && table.runningMode() == 0, "Stop");
        helper.succeed();
    }

    @GameTest(template = "bastion/mobs/empty")
    public static void roster(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(BlockPos.ZERO).above(5);
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "WildTester"));
        level.setBlockAndUpdate(pos, BugsAndBiomes.DISSECTION.get().defaultBlockState());
        var table = (ExaminationTable) level.getBlockEntity(pos);
        var random = net.minecraft.util.RandomSource.create(42);
        for (var species : bugsandbiomes.SpeciesProfile.ALL.values()) {
            var key = BugsAndBiomes.id(species.id());
            var type = BuiltInRegistries.ENTITY_TYPE.get(key);
            var stack = BuiltInRegistries.ITEM.get(key).getDefaultInstance();
            helper.assertTrue(stack.getItem() instanceof bugsandbiomes.item.BugItem bug && bug.represents(type), "Capture " + key);
            helper.assertTrue(level.getServer().getAdvancements().get(BugsAndBiomes.id("discoveries/" + species.id())) != null, "Guide " + key);
            var tooltip = stack.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(level),
                    player, net.minecraft.world.item.TooltipFlag.NORMAL);
            helper.assertTrue(tooltip.size() >= 2 && tooltip.get(1).equals(species.rarityTooltip()), "Rarity under name " + key);
            for (String biome : species.biomes()) helper.assertTrue(level.registryAccess()
                    .registryOrThrow(net.minecraft.core.registries.Registries.BIOME).containsKey(
                            net.minecraft.resources.ResourceLocation.withDefaultNamespace(biome)), "Biome " + biome);
            helper.assertTrue(bugsandbiomes.WildSpawns.spawn(level,pos.above(2),species), "Spawn " + key);
            var mob = level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(pos.above(2)).inflate(1),
                    entity -> entity.getType() == type).getFirst();
            helper.assertTrue(!mob.isPersistenceRequired() && mob.removeWhenFarAway(17000), "Wild persistence " + key);
            mob.tick();
            mob.discard();
            int selections = 0;
            for (int i=0;i<8000;i++) if (bugsandbiomes.WildSpawns.choose(java.util.List.of(species),random) == species) selections++;
            helper.assertTrue(Math.abs(selections - 100 * species.weight()) < 220 && selections > 0, "Weight " + key);
            Research.journal(player).putInt(species.id(), Research.COMPLETE);
            table.setItem(4,stack);
            for (int i=0;i<4;i++) {
                table.setItem(i,BuiltInRegistries.ITEM.get(BugsAndBiomes.id("netherite_"+Dissection.TOOLS[i])).getDefaultInstance());
                helper.assertTrue(table.request(player, i*5), "Dissect " + key);
                for (int tick=0; tick<15; tick++) table.advance(level,player);
            }
            var bonus = table.removeItem(7, 1);
            helper.assertTrue(bonus.isEmpty() || bonus.is(Dissection.reward(species.id(), 2).getItem()), "Bonus " + key);
            for (int i=0;i<2;i++) {
                var material = table.removeItem(5+i,1);
                helper.assertTrue(!material.isEmpty() && Research.path(material).equals(species.drops().get(i)), "Reward " + key);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "bastion/mobs/empty")
    public static void pollination(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = helper.absolutePos(BlockPos.ZERO).above(7);
        for (var floor : BlockPos.betweenClosed(origin.offset(-4,-1,-4),origin.offset(4,-1,4)))
            level.setBlockAndUpdate(floor,Blocks.GRASS_BLOCK.defaultBlockState());
        var flower = origin.east(3);
        level.setBlockAndUpdate(flower,Blocks.POPPY.defaultBlockState());
        var visitor = BugsAndBiomes.butterflyType(ButterflySpecies.MONARCH_BUTTERFLY).create(level);
        visitor.moveTo(origin.getX()+.5,origin.getY()+3,origin.getZ()+.5,0,0);
        level.addFreshEntity(visitor);
        int hovering = 0;
        for (int tick=0;tick<90;tick++) {
            visitor.tickCount++;
            visitor.tick();
            if (visitor.position().distanceTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(flower).add(0,.83,0)) < .5) hovering++;
        }
        helper.assertTrue(hovering > 10, "Butterfly never paused at bloom: " + visitor.position() + " flower " + flower);
        level.removeBlock(flower,false);
        for (int tick=0;tick<80;tick++) {
            visitor.tickCount++;
            visitor.tick();
        }
        helper.assertTrue(visitor.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(flower)) > .5,"Stuck at flower");
        visitor.discard();
        helper.succeed();
    }

    @GameTest(template = "bastion/mobs/empty")
    public static void naturalHabitat(GameTestHelper helper) {
        var level = helper.getLevel();
        helper.setDayTime(1000);
        helper.setBiome(net.minecraft.world.level.biome.Biomes.PLAINS);
        var pos = helper.absolutePos(BlockPos.ZERO);
        level.setBlockAndUpdate(pos.below(), Blocks.GRASS_BLOCK.defaultBlockState());
        for (int y = 0; y < 8; y++) level.setBlockAndUpdate(pos.above(y), Blocks.AIR.defaultBlockState());
        var ladybug = bugsandbiomes.SpeciesProfile.ALL.get("ladybug");
        var morpho = bugsandbiomes.SpeciesProfile.ALL.get("blue_morpho");
        var ant = bugsandbiomes.SpeciesProfile.ALL.get("red_imported_fire_ant");
        helper.runAtTickTime(8, () -> {
            helper.assertTrue(bugsandbiomes.WildSpawns.eligible(level,pos,ladybug), "Missing plains Ladybug at " + pos
                    + " biome " + level.getBiome(pos) + " brightness " + level.getMaxLocalRawBrightness(pos));
            helper.assertTrue(!bugsandbiomes.WildSpawns.eligible(level,pos,morpho), "Jungle species escaped biome");
            helper.assertTrue(!bugsandbiomes.WildSpawns.eligible(level,pos,ant), "Fire ant outside Nether");
            level.setBlockAndUpdate(pos.below(),Blocks.LAVA.defaultBlockState());
            helper.assertTrue(!bugsandbiomes.WildSpawns.eligible(level,pos,ladybug), "Ladybug on lava");
            level.setBlockAndUpdate(pos.below(),Blocks.GRASS_BLOCK.defaultBlockState());
            helper.succeed();
        });
    }
}
