package bugsandbiomes.client;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.entity.BeetleEntity;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

import java.util.Set;

public final class LadybugModel extends HierarchicalModel<BeetleEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(BugsAndBiomes.id("ladybug"), "main");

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

    public static LayerDefinition getTexturedModelData() {
        MeshDefinition model = new MeshDefinition();
        PartDefinition root = model.getRoot();

        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 32).addBox(-3, 21, -2.5f, 6, 2, 6), PartPose.ZERO);

        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-2, 21, -4.75f, 4, 2, 2), PartPose.ZERO);

        for (int side = -1; side <= 1; side += 2) {
            float hingeX = side * 0.65f;
            int shellU = side < 0 ? 0 : 24;
            root.addOrReplaceChild("shell_" + side, CubeListBuilder.create()
                            .texOffs(shellU, 42).addBox(Math.min(0, side * 3.5f) - hingeX, 0, 0, 3.5f, 2, 7)
                            // The visible tops use the cuboids' DOWN faces because the renderer flips Y.
                            .texOffs(shellU, 53).addBox(Math.min(0, side * 2.5f) - hingeX, -1, 0.5f, 2.5f, 1, 6),
                    PartPose.offset(hingeX, 20, -3));

            root.addOrReplaceChild("wing_" + side, CubeListBuilder.create()
                            .texOffs(shellU, 14).addBox(side < 0 ? -2.5f : 0, 0, -0.5f, 2.5f, 0, 9,
                                    Set.of(Direction.DOWN)),
                    PartPose.offset(hingeX, 20.7f, -2.6f));

            root.addOrReplaceChild("antenna_" + side, CubeListBuilder.create()
                            .texOffs(32, 6).addBox(-0.5f, -0.5f, -1.5f, 1, 1, 2),
                    PartPose.offsetAndRotation(side * 1.1f, 21, -4.3f, -0.4f, -side * 0.32f, 0));
        }

        for (int leg = 0; leg < 6; leg++) {
            int side = (leg % 2) * 2 - 1;
            int row = leg / 2 - 1;
            root.addOrReplaceChild("leg_" + leg, CubeListBuilder.create()
                            .texOffs(32, 12).addBox(side < 0 ? -3 : 0, -0.5f, -0.5f, 3, 1, 1),
                    PartPose.offsetAndRotation(side * 2.1f, 22.45f, row * 2.1f + 0.2f,
                            0, -side * row * 0.42f, side * 0.4f));
        }

        return LayerDefinition.create(model, 64, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(BeetleEntity entity, float limbAngle, float limbDistance, float tickDelta) {
        shellOpening = entity.getShellOpening(tickDelta);
    }

    @Override
    public void setupAnim(BeetleEntity entity, float limbAngle, float limbDistance, float animationProgress,
                          float headYaw, float headPitch) {
        float lift = (0.52f + 0.045f * Mth.sin(animationProgress * 1.1f)) * shellOpening;
        leftShell.xRot = rightShell.xRot = lift;
        leftShell.yRot = -0.72f * shellOpening;
        rightShell.yRot = 0.72f * shellOpening;
        leftShell.zRot = 0.14f * shellOpening;
        rightShell.zRot = -0.14f * shellOpening;

        float wingExtension = Mth.clamp((shellOpening - 0.35f) / 0.65f, 0.0f, 1.0f);
        leftWing.visible = rightWing.visible = wingExtension > 0;
        leftWing.yRot = -1.2f * wingExtension;
        rightWing.yRot = 1.2f * wingExtension;
        float wingbeat = (-0.12f + 0.64f * Mth.sin(animationProgress * 2.1f)) * wingExtension;
        leftWing.xRot = rightWing.xRot = wingbeat;

        float stride = Mth.cos(limbAngle * 1.6f) * limbDistance * 0.65f * (1.0f - shellOpening);
        for (int leg = 0; leg < legs.length; leg++) {
            int tripod = (leg / 2 + leg % 2) % 2;
            legs[leg].yRot = legs[leg].getInitialPose().yRot + (tripod == 0 ? stride : -stride);
        }
    }
}
