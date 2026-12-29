package bugsandbiomes.habitat;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import java.util.*;
import static net.minecraft.world.level.block.Blocks.*;

/** Shared geometry in block units for guide previews, world rendering and part collisions. */
public final class HabitatModel {
    public record Piece(Block material, AABB box, boolean solid) {}
    private static final Map<Habitat, HabitatModel> CACHE = new EnumMap<>(Habitat.class);
    public static synchronized HabitatModel of(Habitat habitat) {
        return CACHE.computeIfAbsent(habitat, HabitatModel::new);
    }
    public final List<Piece> pieces = new ArrayList<>();
    private final Map<BlockPos, VoxelShape[]> shapes = new HashMap<>();
    private static final Block WOOD = SPRUCE_PLANKS, DARK = DARK_OAK_PLANKS, PIN = COPPER_BLOCK;

    private void box(Block block, double x,double y,double z,double w,double h,double d) {
        pieces.add(new Piece(block, new AABB(x,y,z,x+w,y+h,z+d), true));
    }
    private void detail(Block block, double x,double y,double z,double w,double h,double d) {
        pieces.add(new Piece(block, new AABB(x,y,z,x+w,y+h,z+d), false));
    }
    public VoxelShape shape(BlockPos cell, Rotation rotation) {
        var local = shapes.get(cell);
        return local == null ? Shapes.empty() : local[rotation.ordinal()];
    }

    private HabitatModel(Habitat habitat) {
        switch (habitat) {
            case SHEET -> sheet();
            case FEEDER -> feeder();
            case DEADWOOD -> logs();
            case HOTEL -> hotel();
            case BAIT -> bait();
            case POND -> pond();
            case GARDEN -> garden();
        }
        for (var cell : habitat.cells) {
            var bounds = new AABB(cell.local());
            var result = new VoxelShape[]{Shapes.empty(), Shapes.empty(), Shapes.empty(), Shapes.empty()};
            for (var piece : pieces) {
                if (!piece.solid || !piece.box.intersects(bounds)) continue;
                var clipped = piece.box.intersect(bounds).move(-bounds.minX,-bounds.minY,-bounds.minZ);
                for (int i=0;i<4;i++) {
                    result[i] = Shapes.or(result[i], Shapes.create(clipped));
                    clipped = new AABB(1-clipped.maxZ,clipped.minY,clipped.minX,1-clipped.minZ,clipped.maxY,clipped.maxX);
                }
            }
            if (!result[0].isEmpty()) shapes.put(cell.local(),result);
        }
    }

    private void sheet() {
        for (double x : new double[]{.4,4.3}) {
            box(WOOD,x,0,.35,.3,3.38,.32);
            box(DARK,x-.16,0,.1,.62,.22,1.72);
            box(PIN,x-.04,3,.31,.38,.34,.4);
            box(PIN,x-.04,.13,1.58,.38,.15,.2);
            for (int j=0;j<4;j++) box(WOOD,x,.2+j*.19,1.28-j*.21,.3,.23,.32);
            for (double y : new double[]{.5,2.37}) box(OAK_PLANKS,x,.01+y,.46,.4,.08,.09);
        }
        box(DARK,.15,3.1,.25,4.7,.26,.5);
        box(WHITE_WOOL,.79,.43,.48,3.42,2.07,.065);
        for (double x : new double[]{.78,4.16}) {
            box(QUARTZ_BLOCK,x,.42,.46,.064,2.09,.115);
            for (double y : new double[]{.48,2.34}) box(PIN,x-.026,y,.54,.115,.12,.056);
        }
        for (double x : new double[]{1.44,3.46}) {
            box(BLACKSTONE,x,2.8,.61,.09,.35,.09);
            box(PIN,x-.06,2.58,.53,.21,.28,.27);
        }
        box(PURPLE_STAINED_GLASS,1.56,2.6,.55,1.85,.24,.24);
        box(PURPUR_BLOCK,1.56,2.65,.6,1.85,.135,.2);
    }

    private void posts(double height) {
        for (double x : new double[]{.2,2.55}) for(double z : new double[]{.2,2.55}) {
            box(WOOD,x,0,z,.25,height,.25);
            for(double y : new double[]{.19,height-.22}) box(PIN,x-.025,y,z-.025,.3,.125,.3);
        }
    }
    private void feeder() {
        posts(2.33);
        for (int i=0;i<4;i++) box(i==0?DARK:CUT_COPPER,i*.26,2.3+i*.155,i*.26,3-.52*i,.16,3-.52*i);
        box(DARK,1.32,0,1.32,.36,.87,.36);
        box(WOOD,.43,.84,.92,2.14,.17,1.16);
        for(double x : new double[]{.67,2.33}) {
            box(GOLD_BLOCK,x-.15,1.01,1.55,.3,.095,.33);
            box(BLACKSTONE,x-.03,1.85,1.08,.06,.47,.06);
            box(WOOD,x-.22,1.57,.89,.44,.25,.44);
            box(AZALEA_LEAVES,x-.265,1.76,.85,.53,.2,.53);
            for(int i=0;i<4;i++) detail(i%2==0?PINK_WOOL:YELLOW_WOOL,x-.25+.13*i,1.82+.13*(i%2),1.33,.115,.11,.1);
        }
        for(int i=0;i<3;i++) {
            box(LIME_WOOL,1.1+.28*i,1.01,1.37,.23,.07,.45);
            box(i==2?YELLOW_WOOL:RED_WOOL,1.1+.28*i,1.08,1.4,.23,.14,.39);
        }
    }

