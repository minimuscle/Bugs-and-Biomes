package bugsandbiomes.client;

import bugsandbiomes.block.ExaminationBlock;
import bugsandbiomes.block.ExaminationTable;
import bugsandbiomes.item.BugItem;
import bugsandbiomes.item.ResearchTool;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;

public final class ExaminationRenderer implements BlockEntityRenderer<ExaminationTable> {
    private final DomeDisplay models;
    private final ItemRenderer items;
    private final BlockRenderDispatcher blocks;

    public ExaminationRenderer(BlockEntityRendererProvider.Context context) {
        models = new DomeDisplay(context::bakeLayer);
        items = context.getItemRenderer();
        blocks = context.getBlockRenderDispatcher();
    }

    @Override public AABB getRenderBoundingBox(ExaminationTable table) {
        return new AABB(table.getBlockPos()).inflate(1, .8, 1);
    }

    @Override public void render(ExaminationTable table, float delta, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay) {
        var state = table.getBlockState();
        if (state.getValue(ExaminationBlock.PART) != ChestType.LEFT) return;
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-state.getValue(ExaminationBlock.FACING).toYRot()));
        pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
        pose.translate(-8, 0, -8);

        if (bugsandbiomes.Dissection.original(table.getItem(ExaminationTable.INPUT)).getItem() instanceof BugItem bug) {
            pose.pushPose();
            pose.translate(16, 16.25, 8.5);
            pose.scale(.63f, -.63f, -.63f);
            pose.translate(0, -24, 0);
            pose.scale(16, 16, 16);
            models.examine(bug, pose, buffers, light, overlay);
            pose.popPose();
        }
        if (table.dissection) {
            for (int slot = 0; slot < 4; slot++)
                flatTool(table, slot, 2 + 2.1 * slot, 8, 4, 45, pose, buffers, light, overlay);
            pose.popPose();
            return;
        }
        flatTool(table, 0, 8.2, 4.4, 5, 0, pose, buffers, light, overlay);
        flatTool(table, 1, 26.7, 12.4, 6, -24, pose, buffers, light, overlay);
        flatTool(table, 2, 26.7, 7.7, 6, -45, pose, buffers, light, overlay);
        if (table.getItem(3).getItem() instanceof ResearchTool scope) {
            var metal = switch (scope.material) {
                case COPPER -> Blocks.COPPER_BLOCK;
                case IRON -> Blocks.IRON_BLOCK;
                case GOLD -> Blocks.GOLD_BLOCK;
                case DIAMOND -> Blocks.DIAMOND_BLOCK;
                case NETHERITE -> Blocks.NETHERITE_BLOCK;
            };
            pose.pushPose();
            pose.translate(.97, 21.97, 2.27);
            pose.scale(3.86f, 1.46f, 3.46f);
            blocks.renderSingleBlock(metal.defaultBlockState(), pose, buffers, light, overlay);
            pose.popPose();
        }
        pose.popPose();
    }

    private void flatTool(ExaminationTable table, int slot, double x, double z, float size, float angle,
                          PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var stack = table.getItem(slot);
        if (stack.isEmpty()) return;
        pose.pushPose();
        pose.translate(x, 16.25, z);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        pose.scale(size, size, size);
        items.renderStatic(stack, ItemDisplayContext.NONE, light, overlay, pose, buffers, table.getLevel(), slot);
        pose.popPose();
    }
}
