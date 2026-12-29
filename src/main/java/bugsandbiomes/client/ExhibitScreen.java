package bugsandbiomes.client;

import bugsandbiomes.*;
import bugsandbiomes.exhibit.ExhibitInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

public final class ExhibitScreen extends Screen {
    private final CompoundTag data;
    private final boolean plaque;
    private final List<String> species;
    private int page;
    private EditBox name;
    private static final int ROWS=6;
    private static final int GOLD=0xffffdf93, GREEN=0xffb2dc99;
    private record Boundary(java.lang.ref.WeakReference<Object> level,long until,List<BlockPos> cells,BlockPos gap) {}
    private static Boundary boundary;

    public static void receive(CompoundTag data) {
        Minecraft.getInstance().setScreen(new ExhibitScreen(data));
    }

    private ExhibitScreen(CompoundTag data) {
        super(Component.literal(data.contains("name") ? data.getString("name") : "Habitat Core"));
        this.data=data;
        plaque=data.getBoolean("plaque");
        species=data.getCompound("counts").getAllKeys().stream().sorted().toList();
    }

    private void button(int x,int y,int width,String label,Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label),button->action.run()).bounds(x,y,width,18).build());
    }

    @Override protected void init() {
        int x=width/2-124,y=height/2-110;
        if (!plaque) {
            name=new EditBox(font,x+12,y+10,167,16,Component.literal("Exhibit name"));
            name.setMaxLength(32);
            name.setValue(data.getString("name"));
            name.setHint(Component.literal("Living Exhibit"));
            addRenderableWidget(name);
            if (data.contains("name")) button(x+183,y+9,54,"Save",this::submit);
            button(x+11,y+190,111,data.contains("name")?"Rescan area":"Register habitat",this::submit);
            if (data.contains("name") || data.contains("problem"))
                button(x+126,y+190,111,data.contains("name") ? "Show boundary" : "Show problem",this::highlight);
            else button(x+126,y+190,111,"Cancel",this::onClose);
        } else button(x+64,y+190,120,"Done",this::onClose);
        if (species.size()>ROWS) {
            button(x+186,y+67,24,"<",()->page=Math.max(0,page-1));
            button(x+212,y+67,24,">",()->page=Math.min((species.size()-1)/ROWS,page+1));
        }
    }

    private void submit() {
        PacketDistributor.sendToServer(new ExhibitInfo.Action(BlockPos.of(data.getLong("pos")),name.getValue()));
    }
    private void highlight() {
        var cells=new HashSet<BlockPos>();
        for (long packed : data.getLongArray("cells")) cells.add(BlockPos.of(packed));
        var edges=cells.stream().filter(pos-> {
            for (var direction:Direction.values()) if (!cells.contains(pos.relative(direction))) return true;
            return false;
        }).toList();
        BlockPos gap=data.contains("problem") ? BlockPos.of(data.getLong("problem")) : null;
        boundary=new Boundary(new java.lang.ref.WeakReference<>(minecraft.level),minecraft.level.getGameTime()+300,edges,gap);
        onClose();
    }
    public static void outlines(RenderLevelStageEvent event) {
        if (boundary==null || event.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        var game=Minecraft.getInstance();
        if (game.level==null || game.level!=boundary.level.get() || game.level.getGameTime()>boundary.until) {
            boundary=null;
            return;
        }
        var buffers=game.renderBuffers().bufferSource();
        var pose=event.getPoseStack();
        var eye=event.getCamera().getPosition();
        pose.pushPose();
        pose.translate(-eye.x,-eye.y,-eye.z);
        var lines=buffers.getBuffer(RenderType.lines());
        for (var cell:boundary.cells) if (cell.closerToCenterThan(eye,32))
            LevelRenderer.renderLineBox(pose,lines,new AABB(cell).deflate(.012),.28f,.95f,.74f,.45f);
        if (boundary.gap!=null) LevelRenderer.renderLineBox(pose,lines,new AABB(boundary.gap).inflate(.04),1,.18f,.08f,1);
        pose.popPose();
        buffers.endBatch(RenderType.lines());
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void render(GuiGraphics graphics,int mouseX,int mouseY,float delta) {
        renderBackground(graphics,mouseX,mouseY,delta);
        int x=width/2-124,y=height/2-110;
        graphics.fill(x,y,x+248,y+220,0xffad7941);
        graphics.fill(x+2,y+2,x+246,y+218,0xff182f2d);
        if (plaque) graphics.drawCenteredString(font,title,x+124,y+13,GOLD);
        boolean problem=data.contains("problem");
        graphics.drawCenteredString(font,data.getString("status"),x+124,y+32,problem?0xffff997c:GREEN);
        int count=data.getInt("count"),capacity=data.getInt("capacity");
        if (capacity>0) {
            graphics.drawString(font,"Residents  "+count+" / "+capacity,x+12,y+46,count>=capacity?GOLD:-1);
            String volume=data.getInt("volume")+" blocks";
            graphics.drawString(font,volume,x+236-font.width(volume),y+46,-1);
            graphics.fill(x+12,y+58,x+236,y+62,0xff081919);
            graphics.fill(x+12,y+58,x+12+Math.min(224,224*count/capacity),y+62,count>=capacity?GOLD:GREEN);
            graphics.drawString(font,species.size()+" species"+(species.size()>ROWS?"   Page "+(page+1):""),x+12,y+72,GOLD);
        }
        if (species.isEmpty()) {
            graphics.drawCenteredString(font,capacity==0?"Seal the walls, floor and roof.":"No residents yet",x+124,y+99,-1);
            graphics.drawCenteredString(font,capacity==0?"Doors and gates are allowed.":"Release a captured bug inside.",x+124,y+114,GREEN);
        }
        for (int i=0;i<ROWS && i+page*ROWS<species.size();i++) {
            String id=species.get(i+page*ROWS);
            int top=y+86+i*15;
            if (i%2==0) graphics.fill(x+10,top,x+238,top+15,0xff22403a);
            graphics.drawString(font,font.plainSubstrByWidth(Component.translatable("item.bugsandbiomes."+id).getString(),186),x+14,top+3,-1);
            graphics.drawString(font,"× "+data.getCompound("counts").getInt(id),x+207,top+3,GOLD);
        }
        if (problem) graphics.drawCenteredString(font,"Check "+BlockPos.of(data.getLong("problem")).toShortString(),x+124,y+177,0xffff997c);
        else if (plaque) graphics.drawCenteredString(font,"Hover over a species for research",x+124,y+177,GREEN);
        else graphics.drawCenteredString(font,"1 bug per 8 blocks  ·  Max 128",x+124,y+177,GREEN);
        for (var widget:renderables) widget.render(graphics,mouseX,mouseY,delta);
        if (plaque && mouseX>=x+10 && mouseX<x+238 && mouseY>=y+86 && mouseY<y+176) {
            int index=page*ROWS+(mouseY-y-86)/15;
            if (index>=species.size()) return;
            var bug=SpeciesProfile.ALL.get(species.get(index));
            int mask=data.getCompound("research").getInt(bug.id());
            List<Component> lines=new ArrayList<>();
            lines.add(Component.translatable("item.bugsandbiomes."+bug.id()));
            lines.add(bug.rarityTooltip());
            if ((mask&Research.OBSERVED)!=0)
                lines.add(Component.literal(bug.flies() ? "Flight" : bug.aquatic() ? "Water" : "Ground"));
            for (int field=0;field<4;field++) {
                if ((mask & 1<<field)!=0) lines.add(Component.literal(bug.field(field,false)));
                if ((mask & 256<<field)!=0) lines.add(Component.literal(bug.field(field,true)));
            }
            if (mask==0) lines.add(Component.literal("No findings yet"));
            graphics.renderComponentTooltip(font,lines,mouseX,mouseY);
        }
    }
}
