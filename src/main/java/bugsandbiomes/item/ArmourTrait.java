package bugsandbiomes.item;

import bugsandbiomes.BugsAndBiomes;
import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import static net.minecraft.world.item.ArmorItem.Type.*;

public enum ArmourTrait {
    SENSORY(HELMET, 1, 1, 0xe9b54f, Attributes.ENTITY_INTERACTION_RANGE, 1),
    AIR_RESERVE(HELMET, 2, 1, 0x52d3eb, Attributes.OXYGEN_BONUS, 2),
    DIVING_LENS(HELMET, 4, 2, 0x529cf4, Attributes.SUBMERGED_MINING_SPEED, 0.4),
    LONG_REACH(HELMET, 8, 3, 0xc58efa, Attributes.BLOCK_INTERACTION_RANGE, 1),
    HARD_SHELL(CHESTPLATE, 1, 1, 0x7fc654, Attributes.ARMOR_TOUGHNESS, 2),
    HEAT_GUARD(CHESTPLATE, 2, 2, 0xff8236, null, 0),
    GLIDING(CHESTPLATE, 4, 3, 0x76c4ff, null, 0),
    VITALITY(CHESTPLATE, 8, 1, 0xf2526a, Attributes.MAX_HEALTH, 2),
    ANCHOR(LEGGINGS, 1, 1, 0xd89d64, Attributes.KNOCKBACK_RESISTANCE, 0.1),
    SWIMMER(LEGGINGS, 2, 1, 0x34c7bc, Attributes.WATER_MOVEMENT_EFFICIENCY, 0.4),
    SURE_FOOTED(LEGGINGS, 4, 2, 0xd6d354, Attributes.MOVEMENT_EFFICIENCY, 0.5),
    STALKER(LEGGINGS, 8, 3, 0xb093ed, Attributes.SNEAKING_SPEED, 0.2),
    SWIFTNESS(BOOTS, 1, 1, 0x56efbf, Attributes.MOVEMENT_SPEED, 0.1),
    CUSHIONED(BOOTS, 2, 1, 0xf9e6b5, Attributes.SAFE_FALL_DISTANCE, 3),
    LEAP(BOOTS, 4, 2, 0xa4e354, Attributes.JUMP_STRENGTH, 0.1),
    CLIMBER(BOOTS, 8, 3, 0xeb825e, Attributes.STEP_HEIGHT, 0.5),
    OBSERVATION_GOGGLES(HELMET, 16, 2, 0x5deb59, null, 0),
    FREE_FLIGHT(CHESTPLATE, 16, 4, 0xde91ff, NeoForgeMod.CREATIVE_FLIGHT, 1),
    QUICK_STRIDE(LEGGINGS, 16, 4, 0xffac45, null, .1),
    SOFT_LANDING(BOOTS, 16, 4, 0x9adfff, Attributes.FALL_DAMAGE_MULTIPLIER, -1);

