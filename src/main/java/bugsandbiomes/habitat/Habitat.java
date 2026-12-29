package bugsandbiomes.habitat;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.SpeciesProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import java.util.*;

// Rows run back to front; layers run bottom to top. '*' marks the hammer target.
public enum Habitat {
    SHEET("Moth Light Sheet", "Butterflies and moths at night", Items.GLOWSTONE_DUST,
            "FWWWF/.....", "FWWWF/.....", "FC*CF/.....", "SSSSS/....."),
    FEEDER("Butterfly Feeding Station", "Butterflies, bees and flies by day", Items.HONEY_BOTTLE,
            "F.F/P*P/F.F", "F.F/r.y/F.F", "SSS/SSS/SSS"),
    DEADWOOD("Deadwood Habitat", "Beetles and decomposers", Items.BROWN_MUSHROOM,
            "MMM/LLL/LLL", ".../.*./..."),
    HOTEL("Insect Hotel", "Bees, ants, spiders and ladybugs", Items.HONEYCOMB,
            "BBB/...", "LLL/...", "H*H/...", "AAA/...", "sss/..."),
    BAIT("Predator Bait Station", "Spiders, mantises and other predators", Items.ROTTEN_FLESH,
            "KKK/KKK/KKK", "F.F/.*./F.F", "TTT/TTT/TTT"),
    POND("Dragonfly Pond", "Dragonflies and aquatic bugs", Items.SEAGRASS,
            "ODODO/O~~~O/D~~~D/O~~~O/OO*OO", ".c.../...../..p../...../....."),
    GARDEN("Foliage Garden", "Stick insects, mantises and hoppers", Items.BONE_MEAL,
            "LLLLL/LD*DL/LLLLL", ".EEE./.f.f./.....", ".E.E./...../.....");

    public final String title, audience;
    public final Item booster;
    public final int width, depth, height;
    public final BlockPos anchor;
    public final List<Cell> cells;
    public record Cell(BlockPos local, char code) {}

    Habitat(String title, String audience, Item booster, String... layers) {
        this.title = title;
        this.audience = audience;
        this.booster = booster;
        width = layers[0].split("/")[0].length();
        depth = layers[0].split("/").length;
        height = layers.length;
        var result = new ArrayList<Cell>();
        BlockPos origin = null;
        for (int y = 0; y < height; y++) {
            String[] rows = layers[y].split("/");
            for (int z = 0; z < depth; z++) for (int x = 0; x < width; x++) {
                var cell = new Cell(new BlockPos(x,y,z), rows[z].charAt(x));
                if (cell.code == '*') origin = cell.local;
                result.add(cell);
            }
        }
        cells = List.copyOf(result);
        anchor = Objects.requireNonNull(origin);
    }

    public BlockPos world(BlockPos controller, Rotation rotation, Cell cell) {
        return controller.offset(cell.local.subtract(anchor).rotate(rotation));
    }

    public Block block(char code) {
        return switch (code) {
            case '*' -> switch (this) {
                case SHEET -> BugsAndBiomes.UV_LAMP.get();
                case FEEDER -> Blocks.BARREL;
                case DEADWOOD -> Blocks.OAK_LOG;
                case HOTEL -> Blocks.HAY_BLOCK;
                case BAIT -> Blocks.IRON_BARS;
                case POND -> Blocks.STONE_BRICKS;
                case GARDEN -> Blocks.DIRT;
            };
            case 'W' -> Blocks.WHITE_WOOL;
            case 'F' -> Blocks.OAK_FENCE;
            case 'C' -> Blocks.CHAIN;
            case 'S' -> Blocks.OAK_SLAB;
            case 'P' -> Blocks.OAK_PLANKS;
            case 'r' -> Blocks.POTTED_POPPY;
            case 'y' -> Blocks.POTTED_DANDELION;
            case 'M' -> Blocks.MOSS_BLOCK;
            case 'L' -> Blocks.OAK_LOG;
            case 'B' -> Blocks.BRICKS;
            case 'H' -> Blocks.HAY_BLOCK;
            case 'A' -> Blocks.BAMBOO_BLOCK;
            case 's' -> Blocks.SMOOTH_STONE_SLAB;
            case 'K' -> Blocks.COBBLESTONE;
            case 'T' -> Blocks.SPRUCE_TRAPDOOR;
            case 'O' -> Blocks.STONE;
            case 'D' -> Blocks.DIRT;
            case '~' -> Blocks.WATER;
            case 'c' -> Blocks.SUGAR_CANE;
            case 'p' -> Blocks.LILY_PAD;
            case 'E' -> Blocks.OAK_LEAVES;
            case 'f' -> Blocks.FERN;
            default -> Blocks.AIR;
        };
    }

    public boolean matches(Cell cell, BlockState state) {
        if (cell.code == '.') return state.isAir();
        if (!state.is(block(cell.code))) return false;
        if (cell.code == '~') return state.getFluidState().isSource();
        return state.getFluidState().isEmpty() && (!(state.getBlock() instanceof SlabBlock)
                || state.getValue(SlabBlock.TYPE) != SlabType.DOUBLE);
    }

    public static boolean night(long time) {
        long clock = Math.floorMod(time, 24000L);
        return clock >= 13000 && clock < 23000;
    }

    public boolean active(long time) {
        return this == SHEET ? night(time) : this != FEEDER || Math.floorMod(time, 24000L) < 12000;
    }

    public boolean attracts(SpeciesProfile species) {
        String group = species.group();
        return switch (this) {
            case SHEET -> species.broadWings();
            case FEEDER -> Set.of("Butterflies","Bees & wasps","Flies").contains(group);
            case DEADWOOD -> Set.of("Beetles","Myriapods","Other").contains(group);
            case HOTEL -> Set.of("Ants","Bees & wasps","Spiders").contains(group)
                    || species.id().equals("ladybug") || species.id().equals("seven_spotted_ladybird");
            case BAIT -> Set.of("Spiders","Scorpions","Mantises").contains(group)
                    || species.id().endsWith("_centipede") || species.id().equals("giant_water_bug");
            case POND -> species.aquatic() || group.equals("Odonates");
            case GARDEN -> Set.of("Phasmids","Orthoptera","Mantises","True bugs").contains(group);
        };
    }
}
