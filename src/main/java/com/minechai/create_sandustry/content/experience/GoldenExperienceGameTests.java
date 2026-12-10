package com.minechai.create_sandustry.content.experience;

import java.util.ArrayList;
import java.util.List;

import com.minechai.create_sandustry.CreateSandustry;
import com.minechai.create_sandustry.registry.ModBlocks;
import com.simibubi.create.AllBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CreateSandustry.MODID)
@PrefixGameTestTemplate(false)
public final class GoldenExperienceGameTests {
    private static final BlockPos INPUT = new BlockPos(1, 1, 1);

    @GameTest(template = "steam_whistle_empty", templateNamespace = CreateSandustry.MODID,
            batch = "golden_experience_conversion")
    public static void strongerExplosionConvertsWhereWeakerOneDestroys(GameTestHelper helper) {
        for (float power : new float[] {3.0F, 5.0F}) {
            helper.setBlock(INPUT, AllBlocks.EXPERIENCE_BLOCK.getDefaultState());
            var explosion = explosion(helper, power, Explosion.BlockInteraction.DESTROY);
            // Repeat the same roll (about 0.73), between the two conversion chances.
            helper.getLevel().random.setSeed(0);
            NeoForge.EVENT_BUS.post(new ExplosionEvent.Detonate(helper.getLevel(), explosion, new ArrayList<>()));
            explosion.finalizeExplosion(false);
            if (power == 3.0F) {
                helper.assertBlockPresent(Blocks.AIR, INPUT);
            } else {
                helper.assertBlockPresent(ModBlocks.GOLDEN_EXPERIENCE_BLOCK.get(), INPUT);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "steam_whistle_empty", templateNamespace = CreateSandustry.MODID,
            batch = "golden_experience_conversion")
    public static void crystalStrengthExplosionConvertsWithoutEntitySource(GameTestHelper helper) {
        // Contain the real explosion so it cannot interfere with neighbouring tests.
        for (BlockPos wall : BlockPos.betweenClosed(INPUT.offset(-1, -1, -1), INPUT.offset(1, 1, 1))) {
            if (!wall.equals(INPUT)) helper.setBlock(wall, Blocks.OBSIDIAN);
        }
        helper.setBlock(INPUT, AllBlocks.EXPERIENCE_BLOCK.getDefaultState());
        BlockPos pos = helper.absolutePos(INPUT);
        helper.getLevel().explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                6.0F, false, Level.ExplosionInteraction.BLOCK);
        helper.assertBlockPresent(ModBlocks.GOLDEN_EXPERIENCE_BLOCK.get(), INPUT);
        helper.assertTrue(GoldenExperienceConversion.conversionChance(7.0F) == 1.0F,
                "Explosions stronger than an End Crystal must stay capped at 100%");
        helper.succeed();
    }

    @GameTest(template = "steam_whistle_empty", templateNamespace = CreateSandustry.MODID,
            batch = "golden_experience_conversion")
    public static void duplicateBlastPositionsCannotDestroySuccessfulConversion(GameTestHelper helper) {
        helper.setBlock(INPUT, AllBlocks.EXPERIENCE_BLOCK.getDefaultState());
        var explosion = explosion(helper, 6.0F, Explosion.BlockInteraction.DESTROY);
        explosion.getToBlow().add(helper.absolutePos(INPUT));
        NeoForge.EVENT_BUS.post(new ExplosionEvent.Detonate(helper.getLevel(), explosion, new ArrayList<>()));
        explosion.finalizeExplosion(false);
        helper.assertBlockPresent(ModBlocks.GOLDEN_EXPERIENCE_BLOCK.get(), INPUT);
        helper.succeed();
    }

    @GameTest(template = "steam_whistle_empty", templateNamespace = CreateSandustry.MODID,
            batch = "golden_experience_conversion")
    public static void nonDestructiveExplosionLeavesExperienceIntact(GameTestHelper helper) {
        helper.setBlock(INPUT, AllBlocks.EXPERIENCE_BLOCK.getDefaultState());
        var explosion = explosion(helper, 6.0F, Explosion.BlockInteraction.KEEP);
        NeoForge.EVENT_BUS.post(new ExplosionEvent.Detonate(helper.getLevel(), explosion, new ArrayList<>()));
        explosion.finalizeExplosion(false);
        helper.assertBlockPresent(AllBlocks.EXPERIENCE_BLOCK.get(), INPUT);
        helper.succeed();
    }

    private static Explosion explosion(GameTestHelper helper, float power, Explosion.BlockInteraction interaction) {
        BlockPos pos = helper.absolutePos(INPUT);
        return new Explosion(helper.getLevel(), null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                power, false, interaction, List.of(pos));
    }
}