    private void logs() {
        box(MOSS_BLOCK,0,0,0,3,.22,3);
        for (int i=0;i<5;i++) {
            double x = i<3 ? .06+i*.98 : .54+(i-3)*.99;
            double y = i<3 ? .22 : 1.06;
            double depth = 2.42+.18*(i%3);
            box(DARK,x,y,.1,.9,.15,depth);
            box(WOOD,x+.04,y+.7,.09,.83,.16,depth);
            for(double side : new double[]{x,x+.73}) box(SPRUCE_LOG,side,y+.14,.14,.17,.57,depth-.05);
            box(BLACK_WOOL,x+.15,y+.15,depth-.45,.59,.55,.08);
            for (int j=0;j<3;j++) detail(j==1?MOSS_BLOCK:OAK_PLANKS,x+.08+j*.22,y+.82,.44+j*.55,.18,.09,.7);
            detail(BROWN_MUSHROOM_BLOCK,x+.02,y+.35,depth+.05,.32,.08,.21);
        }
    }
    private void hotel() {
        box(BRICKS,.08,0,.15,2.84,.46,.88);
        box(DARK,.09,.44,.15,2.82,3.18,.19);
        for(int i=0;i<4;i++) {
            box(WOOD,.06+i*.9,.4,.29,.18,3.15,.84);
            box(WOOD,.06,.4+i,.29,2.88,.15,.85);
        }
        for(int i=0;i<9;i++) {
            double x=.24+i%3*.9, y=.55+i/3;
            Block material = switch(i) {
                case 1,6 -> BAMBOO_BLOCK;
                case 2,4 -> TERRACOTTA;
                case 3 -> HAY_BLOCK;
                case 0,7 -> OAK_PLANKS;
                default -> DARK;
            };
            box(material,x,y,.33,.72,.85,.65);
            for(int j=0;j<9;j++) {
                if(material==DARK) {
                    detail(SPRUCE_PLANKS,x,y+.09*j,.98,.71,.055,.06+(j%2)*.07);
                } else if(material!=HAY_BLOCK) {
                    detail(BLACKSTONE,x+.05+j%3*.235,y+.08+j/3*.26,.98,.128,.14,.035);
                }
            }
        }
        for(int i=0;i<6;i++) box(DARK,i*.24,3.54+i*.19,.04,3-i*.48,.2,1.21);
        for(double x : new double[]{.06,2.76}) box(PIN,x,.42,1.12,.18,.18,.08);
    }
    private void bait() {
        posts(2.03);
        box(COBBLESTONE,.06,0,.06,2.88,.28,2.88);
        for(int i=0;i<6;i++) box(WOOD,i*.5,2,0,.48,.18,3);
        for(int i=0;i<4;i++) box(MOSS_BLOCK,.12+i*.7,2.18,.3+i%2*1.2,.5,.08,.81);
        box(BLACKSTONE,1.45,1.37,1.45,.1,.63,.1);
        for(double y : new double[]{.6,1.35}) box(BLACKSTONE,1.09,y,1.09,.82,.075,.82);
        for(int i=0;i<4;i++) for(double x : new double[]{1.1,1.84}) {
            box(DEEPSLATE,x,.67,1.1+i*.245,.055,.7,.055);
            box(DEEPSLATE,1.1+i*.245,.67,x,.055,.7,.055);
        }
        box(RED_TERRACOTTA,1.3,.68,1.32,.4,.34,.36);
    }
    private void pond() {
        for(int x=0;x<5;x++) for(int z=0;z<5;z++) {
            if(x>0 && x<4 && z>0 && z<4) continue;
            boolean corner = x%4==0 && z%4==0;
            box(corner ? OAK_LOG : (x+z)%3==0?MOSSY_COBBLESTONE:STONE,x,0,z,1,corner?1.18:.95,1);
            if(corner) box(PIN,x,.89,z,1,.13,1);
        }
        for(int i=0;i<10;i++) {
            double x=.55+i%5*.17,z=.35+i/5*.3,h=.58+(i%3)*.14;
            detail(GREEN_WOOL,x,.95,z,.068,h,.068);
            detail(BROWN_WOOL,x-.02,.95+h,z-.02,.108,.18,.108);
        }
        for(double x : new double[]{1.55,2.55,3.35}) {
            double z=x==2.55?2.5:x==1.55?3.3:1.4;
            detail(MOSS_BLOCK,x-.32,.982,z-.32,.64,.038,.64);
            detail(PINK_WOOL,x-.13,1.02,z-.13,.26,.095,.26);
            detail(YELLOW_WOOL,x-.06,1.115,z-.06,.12,.04,.12);
        }
    }
    private void garden() {
        box(ROOTED_DIRT,.1,0,.1,4.8,.76,2.8);
        for(double x : new double[]{0,4.65}) for(double z : new double[]{0,2.65}) {
            box(OAK_LOG,x,0,z,.35,.94,.35);
            box(PIN,x,.88,z,.35,.12,.35);
        }
        for(double z : new double[]{0,2.8}) box(WOOD,.35,0,z,4.3,.86,.2);
        for(double x : new double[]{0,4.8}) box(WOOD,x,0,.35,.2,.86,2.3);
        for(int i=0;i<5;i++) {
            double x=.44+i;
            box(SPRUCE_LOG,x,.76,.65,.15,1.45,.15);
            box(i%2==0?OAK_LEAVES:AZALEA_LEAVES,x-.42,1.65,.05,.96,.75+i%2*.45,1.02);
            detail(FERN,x-.38,.76,1.3,.87,1.02,.94);
            detail(LARGE_FERN,x-.4,.76,1.85,.65,.59,.64);
        }
    }
}
