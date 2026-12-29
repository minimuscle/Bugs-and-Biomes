package bugsandbiomes.client;

import bugsandbiomes.item.ArmourTrait;
import bugsandbiomes.item.InsectArmour;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

import java.util.ArrayList;
import java.util.List;

import static bugsandbiomes.item.ArmourTrait.*;

/** Attach details to the vanilla bones so they follow crouching, walking and arm poses. */
public final class TraitArmourModel extends HumanoidModel<LivingEntity> {
    private record Detail(ArmourTrait trait, ModelPart part) {}
    private final List<Detail> details = new ArrayList<>();

    private TraitArmourModel(ModelPart root) {
        super(root);
        for (var bone : List.of(head, body, rightArm, leftArm, rightLeg, leftLeg)) {
            for (var trait : ArmourTrait.values())
                if (bone.hasChild(trait.id)) details.add(new Detail(trait, bone.getChild(trait.id)));
        }
    }

    // The unused upper-right corner of the armour atlas contains 8 by 5 pixel swatches.
    private static void detail(PartDefinition bone, ArmourTrait trait, float... boxes) {
        int u = 32 + Integer.numberOfTrailingZeros(trait.bit) * 8;
        int v = switch (trait.piece) {
            case CHESTPLATE -> 5;
            case BOOTS -> 10;
            default -> 0;
        };
        // Fifth choices occupy the spare strip immediately to the right of the sleeve.
        if (trait.bit == 16) {
            u = 56;
            v += 16;
        }
        var cubes = CubeListBuilder.create();
        for (int i = 0; i < boxes.length; i += 6) {
            cubes.texOffs(u, v).addBox(boxes[i], boxes[i+1], boxes[i+2], boxes[i+3], boxes[i+4], boxes[i+5]);
        }
        bone.addOrReplaceChild(trait.id, cubes, PartPose.ZERO);
    }

