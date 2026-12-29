package bugsandbiomes.exhibit;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class MeshRail {
    public static final int CENTER = 16;

    public static int arm(Direction side) {
        return 1 << side.get2DDataValue();
    }

    // A narrower neighbour only covers the arms it actually shares with this pane.
    public static int exposed(BlockState pane, BlockState neighbour) {
        boolean mesh = neighbour.is(pane.getBlock());
        int sections = mesh ? 0 : CENTER;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var connection = PipeBlock.PROPERTY_BY_DIRECTION.get(side);
            if (pane.getValue(connection) && !(mesh && neighbour.getValue(connection))) sections |= arm(side);
        }
        // Extend each exposed arm under the adjoining post to close the inside corner.
        return sections == 0 ? 0 : sections | CENTER;
    }
}
