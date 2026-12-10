package com.minechai.create_sandustry.content.experience;

import java.util.HashSet;
import com.minechai.create_sandustry.registry.ModBlocks;
import com.simibubi.create.AllBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ExplosionEvent;

@EventBusSubscriber(modid = "createsandustry")
public final class GoldenExperienceConversion {
    private static final float END_CRYSTAL_POWER = 6.0F;

    static float conversionChance(float explosionPower) {
        return Mth.clamp(explosionPower / END_CRYSTAL_POWER, 0.0F, 1.0F);
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !event.getExplosion().interactsWithBlocks()) return;
        float chance = conversionChance(event.getExplosion().radius());
        // Roll once per position. Only successful conversions are protected from the blast.
        var visited = new HashSet<BlockPos>();
        event.getAffectedBlocks().removeIf(pos -> {
            if (visited.contains(pos)) return true;
            if (!level.getBlockState(pos).is(AllBlocks.EXPERIENCE_BLOCK.get())) return false;
            visited.add(pos.immutable());
            if (level.random.nextFloat() < chance) {
                level.setBlockAndUpdate(pos, ModBlocks.GOLDEN_EXPERIENCE_BLOCK.get().defaultBlockState());
                level.sendParticles(ParticleTypes.ENCHANT, pos.getX() + .5, pos.getY() + .5,
                        pos.getZ() + .5, 20, .4, .4, .4, .1);
                return true;
            }
            return false;
        });
    }
}
