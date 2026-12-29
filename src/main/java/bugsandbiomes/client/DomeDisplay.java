package bugsandbiomes.client;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.entity.BeetleSpecies;
import bugsandbiomes.entity.ButterflySpecies;
import bugsandbiomes.item.BugItem;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.HierarchicalModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import com.mojang.math.Axis;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

final class DomeDisplay {
    private static final ResourceLocation PERCH_TEXTURE = BugsAndBiomes.id("textures/entity/dome_perches.png");
    private static final ResourceLocation LADYBUG_TEXTURE = BugsAndBiomes.id("textures/entity/ladybug.png");
    private static final ResourceLocation PETAL_TEXTURE = BugsAndBiomes.id("textures/entity/dome_petals.png");
    private static final float BLOOM_HEIGHT = 4.3f;

    enum View {
        PLACED, PREVIEW
    }

    private record FlowerStyle(int petalColor, float tilt, float heading, float move) {
        static FlowerStyle forSpecies(ButterflySpecies species) {
            return switch (species) {
                case MONARCH_BUTTERFLY -> new FlowerStyle(0, 52, -140, 0);
                case BLUE_MORPHO -> new FlowerStyle(0xf7bf63, 39, 141, -0.45f);
                case MALABAR_BANDED_PEACOCK -> new FlowerStyle(0xf19eb0, 45, -151, 0.40f);
                case CAIRNS_BIRDWING -> new FlowerStyle(0xe6a655, 34, 159, 0.30f);
                case PERIANDER_METALMARK -> new FlowerStyle(0xffe4a8, 49, -129, -0.45f);
                case CLIPPER -> new FlowerStyle(0xedaa96, 36, -143, 0.35f);
                case CRAMERS_EIGHTY_EIGHT -> new FlowerStyle(0xd593ec, 48, 132, 0.45f);
                case EMERALD_SWALLOWTAIL -> new FlowerStyle(0xeba2d7, 43, 143, -0.35f);
                case QUEEN_OF_SPAIN_FRITILLARY -> new FlowerStyle(0xabb9fc, 48, -157, 0.25f);
                case CRIMSON_ROSE -> new FlowerStyle(0xf4d9ba, 41, 147, 0.40f);
                case GIANT_PURPLE_EMPEROR -> new FlowerStyle(0xffbd89, 44, -146, -0.25f);
                case CLOUDLESS_SULPHUR -> new FlowerStyle(0xaac8ff, 46, 155, 0.30f);
            };
        }
    }

    private record DisplayButterfly(ButterflyModel model, ResourceLocation texture, float size, FlowerStyle flower) {
    }

    private record LeafDisplay(HierarchicalModel<?> model, ResourceLocation texture, float scale) {}

    private final Map<EntityType<?>, LeafDisplay> beetles = new HashMap<>();
    private final Map<EntityType<?>, DisplayButterfly> butterflies = new HashMap<>();
    private final Function<ModelLayerLocation, ModelPart> loadPart;
    private final ModelPart leaf;
    private final ModelPart stem;
    private final ModelPart bloom;
    private final ModelPart petals;

    DomeDisplay(Function<ModelLayerLocation, ModelPart> loadPart) {
        this.loadPart = loadPart;
        LadybugModel ladybug = new LadybugModel(loadPart.apply(LadybugModel.LAYER));
        ladybug.setupAnim(null, 0, 0, 0, 0, 0);
        beetles.put(BugsAndBiomes.LADYBUG.get(), new LeafDisplay(ladybug, LADYBUG_TEXTURE, 0.65f));
        for (BeetleSpecies species : BeetleSpecies.values()) {
            BeetleModel model = new BeetleModel(loadPart.apply(BeetleModel.layer(species)));
            beetles.put(BugsAndBiomes.beetleType(species), new LeafDisplay(model, BeetleModel.texture(species),
                    species.scale() * 0.86f));
        }
        for (ButterflySpecies species : ButterflySpecies.values()) {
            ButterflyModel model = new ButterflyModel(loadPart.apply(ButterflyModel.layer(species)));
            model.setupAnim(null, 0, 0, 0, 0, 0);
            float size = Math.min(0.6f, species.scale() * 1.2f);
            butterflies.put(BugsAndBiomes.butterflyType(species),
                    new DisplayButterfly(model, ButterflyModel.texture(species), size, FlowerStyle.forSpecies(species)));
        }
        ModelPart perches = createPerches();
        leaf = perches.getChild("leaf");
        stem = perches.getChild("stem");
        bloom = perches.getChild("bloom");
        petals = perches.getChild("petals");
    }

