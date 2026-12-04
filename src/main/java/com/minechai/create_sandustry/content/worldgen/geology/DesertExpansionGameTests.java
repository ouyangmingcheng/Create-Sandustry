package com.minechai.create_sandustry.content.worldgen.geology;

import com.minechai.create_sandustry.CreateSandustry;
import com.minechai.create_sandustry.infrastructure.config.ModConfigs;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CreateSandustry.MODID)
@PrefixGameTestTemplate(false)
public final class DesertExpansionGameTests {
    private static final int GRID_SIZE = 81;
    private static final int SAMPLE_SPACING = QuartPos.fromBlock(128);
    private static final int SAMPLE_HEIGHT = QuartPos.fromBlock(80);
    private static final Set<ResourceKey<Biome>> BADLANDS = Set.of(
            Biomes.BADLANDS, Biomes.ERODED_BADLANDS, Biomes.WOODED_BADLANDS);

    private DesertExpansionGameTests() {
    }

    @GameTest(template = "time_bearing_empty", templateNamespace = CreateSandustry.MODID,
            batch = "sandustry_desert_expansion", timeoutTicks = 80)
    public static void expandsOnlyDesertInTheOverworldPreset(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var preset = registries.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                .getHolderOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD);
        var vanillaParameters = preset.value().parameters();
        var overworld = MultiNoiseBiomeSource.createFromPreset(preset);
        var custom = MultiNoiseBiomeSource.createFromList(vanillaParameters);
        boolean previous = ModConfigs.WORLDGEN_ENABLED.get();
        Set<ResourceKey<Biome>> sampledBadlands = new HashSet<>();
        int vanillaDesert = 0;
        int expandedDesert = 0;
        int vanillaLargest = 0;
        int expandedLargest = 0;
        try {
            ModConfigs.WORLDGEN_ENABLED.set(false);
            var warmPlains = Climate.target(0.1F, -0.2F, 0.05F, 0.2F, 0, -0.5F);
            var before = overworld.getNoiseBiome(warmPlains);
            helper.assertTrue(before.equals(vanillaParameters.findValue(warmPlains)),
                    "关闭世界生成开关时应保留原版群系");

            ModConfigs.WORLDGEN_ENABLED.set(true);
            helper.assertTrue(custom.getNoiseBiome(warmPlains).equals(before),
                    "不能改写自定义多噪声参数表的群系选择");
            for (long seed : new long[]{402559831L, -7612996733469789311L}) {
                var sampler = RandomState.create(registries.asGetterLookup(), NoiseGeneratorSettings.OVERWORLD, seed).sampler();
                boolean[][] vanillaGrid = new boolean[GRID_SIZE][GRID_SIZE];
                boolean[][] expandedGrid = new boolean[GRID_SIZE][GRID_SIZE];
                for (int x = 0; x < GRID_SIZE; x++) {
                    for (int z = 0; z < GRID_SIZE; z++) {
                        var climate = sampler.sample(
                                (x - GRID_SIZE / 2) * SAMPLE_SPACING, SAMPLE_HEIGHT,
                                (z - GRID_SIZE / 2) * SAMPLE_SPACING);
                        var vanilla = vanillaParameters.findValue(climate);
                        var expanded = overworld.getNoiseBiome(climate);
                        var key = vanilla.unwrapKey().orElseThrow();
                        if (BADLANDS.contains(key)) {
                            sampledBadlands.add(key);
                            helper.assertTrue(vanilla.equals(expanded), "恶地群系被改写：" + key.location());
                        }
                        helper.assertTrue(vanilla.equals(expanded) || expanded.is(Biomes.DESERT),
                                "只有普通沙漠可以作为新增的结果群系");
                        if (vanilla.is(Biomes.DESERT)) {
                            vanillaGrid[x][z] = true;
                            vanillaDesert++;
                        }
                        if (expanded.is(Biomes.DESERT)) {
                            expandedGrid[x][z] = true;
                            expandedDesert++;
                        }
                    }
                }
                vanillaLargest = Math.max(vanillaLargest, largestPatch(vanillaGrid));
                expandedLargest = Math.max(expandedLargest, largestPatch(expandedGrid));
            }
        } finally {
            ModConfigs.WORLDGEN_ENABLED.set(previous);
        }

        CreateSandustry.LOGGER.info("Desert expansion grid: {} -> {} desert samples; largest patch {} -> {}",
                vanillaDesert, expandedDesert, vanillaLargest, expandedLargest);
        helper.assertTrue(sampledBadlands.equals(BADLANDS), "采样范围必须覆盖三种恶地");
        helper.assertTrue(vanillaDesert > 0 && expandedDesert >= vanillaDesert * 2,
                "普通沙漠覆盖率至少应达到原版的两倍");
        helper.assertTrue(expandedLargest >= vanillaLargest * 2,
                "最大连片沙漠至少应达到原版的两倍");
        helper.succeed();
    }

    private static int largestPatch(boolean[][] desert) {
        int largest = 0;
        var pending = new ArrayDeque<BlockPos>();
        for (int x = 0; x < desert.length; x++) {
            for (int z = 0; z < desert[x].length; z++) {
                if (!desert[x][z]) {
                    continue;
                }
                int size = 0;
                desert[x][z] = false;
                pending.add(new BlockPos(x, 0, z));
                while (!pending.isEmpty()) {
                    BlockPos pos = pending.removeFirst();
                    size++;
                    for (Direction direction : Direction.Plane.HORIZONTAL) {
                        BlockPos neighbor = pos.relative(direction);
                        int nx = neighbor.getX();
                        int nz = neighbor.getZ();
                        if (nx >= 0 && nx < desert.length && nz >= 0 && nz < desert[nx].length && desert[nx][nz]) {
                            desert[nx][nz] = false;
                            pending.addLast(neighbor);
                        }
                    }
                }
                largest = Math.max(largest, size);
            }
        }
        return largest;
    }
}
