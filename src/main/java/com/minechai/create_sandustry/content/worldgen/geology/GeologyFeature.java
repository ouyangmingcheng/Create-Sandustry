package com.minechai.create_sandustry.content.worldgen.geology;

import com.minechai.create_sandustry.content.worldgen.geology.special.NearbyStructureStarts;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;

/**
 * 沙金工艺地质替换 Feature。
 *
 * <p>该 Feature 在 VEGETAL_DECORATION 阶段每个区块执行一次，只在当前区块写入；
 * 特殊沙子和考古团簇会在之后的 TOP_LAYER_MODIFICATION 阶段执行。
 * 各规则独立扫描，并共享相同的区块边界和安全写入约束。</p>
 */
public final class GeologyFeature extends Feature<GeologyFeatureConfiguration> {
    public static final int CURRENT_SCHEMA_VERSION = 1;

    public GeologyFeature() {
        super(GeologyFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<GeologyFeatureConfiguration> featureContext) {
        if (featureContext.config().schemaVersion() != CURRENT_SCHEMA_VERSION) {
            return false;
        }

        WorldGenLevel level = featureContext.level();
        ChunkPos chunk = new ChunkPos(featureContext.origin());
        GeologyConfigSnapshot config = GeologyConfigSnapshot.current();
        if (!config.anyRuleEnabled() || !GeologyBiomes.mayContainDesert(level, chunk)) {
            return false;
        }

        var replacementArea = NearbyStructureStarts.outsideStructureBlocks(level, chunk)
                .and(pos -> GeologyBiomes.allows(level, pos));
        boolean changed = false;
        for (GeologyRuleProcessor rule : GeologyRules.ALL) {
            if (!rule.isEnabled(config)) {
                continue;
            }

            GeologyGenerationContext context = new GeologyGenerationContext(
                    level,
                    featureContext.random(),
                    chunk.x,
                    chunk.z,
                    config.maxBlockChecksPerRule(),
                    replacementArea);
            changed |= rule.apply(context, config);
        }
        return changed;
    }
}
