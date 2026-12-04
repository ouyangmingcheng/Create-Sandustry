package com.minechai.create_sandustry.content.worldgen.geology.rules;

import com.minechai.create_sandustry.registry.ModBlocks;
import com.minechai.create_sandustry.content.worldgen.geology.CandidateSampler;
import com.minechai.create_sandustry.content.worldgen.geology.GeologyConfigSnapshot;
import com.minechai.create_sandustry.content.worldgen.geology.GeologyConfigSnapshot.VolatileSandSettings;
import com.minechai.create_sandustry.content.worldgen.geology.GeologyGenerationContext;
import com.minechai.create_sandustry.content.worldgen.geology.GeologyRuleProcessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 规则 B：天然岩浆区域附近的普通沙、红沙和硬化沙转换为烈性沙。
 *
 * <p>硬化规则先运行，因此地表岩浆湖周围的石头已经变成硬化沙；本规则随后按
 * 岩浆热源辐射范围转换它们。紧邻岩浆的屏障方块仍使用六邻接直接识别。</p>
 */
public final class VolatileSandRule implements GeologyRuleProcessor {
    @Override
    public String id() {
        return "volatile_sand";
    }

    @Override
    public boolean isEnabled(GeologyConfigSnapshot config) {
        return config.enabled() && config.volatileSand().enabled();
    }

    @Override
    public boolean apply(GeologyGenerationContext context, GeologyConfigSnapshot config) {
        VolatileSandSettings settings = config.volatileSand();
        boolean replaceSand = !settings.targets().isEmpty() && settings.maxReplacements() > 0;
        boolean replaceStone = settings.replaceLavaLakeStone()
                && !settings.lavaLakeStoneTargets().isEmpty()
                && settings.lavaLakeStoneMaxReplacements() > 0;
        if (!replaceSand && !replaceStone) {
            return false;
        }

        NearbyBlockCounts heat = replaceSand
                ? new NearbyBlockCounts(context, settings.horizontalRadius(), context.minY(), context.maxY(),
                        state -> state.getFluidState().is(FluidTags.LAVA)
                                || (settings.includeMagmaBlocks() && state.is(Blocks.MAGMA_BLOCK)))
                : null;
        CandidateSampler sandSampler = new CandidateSampler(replaceSand ? settings.maxReplacements() : 0);
        CandidateSampler stoneSampler = new CandidateSampler(
                replaceStone ? settings.lavaLakeStoneMaxReplacements() : 0);
        BlockPos.MutableBlockPos candidate = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();

        outer:
        for (int y = context.minY(); y <= context.maxY(); y++) {
            for (int x = context.chunkMinX(); x <= context.chunkMaxX(); x++) {
                for (int z = context.chunkMinZ(); z <= context.chunkMaxZ(); z++) {
                    if (!context.consumeCheck()) {
                        break outer;
                    }

                    candidate.set(x, y, z);
                    BlockState state = context.level().getBlockState(candidate);
                    boolean canReplaceAsSand = replaceSand && settings.targets().contains(state.getBlock());
                    boolean canReplaceAsStone = replaceStone
                            && settings.lavaLakeStoneTargets().contains(state.getBlock());
                    if ((!canReplaceAsSand && !canReplaceAsStone) || !context.canReplaceAt(candidate)) {
                        continue;
                    }

                    if (canReplaceAsStone && touchesLava(context, candidate, probe)) {
                        stoneSampler.offer(candidate, context.random());
                    }
                    if (canReplaceAsSand && heat != null && hasEnoughHeat(heat, candidate, settings)) {
                        sandSampler.offer(candidate, context.random());
                    }
                }
            }
        }

        boolean changed = false;
        for (BlockPos pos : stoneSampler.selected()) {
            changed |= context.replaceIfAllowed(
                    pos, settings.lavaLakeStoneTargets(), ModBlocks.VOLATILE_SAND.get());
        }
        for (BlockPos pos : sandSampler.selected()) {
            changed |= context.replaceIfAllowed(pos, settings.targets(), ModBlocks.VOLATILE_SAND.get());
        }
        return changed;
    }

    /**
     * LakeFeature 用六邻接判定构建屏障，因此同样只检查六个正方向。
     * 邻区块只在已存在于当前 WorldGenRegion 缓存时读取，不触发生成或加载。
     */
    static boolean touchesLava(
            GeologyGenerationContext context,
            BlockPos candidate,
            BlockPos.MutableBlockPos probe) {
        for (Direction direction : Direction.values()) {
            probe.setWithOffset(candidate, direction);
            if (!context.canRead(probe)) {
                continue;
            }
            if (!context.consumeCheck()) {
                return false;
            }
            if (context.level().getBlockState(probe).getFluidState().is(FluidTags.LAVA)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasEnoughHeat(
            NearbyBlockCounts heat, BlockPos pos, VolatileSandSettings settings) {
        int horizontal = settings.horizontalRadius();
        int vertical = settings.verticalRadius();
        return heat.count(
                pos.getX() - horizontal, pos.getY() - vertical, pos.getZ() - horizontal,
                pos.getX() + horizontal, pos.getY() + vertical, pos.getZ() + horizontal)
                >= settings.minimumHeatBlocks();
    }
}