    private static TraitArmourModel create(boolean inner) {
        var mesh = HumanoidModel.createMesh(new CubeDeformation(inner ? .5f : 1f), 0);
        var root = mesh.getRoot();
        // The hat UV area holds the detail swatches. Keep the bone for pose copying only.
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        var head = root.getChild("head");
        var torso = root.getChild("body");
        if (!inner) {
            detail(head, SENSORY, -4,-11,-3,1,3,1, 3,-11,-3,1,3,1,
                    -5,-12,-3,2,1,1, 3,-12,-3,2,1,1);
            detail(head, AIR_RESERVE, -1.5f,-2,-5.6f,3,2,1, -2,-1,-5.4f,1,1,1, 1,-1,-5.4f,1,1,1);
            detail(head, DIVING_LENS, -4,-4.3f,-5.5f,3,2,1, 1,-4.3f,-5.5f,3,2,1);
            detail(head, OBSERVATION_GOGGLES, -4,-4.2f,-6,3,2,1, 1,-4.2f,-6,3,2,1,
                    -1,-3.8f,-5.8f,2,1,1, -5.3f,-4,-5.7f,1,2,2, 4.3f,-4,-5.7f,1,2,2);
            detail(head, LONG_REACH, -1,-9.5f,-5.5f,2,4,1, -.5f,-10.5f,-4.5f,1,2,2);
            detail(torso, VITALITY, -1,3,-3.7f,2,2,1, -1.5f,3.4f,-3.6f,3,1,1);
            detail(torso, FREE_FLIGHT, -9,-2,4,3,4,1, 6,-2,4,3,4,1,
                    -8,2,4,5,4,1, 3,2,4,5,4,1, -7,6,4,3,4,1, 4,6,4,3,4,1,
                    -6,10,4,2,2,1, 4,10,4,2,2,1, -3,3,2.9f,2,2,2, 1,3,2.9f,2,2,2);
            detail(torso, GLIDING, -6,1,2.7f,5,4,1, 1,1,2.7f,5,4,1,
                    -5,5,2.8f,4,4,1, 1,5,2.8f,4,4,1, -4,9,2.7f,3,2,1, 1,9,2.7f,3,2,1);
        } else {
            detail(torso, STALKER, -1,9,-3.45f,2,2,1);
        }
        for (String side : List.of("left", "right")) {
            boolean left = side.equals("left");
            var leg = root.getChild(side + "_leg");
            if (inner) {
                detail(leg, QUICK_STRIDE, left ? 1 : -3,2.5f,-3.4f,2,1,1,
                        left ? 0 : -2,3.5f,-3.4f,2,1,1, left ? 2 : -3,1,-2,1,1,3);
                detail(leg, ANCHOR, left ? .4f : -3.4f, .3f,-3.1f,3,2,1);
                detail(leg, SWIMMER, left ? 2.4f : -3.4f, 2,-1,1,3,2,
                        left ? 3.4f : -4.4f, 3,0,1,2,2);
                detail(leg, SURE_FOOTED, -1.5f,4,-3.25f,3,2,1);
            } else {
                var arm = root.getChild(side + "_arm");
                float x = left ? -2 : -4;
                detail(arm, HARD_SHELL, x,-3.6f,-3.6f,6,2,2, x,-3.6f,-1.6f,6,2,2,
                        x,-3.6f,.4f,6,2,2, left ? 3.5f : -4.5f,-2,-1,1,2,2);
                detail(arm, HEAT_GUARD, x,4,-3.45f,6,1,1, x,6,-3.45f,6,1,1,
                        left ? 3.3f : -4.3f,4,-1,1,3,2);
                detail(leg, SOFT_LANDING, left ? 2.6f : -3.6f,8,-2,1,2,3,
                        left ? 3.6f : -4.6f,7,-1,1,2,3, -2,8,-3.5f,4,1,1);
                detail(leg, SWIFTNESS, -2.5f,6.5f,-3.45f,5,1,1, left ? 2.4f : -3.4f,6.5f,-3,1,1,3);
                detail(leg, CUSHIONED, -2.5f,12.15f,-3.25f,5,1,3, -2.5f,12.15f,-.25f,5,1,3);
                detail(leg, LEAP, -1.5f,7,2.75f,3,1,1, -.5f,8,2.75f,1,3,1, -1.5f,11,2.75f,3,1,1);
                detail(leg, CLIMBER, -1.5f,10,-4,1,2,2, .5f,10,-4,1,2,2);
            }
        }
        return new TraitArmourModel(LayerDefinition.create(mesh, 64, 32).bakeRoot());
    }

    static void register(RegisterClientExtensionsEvent event) {
        var extension = new IClientItemExtensions() {
            private TraitArmourModel outer, inner;

            @Override public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack,
                    EquipmentSlot slot, HumanoidModel<?> original) {
                if (mask(stack) == 0 && slot != EquipmentSlot.HEAD) return original;
                if (outer == null) {
                    outer = create(false);
                    inner = create(true);
                }
                var model = slot == EquipmentSlot.LEGS ? inner : outer;
                for (var detail : model.details) detail.part.visible = detail.trait.installed(stack);
                return model;
            }
        };
        InsectArmour.ITEMS.getEntries().forEach(item -> event.registerItem(extension, item.get()));
    }

    static void decorations(RegisterItemDecorationsEvent event) {
        InsectArmour.ITEMS.getEntries().forEach(item -> event.register(item.get(), (graphics, font, stack, x, y) -> {
            if (mask(stack) == 0) return false;
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 210);
            int offset = 0;
            for (var trait : ArmourTrait.values()) if (trait.installed(stack)) {
                graphics.fill(x + offset, y, x + offset + 4, y + 4, 0xff202020);
                graphics.fill(x + offset + 1, y + 1, x + offset + 3, y + 3, 0xff000000 | trait.colour);
                offset += 4;
            }
            graphics.pose().popPose();
            return true;
        }));
    }
}
