package com.minechai.create_sandustry.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.minechai.create_sandustry.infrastructure.config.ModConfigs;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MultiNoiseBiomeSource.class)
public abstract class MultiNoiseBiomeSourceMixin extends BiomeSource {
    @Unique
    private static final Set<ResourceKey<Biome>> SANDUSTRY_DESERT_NEIGHBORS = Set.of(
            Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.FOREST, Biomes.FLOWER_FOREST, Biomes.BIRCH_FOREST,
            Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU, Biomes.WINDSWEPT_SAVANNA);
    @Unique
    private static final long SANDUSTRY_MIN_DESERT_TEMPERATURE = Climate.quantizeCoord(0.05F);
    @Unique
    private static final long SANDUSTRY_MAX_DESERT_HUMIDITY = Climate.quantizeCoord(0.15F);
    @Unique
    private static final long SANDUSTRY_MIN_DESERT_CONTINENTALNESS = Climate.quantizeCoord(-0.11F);

    @Unique
    private volatile Holder<Biome> sandustry$desert;

    @Shadow
    public abstract boolean stable(ResourceKey<MultiNoiseBiomeSourceParameterList> preset);

    @ModifyReturnValue(
            method = "getNoiseBiome(Lnet/minecraft/world/level/biome/Climate$TargetPoint;)Lnet/minecraft/core/Holder;",
            at = @At("RETURN"))
    private Holder<Biome> sandustry$expandDesert(Holder<Biome> vanilla, Climate.TargetPoint climate) {
        // Reuse the continuous climate fields so neighboring samples can form large desert regions.
        if (climate.temperature() < SANDUSTRY_MIN_DESERT_TEMPERATURE
                || climate.humidity() > SANDUSTRY_MAX_DESERT_HUMIDITY
                || climate.continentalness() < SANDUSTRY_MIN_DESERT_CONTINENTALNESS
                || !ModConfigs.SPEC.isLoaded() || !ModConfigs.WORLDGEN_ENABLED.get()
                || !stable(MultiNoiseBiomeSourceParameterLists.OVERWORLD)
                || vanilla.unwrapKey().filter(SANDUSTRY_DESERT_NEIGHBORS::contains).isEmpty()) {
            return vanilla;
        }

        Holder<Biome> desert = sandustry$desert;
        if (desert == null) {
            desert = possibleBiomes().stream().filter(biome -> biome.is(Biomes.DESERT)).findFirst().orElse(null);
            sandustry$desert = desert;
        }
        return desert == null ? vanilla : desert;
    }
}
