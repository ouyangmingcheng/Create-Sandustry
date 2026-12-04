package com.minechai.create_sandustry.content.worldgen.geology.special;

import com.minechai.create_sandustry.content.worldgen.geology.GeologyBiomes;
import com.minechai.create_sandustry.content.worldgen.geology.GeologyGenerationContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;

/**
 * 特殊团簇 Feature 的公共入口。所有子类只在当前生成区块内写入。
 */
public abstract class SpecialClusterFeature extends Feature<SpecialClusterFeatureConfiguration> {
    public static final int CURRENT_SCHEMA_VERSION = 1;

    protected SpecialClusterFeature() {
        super(SpecialClusterFeatureConfiguration.CODEC);
    }

    @Override
    public final boolean place(FeaturePlaceContext<SpecialClusterFeatureConfiguration> featureContext) {
        if (featureContext.config().schemaVersion() != CURRENT_SCHEMA_VERSION) {
            return false;
        }

        SpecialClusterConfigSnapshot config = SpecialClusterConfigSnapshot.current();
        if (!config.enabled()
                || !GeologyBiomes.mayContainDesert(featureContext.level(), new ChunkPos(featureContext.origin()))) {
            return false;
        }
        return placeSpecial(featureContext, config);
    }

    protected abstract boolean placeSpecial(
            FeaturePlaceContext<SpecialClusterFeatureConfiguration> featureContext,
            SpecialClusterConfigSnapshot config);

    protected static GeologyGenerationContext generationContext(
            FeaturePlaceContext<SpecialClusterFeatureConfiguration> featureContext,
            SpecialClusterConfigSnapshot config) {
        WorldGenLevel level = featureContext.level();
        ChunkPos chunk = new ChunkPos(featureContext.origin());
        return new GeologyGenerationContext(
                level,
                featureContext.random(),
                chunk.x,
                chunk.z,
                config.maxBlockChecksPerFeature(),
                pos -> GeologyBiomes.allows(level, pos));
    }
}
