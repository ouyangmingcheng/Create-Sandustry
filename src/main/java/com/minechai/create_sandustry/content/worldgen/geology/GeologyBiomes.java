package com.minechai.create_sandustry.content.worldgen.geology;

import com.minechai.create_sandustry.CreateSandustry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunkSection;

public final class GeologyBiomes {
    public static final TagKey<Biome> DESERTS = TagKey.create(
            Registries.BIOME, ResourceLocation.fromNamespaceAndPath(CreateSandustry.MODID, "sandustry_deserts"));

    private GeologyBiomes() {
    }

    public static boolean allows(WorldGenLevel level, BlockPos pos) {
        return level.getBiome(pos).is(DESERTS);
    }

    public static boolean mayContainDesert(WorldGenLevel level, ChunkPos center) {
        // BiomeManager can resolve positions near an edge using a neighboring chunk's biome samples.
        for (int x = center.x - 1; x <= center.x + 1; x++) {
            for (int z = center.z - 1; z <= center.z + 1; z++) {
                if (!level.hasChunk(x, z)) {
                    continue;
                }
                for (LevelChunkSection section : level.getChunk(x, z).getSections()) {
                    if (section.getBiomes().maybeHas(biome -> biome.is(DESERTS))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