    private LeafDisplay leafDisplay(EntityType<?> type) {
        return beetles.computeIfAbsent(type, key -> {
            var profile = bugsandbiomes.SpeciesProfile.of(key);
            if (profile == null || profile.original()) return null;
            return new LeafDisplay(new WildModel<>(loadPart.apply(WildModel.layer(profile))),
                    WildModel.texture(profile), Math.min(.6f,profile.size() * 1.08f));
        });
    }

    void render(ItemStack stack, PoseStack matrices, MultiBufferSource vertices, int light, int overlay,
                View view) {
        if (!(stack.getItem() instanceof BugItem bug)) {
            return;
        }

        LeafDisplay beetle = leafDisplay(bug.bugType());
        if (beetle != null) {
            matrices.pushPose();
            matrices.mulPose(Axis.YP.rotationDegrees(45));
            renderPerch(leaf, matrices, vertices, light, overlay);
            renderBug(beetle.model(), beetle.texture(), 2.3f, beetle.scale(), matrices, vertices, light, overlay);
            matrices.popPose();
            return;
        }

        DisplayButterfly butterfly = butterflies.get(bug.bugType());
        if (butterfly == null) {
            return;
        }
        FlowerStyle flower = butterfly.flower();
        matrices.pushPose();
        matrices.translate(flower.move() / 16, 0, 0);
        if (view == View.PREVIEW) {
            matrices.mulPose(Axis.YP.rotationDegrees(-45));
        }
        renderPerch(stem, matrices, vertices, light, overlay);
        matrices.translate(0, BLOOM_HEIGHT / 16, 0);
        if (view == View.PLACED) {
            matrices.mulPose(Axis.XP.rotationDegrees(flower.tilt()));
        }
        renderPerch(bloom, matrices, vertices, light, overlay);
        renderPetals(flower.petalColor(), matrices, vertices, light, overlay);
        if (view == View.PLACED) {
            matrices.mulPose(Axis.YP.rotationDegrees(flower.heading()));
        }
        renderBug(butterfly.model(), butterfly.texture(), 0.5f, butterfly.size(), matrices, vertices, light, overlay);
        matrices.popPose();
    }

    void livingBug(BugItem bug, float age, PoseStack pose, MultiBufferSource vertices, int light, int overlay) {
        DisplayButterfly butterfly = butterflies.get(bug.bugType());
        if (butterfly != null) {
            float angle = .62f + .58f * Mth.sin(age * .43f);
            butterfly.model().root().getChild("wings_-1").zRot = angle;
            butterfly.model().root().getChild("wings_1").zRot = -angle;
            renderBug(butterfly.model(), butterfly.texture(), 0, .32f, pose, vertices, light, overlay);
            return;
        }
        LeafDisplay display = leafDisplay(bug.bugType());
        if (display == null) return;
        if (display.model() instanceof WildModel<?> wild) {
            wild.pose(Mth.sin(age * .56f), age * .34f, .5f, Mth.sin(age * .11f), 0);
        } else {
            display.model().setupAnim(null, age * .19f, .42f, age, 0, 0);
        }
        renderBug(display.model(), display.texture(), 0, Math.min(.36f, display.scale() * .64f),
                pose, vertices, light, overlay);
    }

    void examine(BugItem bug, PoseStack pose, MultiBufferSource vertices, int light, int overlay) {
        DisplayButterfly butterfly = butterflies.get(bug.bugType());
        if (butterfly != null) {
            butterfly.model().root().getChild("wings_-1").zRot = 0;
            butterfly.model().root().getChild("wings_1").zRot = 0;
            butterfly.model().renderToBuffer(pose, vertices.getBuffer(butterfly.model().renderType(butterfly.texture())), light, overlay);
        } else {
            LeafDisplay beetle = leafDisplay(bug.bugType());
            if (beetle != null) beetle.model().renderToBuffer(pose, vertices.getBuffer(beetle.model().renderType(beetle.texture())), light, overlay);
        }
    }

