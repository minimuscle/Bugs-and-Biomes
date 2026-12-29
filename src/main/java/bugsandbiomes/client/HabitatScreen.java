package bugsandbiomes.client;

import bugsandbiomes.habitat.Habitat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Rotation;
import java.util.Locale;

public class HabitatScreen extends Screen {
    private final CompoundTag data;
    private final Habitat kind;
    private final long opened;
    private HabitatScreen(CompoundTag data, Habitat kind) {
        super(Component.literal(kind.title));
        this.data=data;
        this.kind=kind;
        opened=Minecraft.getInstance().level.getGameTime();
    }
    static final String[] TIERS={"Common","Uncommon","Rare","Epic","Legendary"};
    static final int[] INK={0xffdddddd,0xff83d47f,0xff7bdaff,0xffef9fff,0xffffbf5d};
    public static void receive(CompoundTag data) {
        Habitat kind=Habitat.valueOf(data.getString("kind"));
        if (data.contains("root")) HabitatRenderer.pin(kind,BlockPos.of(data.getLong("root")),
                Rotation.valueOf(data.getString("rotation")),true);
        else Minecraft.getInstance().setScreen(new HabitatScreen(data,kind));
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void render(GuiGraphics graphics,int mouseX,int mouseY,float delta) {
        renderBackground(graphics,mouseX,mouseY,delta);
        int x=width/2-112,y=height/2-100;
        graphics.fill(x,y,x+224,y+200,0xffad7941);
        graphics.fill(x+2,y+2,x+222,y+198,0xff182f2d);
        graphics.drawCenteredString(font,title,x+112,y+12,0xffffdf93);
        graphics.drawCenteredString(font,data.getString("status"),x+112,y+27,0xffb2dc99);
        graphics.drawString(font,"Biome  "+data.getString("biome"),x+14,y+45,-1);
        graphics.drawString(font,"Radius  32 blocks    "+(data.getBoolean("rain")?"Rain":"Dry"),x+14,y+58,-1);
        graphics.fill(x+12,y+73,x+212,y+74,0xff6c8072);
        graphics.drawString(font,"Nearby species at inspection",x+14,y+81,0xffffdf93);
        int[] counts=data.getIntArray("counts");
        for (int i=0;i<5;i++) {
            graphics.drawString(font,TIERS[i],x+14,y+96+i*12,INK[i]);
            graphics.drawString(font,""+counts[i],x+183,y+96+i*12,INK[i]);
        }
        graphics.fill(x+12,y+159,x+212,y+160,0xff6c8072);
        int seconds=(int)Math.max(0,(data.getInt("remaining")-(minecraft.level.getGameTime()-opened)+19)/20);
        graphics.drawCenteredString(font,seconds>0 ? String.format(Locale.ROOT,"+50%% attraction   %02d:%02d",seconds/60,seconds%60)
                : "Boost with "+kind.booster.getDescription().getString(),x+112,y+167,0xffb2dc99);
        graphics.drawCenteredString(font,"Sneak-use hammer to restore",x+112,y+182,0xffcccccc);
    }
}
