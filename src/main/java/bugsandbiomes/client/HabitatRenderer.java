package bugsandbiomes.client;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.habitat.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class HabitatRenderer implements BlockEntityRenderer<HabitatPart> {
    public HabitatRenderer(BlockEntityRendererProvider.Context context) {}
    @Override public AABB getRenderBoundingBox(HabitatPart part) { return new AABB(part.getBlockPos()).inflate(6); }
    @Override public void render(HabitatPart part,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        if (part.kind==null || !part.getBlockPos().equals(part.root)) return;
        pose.pushPose();
        pose.translate(.5,0,.5);
        pose.mulPose(Axis.YP.rotationDegrees(-90*part.rotation.ordinal()));
        pose.translate(-part.local.getX()-.5,-part.local.getY(),-part.local.getZ()-.5);
        model(part.kind,pose,buffers,light,false);
        pose.popPose();
    }

    private static void block(BlockState state,PoseStack pose,MultiBufferSource buffers,int light) {
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state,pose,buffers,light,OverlayTexture.NO_OVERLAY);
    }
    private static void model(Habitat kind,PoseStack pose,MultiBufferSource buffers,int light,boolean preview) {
        for (var piece:HabitatModel.of(kind).pieces) {
            var bounds=piece.box();
            pose.pushPose();
            pose.translate(bounds.minX,bounds.minY,bounds.minZ);
            pose.scale((float)bounds.getXsize(),(float)bounds.getYsize(),(float)bounds.getZsize());
            boolean glow=kind==Habitat.SHEET && (preview || Habitat.night(Minecraft.getInstance().level.getDayTime())) && (piece.material()==Blocks.PURPUR_BLOCK || piece.material()==Blocks.PURPLE_STAINED_GLASS);
            block(piece.material().defaultBlockState(),pose,buffers,glow ? LightTexture.FULL_BRIGHT : light);
            pose.popPose();
        }
        if (preview && kind==Habitat.POND) {
            pose.pushPose();
            pose.translate(1,0,1);
            pose.scale(3,.91f,3);
            block(Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState(),pose,buffers,light);
            pose.popPose();
        }
    }

    public static void preview(GuiGraphics graphics, Habitat kind, int layer, int angle, int x, int y) {
        graphics.flush();
        PoseStack pose=graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 130);
        float diagonal = (float) Math.hypot(kind.width, kind.depth);
        float size = Math.min(122f / diagonal, 73f / (kind.height + .4f * diagonal));
        pose.scale(size,-size,size);
        pose.mulPose(Axis.XP.rotationDegrees(layer>=0?32:21));
        pose.mulPose(Axis.YP.rotationDegrees(20+angle*90));
        pose.translate(-kind.width*.5,-kind.height*.5,-kind.depth*.5);
        if (layer==-2) model(kind,pose,graphics.bufferSource(),LightTexture.FULL_BRIGHT,true);
        else for (var cell:kind.cells) {
            if (cell.code()=='.' || layer>=0 && cell.local().getY()!=layer) continue;
            pose.pushPose();
            var pos=cell.local();
            pose.translate(pos.getX(),layer<0?pos.getY():(kind.height-1)*.5,pos.getZ());
            var block=kind.block(cell.code());
            BlockState state=block.defaultBlockState();
            if (block==Blocks.WATER) state=Blocks.BLUE_STAINED_GLASS.defaultBlockState();
            if (block==Blocks.LILY_PAD) state=Blocks.MOSS_CARPET.defaultBlockState();
            block(state,pose,graphics.bufferSource(),LightTexture.FULL_BRIGHT);
            if (cell.code()=='*') LevelRenderer.renderLineBox(pose,graphics.bufferSource().getBuffer(RenderType.lines()),
                    new AABB(0,0,0,1,1,1).inflate(.02),1,.52f,.08f,1);
            pose.popPose();
        }
        pose.popPose();
        graphics.flush();
    }

    private record Blueprint(Habitat kind, BlockPos root, Rotation rotation, long until, Object dimension) {}
    private static Blueprint blueprint;
    public static void pin(Habitat kind,BlockPos root,Rotation rotation,boolean errors) {
        var level=Minecraft.getInstance().level;
        blueprint=new Blueprint(kind,root,rotation,level.getGameTime()+(errors?160:6000),level.dimension());
    }
    public static boolean pinned() { return blueprint!=null; }
    public static void clear() { blueprint=null; }

    public static void outlines(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || blueprint==null) return;
        var level=Minecraft.getInstance().level;
        var plan=blueprint;
        if (level==null || level.dimension()!=plan.dimension || level.getGameTime()>plan.until
                || level.getBlockState(plan.root).is(BugsAndBiomes.HABITAT.get())) { clear(); return; }
        var eye=event.getCamera().getPosition();
        if (!plan.root.closerToCenterThan(eye,48)) return;
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        var pose=event.getPoseStack();
        pose.pushPose();
        pose.translate(-eye.x,-eye.y,-eye.z);
        var lines=buffers.getBuffer(RenderType.lines());
        for (var cell:plan.kind.cells) {
            var pos=plan.kind.world(plan.root,plan.rotation,cell);
            var state=level.getBlockState(pos);
            boolean ok=plan.kind.matches(cell,state);
            if (cell.code()=='.' && ok) continue;
            int color=cell.code()=='*'?0xffb035:ok?0x67dc60:state.isAir()?0x6ed8ff:0xff5544;
            LevelRenderer.renderLineBox(pose,lines,new AABB(pos).inflate(.005),
                    (color>>16)/255f,((color>>8)&255)/255f,(color&255)/255f,.86f);
        }
        pose.popPose();
        buffers.endBatch(RenderType.lines());
    }
}