    public static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, BugsAndBiomes.MOD_ID);
    // Each equipment type has its own stable flags. Never derive save data from enum order.
    public static final Supplier<DataComponentType<Integer>> MASK = COMPONENTS.register("armour_traits",
            () -> DataComponentType.<Integer>builder().persistent(Codec.intRange(0, 31))
                    .networkSynchronized(ByteBufCodecs.VAR_INT).build());

    public final ArmorItem.Type piece;
    public final int bit, tier, colour;
    public final String id;
    private final Holder<Attribute> attribute;
    private final AttributeModifier modifier;
    private Supplier<Module> module;

    ArmourTrait(ArmorItem.Type piece, int bit, int tier, int colour, Holder<Attribute> attribute, double amount) {
        this.piece = piece;
        this.bit = bit;
        this.tier = tier;
        this.colour = colour;
        this.attribute = attribute;
        id = name().toLowerCase(Locale.ROOT);
        var operation = AttributeModifier.Operation.ADD_VALUE;
        if (attribute == Attributes.MOVEMENT_SPEED || id.equals("quick_stride"))
            operation = AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
        if (attribute == Attributes.FALL_DAMAGE_MULTIPLIER)
            operation = AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
        modifier = new AttributeModifier(BugsAndBiomes.id(id), amount, operation);
    }

    public static void register(DeferredRegister.Items items) {
        for (var trait : values()) trait.module = items.register(trait.id + "_trait", () -> new Module(trait));
    }

    public Item item() { return module.get(); }
    public Component label() { return Component.translatable("trait.bugsandbiomes." + id).withColor(colour); }
    public Component effect() { return Component.translatable("trait.bugsandbiomes." + id + ".effect"); }

    public static int mask(ItemStack stack) { return stack.getOrDefault(MASK.get(), 0) & 31; }
    public boolean installed(ItemStack stack) {
        return stack.getItem() instanceof InsectArmour.Piece armour && armour.getType() == piece && armour.capacity >= tier && (mask(stack) & bit) != 0;
    }

    public String problem(ItemStack stack) {
        if (!(stack.getItem() instanceof InsectArmour.Piece armour)) return "Insert insect armour";
        if (armour.getType() != piece) return "Requires " + piece.getName();
        if (installed(stack)) return "Already installed";
        if (armour.capacity < tier) return "Requires tier " + tier + " or higher";
        if (Integer.bitCount(mask(stack)) >= armour.capacity) return "No free trait slots";
        return null;
    }

    public static final class Module extends Item {
        public final ArmourTrait trait;
        private Module(ArmourTrait trait) {
            super(new Properties().stacksTo(1));
            this.trait = trait;
        }

        @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.literal("Tier " + trait.tier + "+ · " + trait.piece.getName()).withColor(trait.colour));
            lines.add(trait.effect());
        }
    }

    public static void attributes(ItemAttributeModifierEvent event) {
        var stack = event.getItemStack();
        if (!(stack.getItem() instanceof InsectArmour.Piece)) return;
        for (var trait : values()) {
            if (trait.attribute != null && trait.installed(stack))
                event.addModifier(trait.attribute, trait.modifier, EquipmentSlotGroup.bySlot(trait.piece.getSlot()));
        }
    }

    public static void heatGuard(LivingIncomingDamageEvent event) {
        if (event.getSource().is(DamageTypeTags.IS_FIRE)
                && HEAT_GUARD.installed(event.getEntity().getItemBySlot(EquipmentSlot.CHEST)))
            event.setAmount(event.getAmount() * .7f);
    }

    // Apply this independently of Swiftness and only while walking on land.
    public static void stride(PlayerTickEvent.Pre event) {
        var player = event.getEntity();
        if (player.level().isClientSide) return;
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        var bonus = QUICK_STRIDE.modifier;
        boolean walking = QUICK_STRIDE.installed(player.getItemBySlot(EquipmentSlot.LEGS))
                && player.onGround() && !player.isSprinting() && !player.isShiftKeyDown()
                && !player.isPassenger() && !player.isInWater() && !player.isInLava() && !player.getAbilities().flying;
        if (walking != speed.hasModifier(bonus.id())) {
            if (walking) speed.addTransientModifier(bonus);
            else speed.removeModifier(bonus.id());
        }
    }

    public static void glide(PlayerTickEvent.Post event) {
        var player = event.getEntity();
        if (!player.isShiftKeyDown() || player.onGround() || player.isPassenger() || player.getAbilities().flying
                || player.isFallFlying() || player.isInWater() || player.isInLava() || player.onClimbable()
                || !GLIDING.installed(player.getItemBySlot(EquipmentSlot.CHEST))) return;
        var velocity = player.getDeltaMovement();
        if (velocity.y >= -.08) return;
        var forward = player.getLookAngle().multiply(1, 0, 1).normalize();
        player.setDeltaMovement(velocity.x * .9 + forward.x * .035, -.08, velocity.z * .9 + forward.z * .035);
        player.resetFallDistance();
    }
}
