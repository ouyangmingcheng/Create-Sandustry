package com.minechai.create_sandustry.content.worldgen.geology.rules;

import com.minechai.create_sandustry.content.worldgen.geology.GeologyGenerationContext;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Summed volume for a bounded area of the generation region, including readable neighbors. */
final class NearbyBlockCounts {
    private final int minX;
    private final int minY;
    private final int minZ;
    private final int sizeX;
    private final int sizeY;
    private final int sizeZ;
    private final int strideX;
    private final int strideZ;
    private final int[] prefix;

    NearbyBlockCounts(
            GeologyGenerationContext context, int horizontalPadding, int lowestY, int highestY,
            Predicate<BlockState> source) {
        minX = context.chunkMinX() - horizontalPadding;
        minY = Math.max(context.minY(), lowestY);
        minZ = context.chunkMinZ() - horizontalPadding;
        sizeX = context.chunkMaxX() + horizontalPadding - minX + 1;
        sizeY = Math.min(context.maxY(), highestY) - minY + 1;
        sizeZ = context.chunkMaxZ() + horizontalPadding - minZ + 1;
        strideZ = sizeY + 1;
        strideX = (sizeZ + 1) * strideZ;
        prefix = new int[(sizeX + 1) * strideX];

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = 1; x <= sizeX; x++) {
            for (int z = 1; z <= sizeZ; z++) {
                pos.set(minX + x - 1, minY, minZ + z - 1);
                boolean readable = context.canRead(pos);
                int columnCount = 0;
                for (int y = 1; y <= sizeY; y++) {
                    pos.setY(minY + y - 1);
                    if (readable && source.test(context.level().getBlockState(pos))) {
                        columnCount++;
                    }
                    int index = index(x, y, z);
                    prefix[index] = columnCount
                            + prefix[index - strideX] + prefix[index - strideZ]
                            - prefix[index - strideX - strideZ];
                }
            }
        }
    }

    int count(int fromX, int fromY, int fromZ, int toX, int toY, int toZ) {
        int x1 = Math.max(0, fromX - minX);
        int y1 = Math.max(0, fromY - minY);
        int z1 = Math.max(0, fromZ - minZ);
        int x2 = Math.min(sizeX, toX - minX + 1);
        int y2 = Math.min(sizeY, toY - minY + 1);
        int z2 = Math.min(sizeZ, toZ - minZ + 1);
        if (x1 >= x2 || y1 >= y2 || z1 >= z2) {
            return 0;
        }
        return prefix[index(x2, y2, z2)]
                - prefix[index(x1, y2, z2)] - prefix[index(x2, y1, z2)] - prefix[index(x2, y2, z1)]
                + prefix[index(x1, y1, z2)] + prefix[index(x1, y2, z1)] + prefix[index(x2, y1, z1)]
                - prefix[index(x1, y1, z1)];
    }

    private int index(int x, int y, int z) {
        return x * strideX + z * strideZ + y;
    }
}
