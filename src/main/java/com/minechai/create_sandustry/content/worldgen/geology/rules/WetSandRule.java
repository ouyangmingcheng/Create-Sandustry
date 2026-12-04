package com.minechai.create_sandustry.content.worldgen.geology.rules;

import com.minechai.create_sandustry.registry.ModBlocks;
import com.minechai.create_sandustry.content.worldgen.geology.CandidateSampler;
import com.minechai.create_sandustry.content.worldgen.geology.GeologyConfigSnapshot;
import com.minechai.create_sandustry.content.worldgen.geology.GeologyConfigSnapshot.WetSandSettings;
import com.minechai.create_sandustry.content.worldgen.geology.GeologyGenerationContext;
import com.minechai.create_sandustry.content.worldgen.geology.GeologyRuleProcessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 规则 A：把天然水体附近的普通沙子替换为湿沙子。
 */
public final class WetSandRule implements GeologyRuleProcessor {
    @Override
    public String id() {
        return "wet_sand";
    }

    @Override
    public boolean isEnabled(GeologyConfigSnapshot config) {
        return config.enabled() && config.wet().enabled();
    }

    @Override
    public boolean apply(GeologyGenerationContext context, GeologyConfigSnapshot config) {
        WetSandSettings settings = config.wet();
        if (settings.targets().isEmpty() || settings.maxReplacements() == 0) {
            return false;
        }

        List<BlockPos> candidates = new ArrayList<>();
        BlockPos.MutableBlockPos candidate = new BlockPos.MutableBlockPos();
        int minY = context.maxY();
        int maxY = context.minY();

        outer:
        for (int x = context.chunkMinX(); x <= context.chunkMaxX(); x++) {
            for (int z = context.chunkMinZ(); z <= context.chunkMaxZ(); z++) {
                int surfaceY = context.surfaceY(x, z);
                int startY = Math.max(context.minY(), surfaceY - settings.surfaceScanDepth() + 1);
                for (int y = startY; y <= surfaceY; y++) {
                    if (!context.consumeCheck()) {
                        break outer;
                    }

                    candidate.set(x, y, z);
                    BlockState state = context.level().getBlockState(candidate);
                    if (isAllowedTarget(state, settings) && context.canReplaceAt(candidate)) {
                        candidates.add(candidate.immutable());
                        minY = Math.min(minY, y);
                        maxY = Math.max(maxY, y);
                    }
                }
            }
        }

        if (candidates.isEmpty()) {
            return false;
        }

        int verticalRadius = settings.verticalRadius();
        NearbyBlockCounts water = new NearbyBlockCounts(
                context, settings.horizontalRadius(), minY - verticalRadius, maxY + verticalRadius,
                state -> state.getFluidState().is(FluidTags.WATER));
        CandidateSampler sampler = new CandidateSampler(settings.maxReplacements());
        for (BlockPos pos : candidates) {
            if (hasNearbyWater(water, pos, settings)) {
                sampler.offer(pos, context.random());
            }
        }
        return replaceSelected(context, settings, sampler);
    }

    private static boolean hasNearbyWater(
            NearbyBlockCounts water, BlockPos candidate, WetSandSettings settings) {
        int horizontalRadius = settings.horizontalRadius();
        int horizontalRadiusSquared = horizontalRadius * horizontalRadius;
        int verticalRadius = settings.verticalRadius();

        int fromY = candidate.getY() - verticalRadius;
        int toY = candidate.getY() + verticalRadius;
        for (int dx = -horizontalRadius; dx <= horizontalRadius; dx++) {
            int x = candidate.getX() + dx;
            int zRadius = (int) Math.sqrt(horizontalRadiusSquared - dx * dx);
            if (water.count(x, fromY, candidate.getZ() - zRadius, x, toY, candidate.getZ() + zRadius) > 0) {
                return true;
            }
        }
        return false;
    }

    private static boolean replaceSelected(
            GeologyGenerationContext context,
            WetSandSettings settings,
            CandidateSampler sampler) {
        boolean changed = false;
        for (BlockPos pos : sampler.selected()) {
            BlockState current = context.level().getBlockState(pos);
            if (!isAllowedTarget(current, settings)) {
                continue;
            }
            changed |= context.replaceIfAllowed(pos, settings.targets(), ModBlocks.WET_SAND.get());
        }
        return changed;
    }

    private static boolean isAllowedTarget(BlockState state, WetSandSettings settings) {
        return settings.targets().contains(state.getBlock())
                && (settings.includeRedSand() || !state.is(Blocks.RED_SAND));
    }
}
