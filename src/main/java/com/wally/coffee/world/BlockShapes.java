package com.wally.coffee.world;

import com.wally.coffee.world.BlockShapes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 26.3's {@code Block.column}, which 1.21.1 lacks: a centred square column of the given width, from y0 to y1 (in sixteenths). */
public final class BlockShapes {
    private BlockShapes() {}

    public static VoxelShape column(double size, double y0, double y1) {
        double half = size / 2.0;
        return Block.box(8.0 - half, y0, 8.0 - half, 8.0 + half, y1, 8.0 + half);
    }
}