    private void renderPetals(int color, PoseStack matrices, MultiBufferSource vertices, int light, int overlay) {
        if (color == 0) {
            renderPerch(petals, matrices, vertices, light, overlay);
            return;
        }
        matrices.pushPose();
        matrices.scale(1, -1, -1);
        petals.render(matrices, vertices.getBuffer(RenderType.entityCutout(PETAL_TEXTURE)), light, overlay,
                0xff000000 | color);
        matrices.popPose();
    }

    private static void renderPerch(ModelPart perch, PoseStack matrices, MultiBufferSource vertices,
                                    int light, int overlay) {
        matrices.pushPose();
        matrices.scale(1, -1, -1);
        perch.render(matrices, vertices.getBuffer(RenderType.entityCutout(PERCH_TEXTURE)), light, overlay);
        matrices.popPose();
    }

    private static void renderBug(HierarchicalModel<?> bug, ResourceLocation texture, float height, float size,
                                  PoseStack matrices, MultiBufferSource vertices, int light, int overlay) {
        matrices.translate(0, height / 16, 0);
        matrices.scale(size, -size, -size);
        matrices.translate(0, -1.48, 0);
        bug.renderToBuffer(matrices, vertices.getBuffer(bug.renderType(texture)), light, overlay);
    }

    private static ModelPart createPerches() {
        MeshDefinition model = new MeshDefinition();
        PartDefinition root = model.getRoot();
        root.addOrReplaceChild("leaf", CubeListBuilder.create()
                .texOffs(24, 0).addBox(-0.35f, -2.1f, 0.9f, 0.7f, 2.1f, 0.7f)
                .texOffs(0, 0).addBox(-3.0f, -2.28f, -2.3f, 6, 0.34f, 4.4f)
                .texOffs(16, 0).addBox(-2.1f, -2.28f, -3.2f, 4.2f, 0.34f, 0.9f)
                .texOffs(16, 2).addBox(-0.95f, -2.28f, -4, 1.9f, 0.34f, 0.8f)
                .texOffs(16, 4).addBox(-2.25f, -2.28f, 2.1f, 4.5f, 0.34f, 0.85f)
                .texOffs(0, 6).addBox(-0.17f, -2.38f, -3.8f, 0.34f, 0.12f, 6.5f), PartPose.ZERO);

        PartDefinition stem = root.addOrReplaceChild("stem", CubeListBuilder.create()
                .texOffs(24, 0).addBox(-0.32f, -BLOOM_HEIGHT, -0.32f, 0.64f, BLOOM_HEIGHT, 0.64f), PartPose.ZERO);
        for (int side = -1; side <= 1; side += 2) {
            stem.addOrReplaceChild("leaf_" + side, CubeListBuilder.create()
                            .texOffs(16, 4).addBox(-0.7f, -0.18f, 0, 1.4f, 0.25f, 2.6f),
                    PartPose.offsetAndRotation(0, -1.4f - side * 0.35f, 0, 0.37f, side * 1.25f, 0));
        }

        root.addOrReplaceChild("bloom", CubeListBuilder.create()
                .texOffs(16, 12).addBox(-1.12f, -0.6f, -1.12f, 2.24f, 0.9f, 2.24f)
                .texOffs(16, 18).addBox(-0.78f, -0.85f, -0.78f, 1.56f, 0.25f, 1.56f), PartPose.ZERO);
        PartDefinition petals = root.addOrReplaceChild("petals", CubeListBuilder.create(), PartPose.ZERO);
        for (int i = 0; i < 8; i++) {
            petals.addOrReplaceChild("petal_" + i, CubeListBuilder.create()
                            .texOffs(0, i % 2 == 0 ? 15 : 22).addBox(-0.76f, -0.16f, 0.66f, 1.52f, 0.38f, 2.65f),
                    PartPose.offsetAndRotation(0, 0, 0, -0.19f, i * Mth.PI / 4, 0));
        }
        return LayerDefinition.create(model, 32, 32).bakeRoot();
    }
}
