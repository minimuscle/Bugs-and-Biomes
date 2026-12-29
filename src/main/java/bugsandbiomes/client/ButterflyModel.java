package bugsandbiomes.client;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.entity.ButterflyEntity;
import bugsandbiomes.entity.ButterflySpecies;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.Set;

public final class ButterflyModel extends HierarchicalModel<ButterflyEntity> {
    private static final float HALF_WING_THICKNESS = 0.1f;
    private final ModelPart root;
    private final ModelPart leftWings;
    private final ModelPart rightWings;
    private float wingPhase;

    public ButterflyModel(ModelPart root) {
        super(RenderType::entityCutout);
        this.root = root;
        this.leftWings = root.getChild("wings_-1");
        this.rightWings = root.getChild("wings_1");
    }

    public static ModelLayerLocation layer(ButterflySpecies species) {
        return new ModelLayerLocation(BugsAndBiomes.id(species.path()), "main");
    }

    public static ResourceLocation texture(ButterflySpecies species) {
        return BugsAndBiomes.id("textures/entity/" + species.path() + ".png");
    }

    public static LayerDefinition getTexturedModelData() {
        MeshDefinition model = new MeshDefinition();
        PartDefinition root = model.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-0.72f, 20.45f, -2.0f, 1.44f, 1.5f, 2.55f)
                .texOffs(9, 0).addBox(-0.49f, 20.65f, -2.9f, 0.98f, 1.08f, 1.02f)
                .texOffs(14, 0).addBox(-0.49f, 20.79f, 0.32f, 0.98f, 1.05f, 2.05f)
                .texOffs(21, 0).addBox(-0.38f, 20.88f, 2.26f, 0.76f, 0.88f, 1.28f)
                .texOffs(26, 0).addBox(-0.25f, 21.01f, 3.44f, 0.5f, 0.64f, 0.73f), PartPose.ZERO);

        for (int side = -1; side <= 1; side += 2) {
            PartDefinition wings = root.addOrReplaceChild("wings_" + side, CubeListBuilder.create(),
                    PartPose.offset(side * 0.46f, 20.81f, -0.65f));
            wings.addOrReplaceChild("forewing", createWing(side, 8, -4.5f, 7.5f, 5.5f),
                    PartPose.ZERO);
            wings.addOrReplaceChild("hindwing", createWing(side, 15, -1.35f, 6.25f, 5.75f),
                    PartPose.offset(0, 0.24f, 0));

            PartDefinition antenna = root.addOrReplaceChild("antenna_" + side, CubeListBuilder.create()
                            .texOffs(0, 5).addBox(-0.09f, -0.09f, -1.45f, 0.18f, 0.18f, 1.55f),
                    PartPose.offsetAndRotation(side * 0.29f, 20.92f, -2.72f, -0.23f, -side * 0.53f, 0));
            antenna.addOrReplaceChild("tip", CubeListBuilder.create()
                            .texOffs(4, 5).addBox(-0.08f, -0.08f, -1.28f, 0.16f, 0.16f, 1.37f)
                            .texOffs(8, 5).addBox(-0.15f, -0.13f, -1.55f, 0.30f, 0.26f, 0.49f),
                    PartPose.offsetAndRotation(0, 0, -1.43f, -0.18f, side * 0.24f, 0));

            addLeg(root, side, "front", -1.48f, -0.74f, 0.53f);
            addLeg(root, side, "middle", -0.93f, 0.08f, 1.03f);
            addLeg(root, side, "rear", -0.35f, 0.67f, 1.19f);
        }

        return LayerDefinition.create(model, 32, 32);
    }

    private static CubeListBuilder createWing(int side, int textureV, float front, float width, float depth) {
        CubeListBuilder wing = CubeListBuilder.create().mirror(side < 0);
        float x = side < 0 ? -width : 0;
        float surface = HALF_WING_THICKNESS + 0.015f;
        return wing.texOffs(0, textureV)
                .addBox(x, -surface, front, width, 0, depth, Set.of(Direction.DOWN))
                .addBox(x, surface, front, width, 0, depth, Set.of(Direction.UP));
    }

    private static void addLeg(PartDefinition root, int side, String name, float z, float xRot, float length) {
        PartDefinition leg = root.addOrReplaceChild(name + "_leg_" + side, CubeListBuilder.create()
                        .texOffs(11, 5).addBox(-0.095f, 0, -0.095f, 0.19f, length, 0.19f),
                PartPose.offsetAndRotation(side * 0.53f, 21.66f, z, xRot, 0, -side * 0.72f));
        leg.addOrReplaceChild("foot", CubeListBuilder.create()
                        .texOffs(13, 5).addBox(-0.065f, 0, -0.065f, 0.13f, length * 0.72f, 0.13f),
                PartPose.offsetAndRotation(0, length - 0.08f, 0, 0.3f, 0, side * 0.81f));
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(ButterflyEntity entity, float limbAngle, float limbDistance, float tickDelta) {
        wingPhase = entity.getWingPhase(tickDelta);
    }

    @Override
    public void setupAnim(ButterflyEntity entity, float limbAngle, float limbDistance,
                          float animationProgress, float headYaw, float headPitch) {
        float flap = 0.50f + Mth.sin(wingPhase) * 0.80f;
        leftWings.zRot = flap;
        rightWings.zRot = -flap;
    }
}
