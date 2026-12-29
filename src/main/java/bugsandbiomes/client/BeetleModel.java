package bugsandbiomes.client;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.entity.BeetleEntity;
import bugsandbiomes.entity.BeetleSpecies;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class BeetleModel extends HierarchicalModel<BeetleEntity> {
    private final ModelPart root;
    private final ModelPart[] covers = new ModelPart[2];
    private final ModelPart[] wings = new ModelPart[2];
    private final ModelPart[] legs = new ModelPart[6];
    private float opening;

    public BeetleModel(ModelPart root) {
        this.root = root;
        for (int i = 0; i < 2; i++) {
            covers[i] = root.getChild("cover_" + i);
            wings[i] = root.getChild("wing_" + i);
            wings[i].visible = false;
        }
        for (int i = 0; i < legs.length; i++) {
            legs[i] = root.getChild("leg_" + i);
        }
    }

    public static ModelLayerLocation layer(BeetleSpecies species) {
        return new ModelLayerLocation(BugsAndBiomes.id(species.path()), "main");
    }

    public static ResourceLocation texture(BeetleSpecies species) {
        return BugsAndBiomes.id("textures/entity/" + species.path() + ".png");
    }

    public static LayerDefinition createLayer(BeetleSpecies species) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        boolean stag = species == BeetleSpecies.STAG_BEETLE;
        float headWidth = stag ? 4.5f : 3.5f;
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-2.5f, 21, -1, 5, 1.75f, 5.5f)
                .texOffs(16, 0).addBox(-2.6f, 19.6f, -3.6f, 5.2f, 3, 2.9f)
                .texOffs(16, 8).addBox(-2, 19.1f, -3.25f, 4, 0.5f, 2.4f)
                .texOffs(32, 0).addBox(-headWidth / 2, 20.25f, -5.5f, headWidth, 2, 2), PartPose.ZERO);
        for (int i = 0; i < 2; i++) {
            int side = i * 2 - 1;
            root.addOrReplaceChild("eye_" + i, CubeListBuilder.create()
                    .texOffs(48, 16).addBox(-0.36f, -0.36f, -0.4f, 0.72f, 0.72f, 0.8f),
                    PartPose.offset(side * headWidth / 2, 20.8f, -4.9f));
            root.addOrReplaceChild("antenna_" + i, CubeListBuilder.create()
                    .texOffs(32, 16).addBox(-0.14f, -0.14f, -1.9f, 0.28f, 0.28f, 2)
                    .texOffs(32, 16).addBox(-0.26f, -0.3f, -2.2f, 0.52f, 0.6f, 0.6f),
                    PartPose.offsetAndRotation(side * 1.5f, 21, -5, -0.28f, -side * 0.85f, 0));
            root.addOrReplaceChild("cover_" + i, CubeListBuilder.create().mirror(i == 0)
                    .texOffs(0, 16).addBox(i == 0 ? -2.72f : 0, -1.25f, 0, 2.72f, 1.7f, 5.5f)
                    .texOffs(16, 16).addBox(i == 0 ? -2.17f : 0, -1.8f, 0.25f, 2.17f, 0.55f, 4.75f)
                    .texOffs(0, 25).addBox(i == 0 ? -2 : 0, -0.9f, 5.5f, 2, 1.4f, 0.65f),
                    PartPose.offset(side * 0.065f, 21, -0.65f));
            root.addOrReplaceChild("wing_" + i, CubeListBuilder.create()
                    .texOffs(0, 32).addBox(i == 0 ? -2.3f : 0, 0, 0, 2.3f, 0.1f, 7),
                    PartPose.offset(side * 1.8f, 20.8f, -0.5f));
            for (int row = 0; row < 3; row++) {
                PartDefinition leg = root.addOrReplaceChild("leg_" + (row * 2 + i), CubeListBuilder.create()
                        .texOffs(32, 16).addBox(side < 0 ? -2.3f : 0, -0.3f, -0.32f, 2.3f, 0.6f, 0.64f),
                        PartPose.offsetAndRotation(side * 1.95f, 22, -2.7f + row * 2.6f, 0, side * (1 - row) * 0.68f, 0));
                leg.addOrReplaceChild("foot", CubeListBuilder.create()
                        .texOffs(32, 16).addBox(-0.27f, 0, -0.26f, 0.54f, 2, 0.52f)
                        .texOffs(32, 16).addBox(side < 0 ? -0.8f : 0, 1.75f, -0.3f, 0.8f, 0.3f, 0.6f),
                        PartPose.offsetAndRotation(side * 2, 0, 0, 0, 0, -side * 0.32f));
            }
        }
        addHorns(root, species);
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static void addHorns(PartDefinition root, BeetleSpecies species) {
        switch (species) {
            case RHINOCEROS_BEETLE -> root.addOrReplaceChild("horn", CubeListBuilder.create()
                    .texOffs(32, 8).addBox(-0.7f, 19.5f, -6.5f, 1.4f, 2, 1.6f)
                    .texOffs(32, 8).addBox(-0.55f, 18.25f, -7.25f, 1.1f, 1.75f, 1.5f)
                    .texOffs(32, 8).addBox(-0.4f, 17, -7.3f, 0.8f, 1.5f, 1)
                    .texOffs(32, 8).addBox(-0.3f, 16.4f, -6.9f, 0.6f, 0.7f, 1), PartPose.ZERO);
            case STAG_BEETLE -> {
                for (int side : new int[]{-1, 1}) {
                    root.addOrReplaceChild("mandible_" + side, CubeListBuilder.create()
                            .texOffs(32, 8).addBox(-0.55f, -0.5f, -2, 1.1f, 1, 2.25f)
                            .texOffs(32, 8).addBox(side * 0.5f - 0.4f, -0.6f, -3.5f, 0.8f, 0.9f, 2.25f)
                            .texOffs(32, 8).addBox(-0.6f, -0.75f, -4, 1.2f, 0.8f, 0.8f)
                            .texOffs(32, 8).addBox(-side * 0.65f - 0.5f, -0.9f, -4.5f, 1, 0.65f, 0.8f)
                            .texOffs(32, 8).addBox(-side * 0.75f - 0.5f, -0.35f, -2.15f, 1, 0.7f, 0.7f),
                            PartPose.offset(side * 1.45f, 21, -5.35f));
                }
            }
            case HERCULES_BEETLE -> root.addOrReplaceChild("pincers", CubeListBuilder.create()
                    .texOffs(32, 8).addBox(-0.9f, 18, -5, 1.8f, 2, 2.8f)
                    .texOffs(32, 8).addBox(-0.65f, 17.7f, -9.5f, 1.3f, 1.2f, 5)
                    .texOffs(32, 8).addBox(-0.45f, 18.1f, -10.6f, 0.9f, 1, 1.3f)
                    .texOffs(32, 8).addBox(-0.3f, 19, -10.7f, 0.6f, 0.75f, 0.7f)
                    .texOffs(32, 8).addBox(-0.5f, 20.9f, -8.65f, 1, 1, 3.5f)
                    .texOffs(32, 8).addBox(-0.32f, 20.1f, -9.25f, 0.64f, 1.25f, 1), PartPose.ZERO);
        }
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(BeetleEntity entity, float stride, float amount, float partialTick) {
        opening = entity.getShellOpening(partialTick);
    }

    @Override
    public void setupAnim(BeetleEntity entity, float stride, float amount, float age, float yaw, float pitch) {
        float step = Mth.cos(stride * 1.8f) * amount * (1 - opening) * 0.65f;
        for (int i = 0; i < legs.length; i++) {
            legs[i].yRot = legs[i].getInitialPose().yRot + ((i / 2 + i) % 2 == 0 ? step : -step);
        }
        for (int i = 0; i < 2; i++) {
            int side = i * 2 - 1;
            covers[i].yRot = side * 0.8f * opening;
            covers[i].xRot = 0.56f * opening;
            wings[i].visible = opening > 0.35f;
            wings[i].yRot = side * 1.33f * opening;
            wings[i].xRot = Mth.sin(age * 2.1f) * 0.64f * opening;
        }
    }
}
