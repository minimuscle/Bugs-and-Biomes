package bugsandbiomes.client;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.SpeciesProfile;
import bugsandbiomes.entity.ButterflyEntity;
import bugsandbiomes.entity.BeetleEntity;
import com.google.gson.Gson;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/** Articulated cuboids authored in tools/wildlife/models.mjs, in model pixels. */
public final class WildModel<T extends Mob> extends HierarchicalModel<T> {
    private record Joint(float[] pivot, float[][] boxes, float sweep) {}
    private final ModelPart root;
    private final java.util.List<ModelPart> left = new java.util.ArrayList<>();
    private final java.util.List<ModelPart> right = new java.util.ArrayList<>();

    public WildModel(ModelPart root) {
        super(RenderType::entityCutout);
        this.root = root;
        if (root.hasChild("flight1")) {
            root.getChild("flight1").visible = root.getChild("flight-1").visible = false;
        }
        for (int side : new int[]{-1,1}) {
            for (int i=0; root.hasChild("leg"+side+"_"+i); i++) {
                ModelPart leg = root.getChild("leg"+side+"_"+i);
                (side < 0 ? left : right).add(leg);
            }
        }
    }

    public static ResourceLocation texture(SpeciesProfile species) {
        return BugsAndBiomes.id("textures/entity/" + species.id() + ".png");
    }

    public static ModelLayerLocation layer(SpeciesProfile species) {
        return new ModelLayerLocation(BugsAndBiomes.id(species.id()), "main");
    }

    private static CubeListBuilder cube(CubeListBuilder builder, float[] box, float x, float y, float z) {
        int colour = (int)box[0];
        return builder.texOffs((colour % 4)*32, (colour / 4)*32)
                .addBox(x-box[4]/2, y-box[5]/2, z-box[6]/2, box[4], box[5], box[6]);
    }

    public static LayerDefinition geometry(SpeciesProfile species) {
        var mesh = new MeshDefinition();
        String resource = "/wildlife/" + species.id() + ".json";
        try (var reader = new InputStreamReader(Objects.requireNonNull(
                WildModel.class.getResourceAsStream(resource), resource), StandardCharsets.UTF_8)) {
            var type = new com.google.gson.reflect.TypeToken<java.util.Map<String,Joint>>() {};
            var joints = new Gson().fromJson(reader, type);
            joints.forEach((name, joint) -> {
                var pivot = joint.pivot();
                var builder = CubeListBuilder.create();
                for (var box : joint.boxes()) {
                    if (box[7]==0 && box[8]==0) cube(builder, box, box[1], box[2], box[3]);
                }
                var part = mesh.getRoot().addOrReplaceChild(name,builder,
                        PartPose.offsetAndRotation(pivot[0],24-pivot[1],pivot[2],0,joint.sweep(),0));
                int index=0;
                for (var box : joint.boxes()) {
                    if (box[7]!=0 || box[8]!=0) {
                        part.addOrReplaceChild("bone"+index++, cube(CubeListBuilder.create(),box,0,0,0),
                                PartPose.offsetAndRotation(box[1],box[2],box[3],box[7],box[8],0));
                    }
                }
            });
        } catch (java.io.IOException error) {
            throw new IllegalStateException(resource,error);
        }
        return LayerDefinition.create(mesh,128,128);
    }

    @Override public ModelPart root() { return root; }

    @Override public void setupAnim(T entity, float walk, float amount, float age, float yaw, float pitch) {
        float wing = entity instanceof ButterflyEntity flyer ? flyer.getWingPhase(age - entity.tickCount) : 0;
        float idle = entity == null ? 0 : Mth.sin(age*.11f+entity.getId());
        float opening = entity instanceof BeetleEntity beetle ? beetle.getShellOpening(age-entity.tickCount) : 0;
        float flap = entity instanceof BeetleEntity ? Mth.sin(age*2.1f) : Mth.sin(wing);
        pose(flap,walk*2.5f,Math.min(1,amount*3)*(1-opening),idle,opening);
    }

    void pose(float flap, float walk, float amount, float idle, float opening) {
        if (root.hasChild("flight1")) {
            openShell(1, opening, flap);
            openShell(-1, opening, flap);
        }
        if (root.hasChild("wing1")) {
            float spread = .43f+.46f*flap;
            root.getChild("wing1").zRot = -spread;
            root.getChild("wing-1").zRot = spread;
        }
        if (root.hasChild("head")) root.getChild("head").yRot = idle*.115f;
        if (root.hasChild("tail")) root.getChild("tail").zRot = idle*.13f;
        if (root.hasChild("fan")) root.getChild("fan").zRot = idle*.22f;
        if (root.hasChild("arm1")) {
            root.getChild("arm1").yRot = idle*.12f;
            root.getChild("arm-1").yRot = -idle*.12f;
        }
        for (int i=0;i<left.size();i++) {
            float phase = walk + (left.size()>4 ? i*.84f : i*Mth.PI);
            float swing = Mth.sin(phase)*amount*.18f;
            float lift = Mth.cos(phase)*amount*.15f;
            left.get(i).yRot = right.get(i).yRot = swing;
            left.get(i).zRot = Math.max(0,lift);
            right.get(i).zRot = Math.min(0,lift);
        }
    }

    private void openShell(int side, float opening, float flap) {
        var shell = root.getChild("shell"+side);
        shell.xRot = .48f*opening;
        shell.yRot = side*.69f*opening;
        var wing = root.getChild("flight"+side);
        float extension = Mth.clamp((opening-.35f)/.65f,0,1);
        wing.visible = extension > 0;
        wing.yRot = side*1.31f*extension;
        wing.xRot = (.19f+.37f*flap)*extension;
    }

    static final class Renderer<T extends Mob> extends MobRenderer<T,WildModel<T>> {
        private final SpeciesProfile species;
        Renderer(EntityRendererProvider.Context context, SpeciesProfile species) {
            super(context,new WildModel<>(context.bakeLayer(layer(species))),species.size() * .23f);
            this.species = species;
        }
        @Override protected void scale(T entity, PoseStack pose, float delta) {
            pose.scale(species.size(),species.size(),species.size());
        }
        @Override protected int getBlockLightLevel(T entity, net.minecraft.core.BlockPos pos) {
            int light = super.getBlockLightLevel(entity,pos);
            if (!species.motion().equals("glow") && !species.id().equals("common_glow_worm")) return light;
            int pulse = Math.round(10 + 5 * Mth.sin((entity.tickCount + entity.getId()) * .14f));
            return Math.max(light,pulse);
        }
        @Override public ResourceLocation getTextureLocation(T entity) { return texture(species); }
    }
}
