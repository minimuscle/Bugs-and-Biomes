package bugsandbiomes.client;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.entity.LadybugEntity;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;

import java.util.Set;

public final class LadybugModel extends SinglePartEntityModel<LadybugEntity> {
    public static final EntityModelLayer LAYER = new EntityModelLayer(BugsAndBiomes.id("ladybug"), "main");

    private final ModelPart root;
    private final ModelPart leftShell;
    private final ModelPart rightShell;
    private final ModelPart leftWing;
    private final ModelPart rightWing;
    private final ModelPart[] legs = new ModelPart[6];
    private float shellOpening;

    public LadybugModel(ModelPart root) {
        this.root = root;
        this.leftShell = root.getChild("shell_-1");
        this.rightShell = root.getChild("shell_1");
        this.leftWing = root.getChild("wing_-1");
        this.rightWing = root.getChild("wing_1");
        for (int leg = 0; leg < legs.length; leg++) {
            legs[leg] = root.getChild("leg_" + leg);
        }
    }

    public static TexturedModelData getTexturedModelData() {
        ModelData model = new ModelData();
        ModelPartData root = model.getRoot();

        root.addChild("body", ModelPartBuilder.create()
                .uv(0, 32).cuboid(-3, 21, -2.5f, 6, 2, 6), ModelTransform.NONE);

        root.addChild("head", ModelPartBuilder.create()
                .uv(32, 0).cuboid(-2, 21, -4.75f, 4, 2, 2), ModelTransform.NONE);

        for (int side = -1; side <= 1; side += 2) {
            float hingeX = side * 0.65f;
            int shellU = side < 0 ? 0 : 24;
            root.addChild("shell_" + side, ModelPartBuilder.create()
                            .uv(shellU, 42).cuboid(Math.min(0, side * 3.5f) - hingeX, 0, 0, 3.5f, 2, 7)
                            // The visible tops use the cuboids' DOWN faces because the renderer flips Y.
                            .uv(shellU, 53).cuboid(Math.min(0, side * 2.5f) - hingeX, -1, 0.5f, 2.5f, 1, 6),
                    ModelTransform.pivot(hingeX, 20, -3));

            root.addChild("wing_" + side, ModelPartBuilder.create()
                            .uv(shellU, 14).cuboid(side < 0 ? -2.5f : 0, 0, -0.5f, 2.5f, 0, 9,
                                    Set.of(Direction.DOWN)),
                    ModelTransform.pivot(hingeX, 20.7f, -2.6f));

            root.addChild("antenna_" + side, ModelPartBuilder.create()
                            .uv(32, 6).cuboid(-0.5f, -0.5f, -1.5f, 1, 1, 2),
                    ModelTransform.of(side * 1.1f, 21, -4.3f, -0.4f, -side * 0.32f, 0));
        }

        for (int leg = 0; leg < 6; leg++) {
            int side = (leg % 2) * 2 - 1;
            int row = leg / 2 - 1;
            root.addChild("leg_" + leg, ModelPartBuilder.create()
                            .uv(32, 12).cuboid(side < 0 ? -3 : 0, -0.5f, -0.5f, 3, 1, 1),
                    ModelTransform.of(side * 2.1f, 22.45f, row * 2.1f + 0.2f,
                            0, -side * row * 0.42f, side * 0.4f));
        }

        return TexturedModelData.of(model, 64, 64);
    }

    @Override
    public ModelPart getPart() {
        return root;
    }

    @Override
    public void animateModel(LadybugEntity entity, float limbAngle, float limbDistance, float tickDelta) {
        shellOpening = entity.getShellOpening(tickDelta);
    }

    @Override
    public void setAngles(LadybugEntity entity, float limbAngle, float limbDistance, float animationProgress,
                          float headYaw, float headPitch) {
        float lift = (0.52f + 0.045f * MathHelper.sin(animationProgress * 1.1f)) * shellOpening;
        leftShell.pitch = rightShell.pitch = lift;
        leftShell.yaw = -0.72f * shellOpening;
        rightShell.yaw = 0.72f * shellOpening;
        leftShell.roll = 0.14f * shellOpening;
        rightShell.roll = -0.14f * shellOpening;

        float wingExtension = MathHelper.clamp((shellOpening - 0.35f) / 0.65f, 0.0f, 1.0f);
        leftWing.visible = rightWing.visible = wingExtension > 0;
        leftWing.yaw = -1.2f * wingExtension;
        rightWing.yaw = 1.2f * wingExtension;
        float wingbeat = (-0.12f + 0.64f * MathHelper.sin(animationProgress * 2.1f)) * wingExtension;
        leftWing.pitch = rightWing.pitch = wingbeat;

        float stride = MathHelper.cos(limbAngle * 1.6f) * limbDistance * 0.65f * (1.0f - shellOpening);
        for (int leg = 0; leg < legs.length; leg++) {
            int tripod = (leg / 2 + leg % 2) % 2;
            legs[leg].yaw = legs[leg].getDefaultTransform().yaw + (tripod == 0 ? stride : -stride);
        }
    }
}
