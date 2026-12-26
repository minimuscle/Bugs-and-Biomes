package bugsandbiomes.client;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.entity.ButterflySpecies;
import bugsandbiomes.item.BugItem;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EntityType;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

final class DomeDisplay {
    private static final Identifier PERCH_TEXTURE = BugsAndBiomes.id("textures/entity/dome_perches.png");
    private static final Identifier LADYBUG_TEXTURE = BugsAndBiomes.id("textures/entity/ladybug.png");
    private static final Identifier PETAL_TEXTURE = BugsAndBiomes.id("textures/entity/dome_petals.png");
    private static final float BLOOM_HEIGHT = 4.3f;

    enum View {
        PLACED, PREVIEW
    }

    private record FlowerStyle(int petalColor, float tilt, float heading, float offset) {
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

    private record DisplayButterfly(ButterflyModel model, Identifier texture, float size, FlowerStyle flower) {
    }

    private final LadybugModel ladybug;
    private final Map<EntityType<?>, DisplayButterfly> butterflies = new HashMap<>();
    private final ModelPart leaf;
    private final ModelPart stem;
    private final ModelPart bloom;
    private final ModelPart petals;

    DomeDisplay(Function<EntityModelLayer, ModelPart> loadPart) {
        ladybug = new LadybugModel(loadPart.apply(LadybugModel.LAYER));
        ladybug.setAngles(null, 0, 0, 0, 0, 0);
        for (ButterflySpecies species : ButterflySpecies.values()) {
            ButterflyModel model = new ButterflyModel(loadPart.apply(ButterflyModel.layer(species)));
            model.setAngles(null, 0, 0, 0, 0, 0);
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

    void render(ItemStack stack, MatrixStack matrices, VertexConsumerProvider vertices, int light, int overlay,
                View view) {
        if (!(stack.getItem() instanceof BugItem bug)) {
            return;
        }

        if (bug.represents(BugsAndBiomes.LADYBUG)) {
            matrices.push();
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(45));
            renderPerch(leaf, matrices, vertices, light, overlay);
            renderBug(ladybug, LADYBUG_TEXTURE, 2.3f, 0.65f, matrices, vertices, light, overlay);
            matrices.pop();
            return;
        }

        DisplayButterfly butterfly = butterflies.get(bug.bugType());
        if (butterfly == null) {
            return;
        }
        FlowerStyle flower = butterfly.flower();
        matrices.push();
        matrices.translate(flower.offset() / 16, 0, 0);
        if (view == View.PREVIEW) {
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-45));
        }
        renderPerch(stem, matrices, vertices, light, overlay);
        matrices.translate(0, BLOOM_HEIGHT / 16, 0);
        if (view == View.PLACED) {
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(flower.tilt()));
        }
        renderPerch(bloom, matrices, vertices, light, overlay);
        renderPetals(flower.petalColor(), matrices, vertices, light, overlay);
        if (view == View.PLACED) {
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(flower.heading()));
        }
        renderBug(butterfly.model(), butterfly.texture(), 0.5f, butterfly.size(), matrices, vertices, light, overlay);
        matrices.pop();
    }

    private void renderPetals(int color, MatrixStack matrices, VertexConsumerProvider vertices, int light, int overlay) {
        if (color == 0) {
            renderPerch(petals, matrices, vertices, light, overlay);
            return;
        }
        matrices.push();
        matrices.scale(1, -1, -1);
        petals.render(matrices, vertices.getBuffer(RenderLayer.getEntityCutout(PETAL_TEXTURE)), light, overlay,
                (color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, 1);
        matrices.pop();
    }

    private static void renderPerch(ModelPart perch, MatrixStack matrices, VertexConsumerProvider vertices,
                                    int light, int overlay) {
        matrices.push();
        matrices.scale(1, -1, -1);
        perch.render(matrices, vertices.getBuffer(RenderLayer.getEntityCutout(PERCH_TEXTURE)), light, overlay);
        matrices.pop();
    }

    private static void renderBug(SinglePartEntityModel<?> bug, Identifier texture, float height, float size,
                                  MatrixStack matrices, VertexConsumerProvider vertices, int light, int overlay) {
        matrices.translate(0, height / 16, 0);
        matrices.scale(size, -size, -size);
        matrices.translate(0, -1.48, 0);
        bug.render(matrices, vertices.getBuffer(bug.getLayer(texture)), light, overlay, 1, 1, 1, 1);
    }

    private static ModelPart createPerches() {
        ModelData model = new ModelData();
        ModelPartData root = model.getRoot();
        root.addChild("leaf", ModelPartBuilder.create()
                .uv(24, 0).cuboid(-0.35f, -2.1f, 0.9f, 0.7f, 2.1f, 0.7f)
                .uv(0, 0).cuboid(-3.0f, -2.28f, -2.3f, 6, 0.34f, 4.4f)
                .uv(16, 0).cuboid(-2.1f, -2.28f, -3.2f, 4.2f, 0.34f, 0.9f)
                .uv(16, 2).cuboid(-0.95f, -2.28f, -4, 1.9f, 0.34f, 0.8f)
                .uv(16, 4).cuboid(-2.25f, -2.28f, 2.1f, 4.5f, 0.34f, 0.85f)
                .uv(0, 6).cuboid(-0.17f, -2.38f, -3.8f, 0.34f, 0.12f, 6.5f), ModelTransform.NONE);

        ModelPartData stem = root.addChild("stem", ModelPartBuilder.create()
                .uv(24, 0).cuboid(-0.32f, -BLOOM_HEIGHT, -0.32f, 0.64f, BLOOM_HEIGHT, 0.64f), ModelTransform.NONE);
        for (int side = -1; side <= 1; side += 2) {
            stem.addChild("leaf_" + side, ModelPartBuilder.create()
                            .uv(16, 4).cuboid(-0.7f, -0.18f, 0, 1.4f, 0.25f, 2.6f),
                    ModelTransform.of(0, -1.4f - side * 0.35f, 0, 0.37f, side * 1.25f, 0));
        }

        root.addChild("bloom", ModelPartBuilder.create()
                .uv(16, 12).cuboid(-1.12f, -0.6f, -1.12f, 2.24f, 0.9f, 2.24f)
                .uv(16, 18).cuboid(-0.78f, -0.85f, -0.78f, 1.56f, 0.25f, 1.56f), ModelTransform.NONE);
        ModelPartData petals = root.addChild("petals", ModelPartBuilder.create(), ModelTransform.NONE);
        for (int i = 0; i < 8; i++) {
            petals.addChild("petal_" + i, ModelPartBuilder.create()
                            .uv(0, i % 2 == 0 ? 15 : 22).cuboid(-0.76f, -0.16f, 0.66f, 1.52f, 0.38f, 2.65f),
                    ModelTransform.of(0, 0, 0, -0.19f, i * MathHelper.PI / 4, 0));
        }
        return TexturedModelData.of(model, 32, 32).createModel();
    }
}
