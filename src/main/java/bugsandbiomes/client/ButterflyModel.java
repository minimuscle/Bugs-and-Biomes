package bugsandbiomes.client;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.entity.ButterflyEntity;
import bugsandbiomes.entity.ButterflySpecies;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.util.math.Direction;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

import java.util.List;
import java.util.Set;

public final class ButterflyModel extends SinglePartEntityModel<ButterflyEntity> {
    private static final float HALF_WING_THICKNESS = 0.1f;
    private static final List<WingStep> FOREWING_STEPS = List.of(
            new WingStep(4.5f, 7.5f, -4.5f, -3.875f),
            new WingStep(3.25f, 7.5f, -3.875f, -2.875f),
            new WingStep(2.125f, 7.125f, -2.875f, -1.875f),
            new WingStep(1.0f, 6.5f, -1.875f, -0.875f),
            new WingStep(0, 5.5f, -0.875f, 0.125f),
            new WingStep(0, 4.0f, 0.125f, 0.875f));
    private static final List<WingStep> HINDWING_STEPS = List.of(
            new WingStep(1.875f, 5.75f, -1.35f, -0.85f),
            new WingStep(0.25f, 6.25f, -0.85f, -0.1f),
            new WingStep(0, 6.25f, -0.1f, 1.65f),
            new WingStep(0, 5.875f, 1.65f, 2.65f),
            new WingStep(0.25f, 5.25f, 2.65f, 3.4f),
            new WingStep(0.625f, 4.5f, 3.4f, 4.4f));

    private final ModelPart root;
    private final ModelPart leftWings;
    private final ModelPart rightWings;
    private float wingPhase;

    public ButterflyModel(ModelPart root) {
        super(RenderLayer::getEntityCutout);
        this.root = root;
        this.leftWings = root.getChild("wings_-1");
        this.rightWings = root.getChild("wings_1");
    }

    public static EntityModelLayer layer(ButterflySpecies species) {
        return new EntityModelLayer(BugsAndBiomes.id(species.path()), "main");
    }

    public static Identifier texture(ButterflySpecies species) {
        return BugsAndBiomes.id("textures/entity/" + species.path() + ".png");
    }

    public static TexturedModelData getTexturedModelData(ButterflySpecies species) {
        ModelData model = new ModelData();
        ModelPartData root = model.getRoot();
        root.addChild("body", ModelPartBuilder.create()
                .uv(0, 0).cuboid(-0.72f, 20.45f, -2.0f, 1.44f, 1.5f, 2.55f)
                .uv(9, 0).cuboid(-0.49f, 20.65f, -2.9f, 0.98f, 1.08f, 1.02f)
                .uv(14, 0).cuboid(-0.49f, 20.79f, 0.32f, 0.98f, 1.05f, 2.05f)
                .uv(21, 0).cuboid(-0.38f, 20.88f, 2.26f, 0.76f, 0.88f, 1.28f)
                .uv(26, 0).cuboid(-0.25f, 21.01f, 3.44f, 0.5f, 0.64f, 0.73f), ModelTransform.NONE);

        for (int side = -1; side <= 1; side += 2) {
            ModelPartData wings = root.addChild("wings_" + side, ModelPartBuilder.create(),
                    ModelTransform.pivot(side * 0.46f, 20.81f, -0.65f));
            boolean monarch = species == ButterflySpecies.MONARCH_BUTTERFLY;
            wings.addChild("forewing", createWing(side, 8, -4.5f, 7.5f, 5.5f, monarch ? FOREWING_STEPS : List.of()),
                    ModelTransform.NONE);
            wings.addChild("hindwing", createWing(side, 15, -1.35f, 6.25f, 5.75f, monarch ? HINDWING_STEPS : List.of()),
                    ModelTransform.pivot(0, 0.24f, 0));

            ModelPartData antenna = root.addChild("antenna_" + side, ModelPartBuilder.create()
                            .uv(0, 5).cuboid(-0.09f, -0.09f, -1.45f, 0.18f, 0.18f, 1.55f),
                    ModelTransform.of(side * 0.29f, 20.92f, -2.72f, -0.23f, -side * 0.53f, 0));
            antenna.addChild("tip", ModelPartBuilder.create()
                            .uv(4, 5).cuboid(-0.08f, -0.08f, -1.28f, 0.16f, 0.16f, 1.37f)
                            .uv(8, 5).cuboid(-0.15f, -0.13f, -1.55f, 0.30f, 0.26f, 0.49f),
                    ModelTransform.of(0, 0, -1.43f, -0.18f, side * 0.24f, 0));

            addLeg(root, side, "front", -1.48f, -0.74f, 0.53f);
            addLeg(root, side, "middle", -0.93f, 0.08f, 1.03f);
            addLeg(root, side, "rear", -0.35f, 0.67f, 1.19f);
        }

        return TexturedModelData.of(model, 32, 32);
    }

    private static ModelPartBuilder createWing(int side, int textureV, float front, float width, float depth,
                                               List<WingStep> steps) {
        ModelPartBuilder wing = ModelPartBuilder.create().mirrored(side < 0);
        // Expand a one-texel cuboid sampled from the atlas's dark antenna patch into each wing step.
        float texel = 0.125f;
        float halfTexel = texel / 2;
        for (WingStep step : steps) {
            float centerX = side * (step.innerX() + step.outerX()) / 2;
            float centerZ = (step.frontZ() + step.backZ()) / 2;
            wing.uv(9, 5).cuboid(centerX - halfTexel, -halfTexel, centerZ - halfTexel,
                    texel, texel, texel, new Dilation((step.outerX() - step.innerX()) / 2 - halfTexel,
                            HALF_WING_THICKNESS - halfTexel, (step.backZ() - step.frontZ()) / 2 - halfTexel));
        }

        // Keep the existing markings on both faces, just above and below the solid stepped wing.
        float x = side < 0 ? -width : 0;
        float surface = HALF_WING_THICKNESS + 0.015f;
        return wing.uv(0, textureV)
                .cuboid(x, -surface, front, width, 0, depth, Set.of(Direction.DOWN))
                .cuboid(x, surface, front, width, 0, depth, Set.of(Direction.UP));
    }

    private static void addLeg(ModelPartData root, int side, String name, float z, float pitch, float length) {
        ModelPartData leg = root.addChild(name + "_leg_" + side, ModelPartBuilder.create()
                        .uv(11, 5).cuboid(-0.095f, 0, -0.095f, 0.19f, length, 0.19f),
                ModelTransform.of(side * 0.53f, 21.66f, z, pitch, 0, -side * 0.72f));
        leg.addChild("foot", ModelPartBuilder.create()
                        .uv(13, 5).cuboid(-0.065f, 0, -0.065f, 0.13f, length * 0.72f, 0.13f),
                ModelTransform.of(0, length - 0.08f, 0, 0.3f, 0, side * 0.81f));
    }

    private record WingStep(float innerX, float outerX, float frontZ, float backZ) {
    }

    @Override
    public ModelPart getPart() {
        return root;
    }

    @Override
    public void animateModel(ButterflyEntity entity, float limbAngle, float limbDistance, float tickDelta) {
        wingPhase = entity.getWingPhase(tickDelta);
    }

    @Override
    public void setAngles(ButterflyEntity entity, float limbAngle, float limbDistance,
                          float animationProgress, float headYaw, float headPitch) {
        float flap = 0.50f + MathHelper.sin(wingPhase) * 0.80f;
        leftWings.roll = flap;
        rightWings.roll = -flap;
    }
}
