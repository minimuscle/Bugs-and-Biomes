package bugsandbiomes.client;

import bugsandbiomes.BugsAndBiomes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.joml.Vector3f;

public final class BugNetRenderer extends BlockEntityWithoutLevelRenderer {
    static final ModelResourceLocation HANDLE = ModelResourceLocation.standalone(BugsAndBiomes.id("item/bug_net_handle"));
    private static final RenderType THREADS = RenderType.entityCutoutNoCull(
            ResourceLocation.withDefaultNamespace("textures/misc/white.png"));
    private static final int SEGMENTS = 24;
    private static final int ROWS = 10;
    private static final float RADIUS = 4.65f;

    private BugNetRenderer(Minecraft client) {
        super(client.getBlockEntityRenderDispatcher(), client.getEntityModels());
    }

    static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private BugNetRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new BugNetRenderer(Minecraft.getInstance());
                return renderer;
            }
        }, BugsAndBiomes.BUG_NET.get());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                             MultiBufferSource buffers, int light, int overlay) {
        Minecraft client = Minecraft.getInstance();
        client.getItemRenderer().renderModelLists(client.getModelManager().getModel(HANDLE), stack, light, overlay,
                pose, ItemRenderer.getFoilBufferDirect(buffers, Sheets.cutoutBlockSheet(), true, stack.hasFoil()));

        float sway = 0;
        float lift = 0;
        boolean held = context.firstPerson() || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        if (client.player != null && held) {
            float partial = client.getTimer().getGameTimeDeltaPartialTick(true);
            float time = client.player.tickCount + partial;
            sway = 0.18f * Mth.sin(time * 0.12f);
            if (context.firstPerson() && client.player.getMainHandItem().is(stack.getItem())) {
                float swing = client.player.getAttackAnim(partial);
                float side = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND ? -1 : 1;
                sway += side * 1.65f * Mth.sin(Mth.TWO_PI * swing) * Mth.sin(Mth.PI * swing);
                lift = 4.8f * Mth.sin(Mth.PI * swing);
            }
        }

        pose.pushPose();
        pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
        pose.translate(8, 17.05f, 8);
        // Turn the bag around the shaft so the opening leads the downward stroke.
        if (held) pose.mulPose(Axis.YP.rotationDegrees(180));
        Weave weave = new Weave(buffers.getBuffer(THREADS), pose.last(), light, overlay);
        weave.draw(sway, lift);
        pose.popPose();
    }

    private record Weave(VertexConsumer out, PoseStack.Pose pose, int light, int overlay) {
        // Alternate half a stitch each row. Both diagonals meet at the same knot.
        void draw(float sway, float lift) {
            Vector3f[] previous = new Vector3f[SEGMENTS];
            Vector3f[] current = new Vector3f[SEGMENTS];
            for (int row = 0; row <= ROWS; row++) {
                float t = (float) row / ROWS;
                float radius = RADIUS * Mth.cos(t * Mth.HALF_PI);
                for (int i = 0; i < SEGMENTS; i++) {
                    float angle = (i + (row % 2) * 0.5f) * Mth.TWO_PI / SEGMENTS;
                    float fold = 1 + 0.055f * Mth.sin(5 * angle) * Mth.sin(Mth.PI * t);
                    current[i] = new Vector3f(radius * fold * Mth.cos(angle) + sway * t * t,
                            radius * fold * Mth.sin(angle) - (5.6f - lift) * t * t,
                            -6.6f * Mth.sin(t * 1.35f));
                }
                for (int i = 0; i < SEGMENTS; i++) {
                    if (row == 0) {
                        rim(current[i], current[(i + 1) % SEGMENTS], i);
                    } else {
                        int adjacent = (i + SEGMENTS + (row % 2 == 1 ? 1 : -1)) % SEGMENTS;
                        strand(previous[i], current[i], 0.047f, 0xffe8d7b1);
                        if (row < ROWS) strand(previous[adjacent], current[i], 0.047f, 0xffcbb78f);
                    }
                }
                Vector3f[] swap = previous;
                previous = current;
                current = swap;
            }
        }

        // Adjacent segments share the same cross section, leaving no gaps at the bends.
        void rim(Vector3f a, Vector3f b, int segment) {
            Vector3f front = new Vector3f(0, 0, 0.24f);
            Vector3f radial = a.add(b, new Vector3f()).normalize();
            int color = segment % 3 == 0 ? 0xffdec48d : 0xffac693b;
            for (int sign = -1; sign <= 1; sign += 2) {
                float radius = sign * 0.26f;
                Vector3f edgeA = a.mul(1 + radius / RADIUS, new Vector3f());
                Vector3f edgeB = b.mul(1 + radius / RADIUS, new Vector3f());
                ribbon(edgeA, edgeB, front, radial.mul(sign, new Vector3f()), color);
                Vector3f face = new Vector3f(0, 0, sign);
                Vector3f innerA = a.mul(1 - radius / RADIUS, new Vector3f());
                Vector3f innerB = b.mul(1 - radius / RADIUS, new Vector3f());
                vertex(edgeA, front, sign, face, color);
                vertex(edgeB, front, sign, face, color);
                vertex(innerB, front, sign, face, color);
                vertex(innerA, front, sign, face, color);
            }
        }

        // Crossed ribbons keep the twine visible from either side of the hoop.
        void strand(Vector3f a, Vector3f b, float width, int color) {
            Vector3f axis = b.sub(a, new Vector3f()).normalize();
            Vector3f across = Math.abs(axis.z) > 0.95f ? new Vector3f(1, 0, 0) : new Vector3f(0, 0, 1);
            across.cross(axis).normalize(width);
            Vector3f normal = axis.cross(across, new Vector3f()).normalize();
            ribbon(a, b, across, normal, color);
            ribbon(a, b, normal.mul(width), across.normalize().negate(), color);
        }

        void ribbon(Vector3f a, Vector3f b, Vector3f offset, Vector3f normal, int color) {
            vertex(a, offset, -1, normal, color);
            vertex(b, offset, -1, normal, color);
            vertex(b, offset, 1, normal, color);
            vertex(a, offset, 1, normal, color);
        }

        void vertex(Vector3f p, Vector3f offset, int sign, Vector3f normal, int color) {
            out.addVertex(pose, p.x + sign * offset.x, p.y + sign * offset.y, p.z + sign * offset.z)
                    .setColor(color).setUv(0.5f, 0.5f).setOverlay(overlay).setLight(light)
                    .setNormal(pose, normal.x, normal.y, normal.z);
        }
    }
}
