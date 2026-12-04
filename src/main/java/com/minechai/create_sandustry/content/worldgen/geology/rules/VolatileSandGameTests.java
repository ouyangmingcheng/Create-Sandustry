package com.minechai.create_sandustry.content.worldgen.geology.rules;

import com.minechai.create_sandustry.CreateSandustry;
import com.minechai.create_sandustry.registry.ModBlocks;
import com.minechai.create_sandustry.content.worldgen.geology.GeologyConfigSnapshot;
import com.minechai.create_sandustry.content.worldgen.geology.GeologyGenerationContext;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CreateSandustry.MODID)
@PrefixGameTestTemplate(false)
public final class VolatileSandGameTests {
    private VolatileSandGameTests() {
    }

    @GameTest(template = "time_bearing_empty", templateNamespace = CreateSandustry.MODID, timeoutTicks = 20)
    public static void detectsOnlyDirectlyAdjacentLava(GameTestHelper helper) {
        BlockPos adjacentStone = new BlockPos(0, 0, 0);
        helper.setBlock(adjacentStone, Blocks.STONE);
        helper.setBlock(adjacentStone.east(), Blocks.LAVA);

        BlockPos isolatedStone = new BlockPos(2, 0, 2);
        helper.setBlock(isolatedStone, Blocks.STONE);

        BlockPos absoluteAdjacent = helper.absolutePos(adjacentStone);
        BlockPos absoluteIsolated = helper.absolutePos(isolatedStone);
        GeologyGenerationContext context = new GeologyGenerationContext(
                helper.getLevel(),
                RandomSource.create(1L),
                absoluteAdjacent.getX() >> 4,
                absoluteAdjacent.getZ() >> 4,
                128,
                pos -> true);

        helper.assertTrue(
                VolatileSandRule.touchesLava(context, absoluteAdjacent, new BlockPos.MutableBlockPos()),
                "紧邻岩浆的石头应被识别为岩浆湖屏障");
        helper.assertFalse(
                VolatileSandRule.touchesLava(context, absoluteIsolated, new BlockPos.MutableBlockPos()),
                "未紧邻岩浆的石头不应被识别为岩浆湖屏障");
        helper.succeed();
    }

    @GameTest(template = "time_bearing_empty", templateNamespace = CreateSandustry.MODID, timeoutTicks = 40)
    public static void radiatesThroughHardenedSandNearLava(GameTestHelper helper) {
        BlockPos target = new BlockPos(2, 0, 2);
        helper.setBlock(target, ModBlocks.HARDENED_SAND.get());
        helper.setBlock(target.north(), Blocks.LAVA);
        helper.setBlock(target.south(), Blocks.LAVA);
        helper.setBlock(target.east(), Blocks.LAVA);
        helper.setBlock(target.west(), Blocks.LAVA);

        BlockPos absolute = helper.absolutePos(target);
        GeologyGenerationContext context = new GeologyGenerationContext(
                helper.getLevel(),
                RandomSource.create(3L),
                absolute.getX() >> 4,
                absolute.getZ() >> 4,
                200000,
                pos -> true);

        helper.assertTrue(new VolatileSandRule().apply(context, GeologyConfigSnapshot.current()),
                "岩浆湖辐射规则没有执行任何替换");
        helper.assertTrue(
                helper.getLevel().getBlockState(absolute).is(ModBlocks.VOLATILE_SAND.get()),
                "岩浆湖周围的硬化沙子没有转化为烈性沙子");
        helper.succeed();
    }

    @GameTest(template = "time_bearing_empty", templateNamespace = CreateSandustry.MODID, timeoutTicks = 80)
    public static void reachesHighLavaLakeAfterDenseHardenedSand(GameTestHelper helper) {
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                helper.setBlock(new BlockPos(x, -1, z), ModBlocks.HARDENED_SAND.get());
            }
        }

        BlockPos target = new BlockPos(8, 60, 8);
        helper.setBlock(target, ModBlocks.HARDENED_SAND.get());
        helper.setBlock(target.north(), Blocks.LAVA);
        helper.setBlock(target.south(), Blocks.LAVA);
        helper.setBlock(target.east(), Blocks.LAVA);
        helper.setBlock(target.west(), Blocks.LAVA);

        BlockPos absolute = helper.absolutePos(target);
        GeologyGenerationContext context = new GeologyGenerationContext(
                helper.getLevel(),
                RandomSource.create(4L),
                absolute.getX() >> 4,
                absolute.getZ() >> 4,
                400000,
                pos -> true);

        helper.assertTrue(new VolatileSandRule().apply(context, GeologyConfigSnapshot.current()),
                "大量低层硬化沙导致高层岩浆湖辐射没有执行");
        helper.assertTrue(
                helper.getLevel().getBlockState(absolute).is(ModBlocks.VOLATILE_SAND.get()),
                "高层岩浆湖周围的硬化沙没有转化为烈性沙");
        helper.succeed();
    }

    @GameTest(template = "time_bearing_empty", templateNamespace = CreateSandustry.MODID,
            batch = "sandustry_geology_boundaries", timeoutTicks = 80)
    public static void waterAndHeatReachAcrossChunkEdge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        int chunkX = origin.getX() >> 4;
        int chunkZ = origin.getZ() >> 4;
        BlockPos heatTarget = new BlockPos((chunkX << 4) + 15, origin.getY() + 80, (chunkZ << 4) + 8);
        level.setBlock(heatTarget, ModBlocks.HARDENED_SAND.get().defaultBlockState(), 2);
        for (int dz = -1; dz <= 2; dz++) {
            level.setBlock(heatTarget.offset(2, 0, dz), Blocks.MAGMA_BLOCK.defaultBlockState(), 2);
        }

        // With a dry sand bed, the former per-candidate water search ran out of checks before this edge.
        BlockPos wetTarget = heatTarget.above(24);
        for (BlockPos pos : BlockPos.betweenClosed(
                wetTarget.offset(-15, -15, -8), wetTarget.offset(0, 0, 7))) {
            level.setBlock(pos, Blocks.SAND.defaultBlockState(), 2);
        }
        BlockPos neighboringSand = wetTarget.east();
        level.setBlock(neighboringSand, Blocks.SAND.defaultBlockState(), 2);
        level.setBlock(wetTarget.east(2), Blocks.WATER.defaultBlockState(), 2);
        Heightmap.primeHeightmaps(level.getChunk(chunkX, chunkZ), Set.of(Heightmap.Types.WORLD_SURFACE_WG));

        GeologyConfigSnapshot config = GeologyConfigSnapshot.current();
        GeologyGenerationContext heatContext = new GeologyGenerationContext(
                level, RandomSource.create(5L), chunkX, chunkZ, 400000, pos -> true);
        new VolatileSandRule().apply(heatContext, config);
        helper.assertTrue(level.getBlockState(heatTarget).is(ModBlocks.VOLATILE_SAND.get()),
                "相邻区块的非紧邻岩浆块应向当前区块辐射");

        GeologyGenerationContext wetContext = new GeologyGenerationContext(
                level, RandomSource.create(6L), chunkX, chunkZ, 400000, pos -> true);
        new WetSandRule().apply(wetContext, config);
        helper.assertTrue(level.getBlockState(wetTarget).is(ModBlocks.WET_SAND.get()),
                "干沙扫描完成后，应能使用相邻区块的水湿润区块边缘");
        helper.assertTrue(level.getBlockState(neighboringSand).is(Blocks.SAND),
                "可以读取相邻区块，但替换应留在当前区块");
        helper.succeed();
    }
}
