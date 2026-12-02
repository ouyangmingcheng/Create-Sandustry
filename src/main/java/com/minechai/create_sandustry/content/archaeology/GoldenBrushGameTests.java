package com.minechai.create_sandustry.content.archaeology;

import com.minechai.create_sandustry.CreateSandustry;
import com.minechai.create_sandustry.registry.ModBlocks;
import com.minechai.create_sandustry.registry.ModDataComponents;
import com.minechai.create_sandustry.registry.ModItems;
import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BrushItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CreateSandustry.MODID)
@PrefixGameTestTemplate(false)
public final class GoldenBrushGameTests {
    @GameTest(template = "steam_whistle_empty", templateNamespace = CreateSandustry.MODID)
    public static void deployerCanEvolveAndUseGoldenBrush(GameTestHelper helper) {
        var player = new DeployerFakePlayer(helper.getLevel(), null);
        ItemStack brush = Items.BRUSH.getDefaultInstance();
        brush.set(ModDataComponents.BRUSH_ARCHAEOLOGY_COUNT.get(), GoldenBrushes.USES_REQUIRED - 1);
        brush.setDamageValue(brush.getMaxDamage() - 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, brush);
        BlockPos pos = placeBlock(helper, Blocks.SUSPICIOUS_SAND, false);
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
        brush.getItem().useOn(context);
        helper.assertTrue(player.getMainHandItem().is(ModItems.GOLDEN_BRUSH.get())
                        && player.getMainHandItem().getDamageValue() == 0
                        && player.getInventory().countItem(Items.DIAMOND) == 1,
                "The deployer's hundredth excavation must evolve its held brush and keep its archaeology reward");
        placeBlock(helper, Blocks.SUSPICIOUS_SAND, false);
        context = new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
        player.getMainHandItem().getItem().useOn(context);
        helper.assertTrue(player.getMainHandItem().isEmpty() && helper.getLevel().getBlockState(pos).is(Blocks.GOLD_BLOCK)
                        && player.getInventory().countItem(Items.DIAMOND) == 2,
                "The deployer must complete golden archaeology once, capture the loot, turn the block to gold and break its brush");
        helper.succeed();
    }

    @GameTest(template = "steam_whistle_empty", templateNamespace = CreateSandustry.MODID)
    public static void ordinaryBrushEvolvesAfterOneHundredCompletedExcavations(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack brush = Items.BRUSH.getDefaultInstance();
        Component name = Component.literal("Archaeologist's brush");
        brush.set(DataComponents.CUSTOM_NAME, name);
        player.setItemInHand(InteractionHand.MAIN_HAND, brush);
        for (int completed = 1; completed < GoldenBrushes.USES_REQUIRED; completed++) {
            brush.setDamageValue(0);
            brushBlock(helper, player, InteractionHand.MAIN_HAND, Blocks.SUSPICIOUS_SAND, true);
            helper.assertTrue(player.getMainHandItem() == brush
                    && brush.getOrDefault(ModDataComponents.BRUSH_ARCHAEOLOGY_COUNT.get(), 0) == completed,
                    "Each completed excavation must advance this brush once");
        }
        CompoundTag saved = (CompoundTag) brush.save(helper.getLevel().registryAccess());
        brush = ItemStack.parseOptional(helper.getLevel().registryAccess(), saved);
        helper.assertTrue(brush.getOrDefault(ModDataComponents.BRUSH_ARCHAEOLOGY_COUNT.get(), 0) == 99,
                "Brush progress must survive saving and loading");
        brush.setDamageValue(brush.getMaxDamage() - 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, brush);
        BlockPos pos = brushBlock(helper, player, InteractionHand.MAIN_HAND, Blocks.SUSPICIOUS_GRAVEL, true);
        ItemStack golden = player.getMainHandItem();
        helper.assertTrue(golden.is(ModItems.GOLDEN_BRUSH.get()) && golden.getMaxDamage() == 1
                        && golden.getDamageValue() == 0 && golden.getHoverName().equals(name)
                        && !golden.has(ModDataComponents.BRUSH_ARCHAEOLOGY_COUNT.get()),
                "The hundredth completion must evolve even on the old brush's final durability point");
        helper.assertTrue(helper.getLevel().getBlockState(pos).is(Blocks.GRAVEL),
                "The ordinary brush's final excavation still uses its normal block transformation");
        helper.succeed();
    }

    @GameTest(template = "steam_whistle_empty", templateNamespace = CreateSandustry.MODID)
    public static void partialBrushingDoesNotCountOrDamageTool(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack brush = Items.BRUSH.getDefaultInstance();
        player.setItemInHand(InteractionHand.MAIN_HAND, brush);
        brushBlock(helper, player, InteractionHand.MAIN_HAND, Blocks.SUSPICIOUS_SAND, false);
        helper.assertTrue(!brush.has(ModDataComponents.BRUSH_ARCHAEOLOGY_COUNT.get()) && brush.getDamageValue() == 0,
                "A partial brushing stroke must not count as completed archaeology or consume durability");
        helper.succeed();
    }

    @GameTest(template = "steam_whistle_empty", templateNamespace = CreateSandustry.MODID)
    public static void goldenBrushTurnsExcavatedBlocksToGoldAndBreaks(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (Block block : new Block[] {Blocks.SUSPICIOUS_SAND, Blocks.SUSPICIOUS_GRAVEL, ModBlocks.CAT_LITTER.get()}) {
            ItemStack brush = ModItems.GOLDEN_BRUSH.toStack();
            player.setItemInHand(InteractionHand.OFF_HAND, brush);
            ItemStack mainHand = Items.BRUSH.getDefaultInstance();
            player.setItemInHand(InteractionHand.MAIN_HAND, mainHand);
            BlockPos pos = brushBlock(helper, player, InteractionHand.OFF_HAND, block, true);
            helper.assertTrue(helper.getLevel().getBlockState(pos).is(Blocks.GOLD_BLOCK)
                            && helper.getLevel().getBlockEntity(pos) == null,
                    "A completed golden-brush excavation must leave a gold block, got "
                            + helper.getLevel().getBlockState(pos) + " with offhand " + player.getOffhandItem());
            helper.assertTrue(player.getOffhandItem().isEmpty() && player.getMainHandItem() == mainHand,
                    "The one-durability golden brush must break in the correct hand");
            var drops = helper.getLevel().getEntities(EntityType.ITEM, new AABB(pos).inflate(2),
                    entity -> entity.getItem().is(Items.DIAMOND));
            helper.assertTrue(!drops.isEmpty(), "The normal archaeology reward must still be dropped");
        }
        helper.succeed();
    }

    private static BlockPos brushBlock(GameTestHelper helper, Player player, InteractionHand hand, Block block, boolean finish) {
        BlockPos pos = placeBlock(helper, block, finish);
        var level = helper.getLevel();
        for (int height = 1; height <= 3; height++) {
            level.setBlockAndUpdate(pos.above(height), Blocks.AIR.defaultBlockState());
        }
        player.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(pos));
        player.xRotO = player.getXRot();
        player.yRotO = player.getYRot();
        player.startUsingItem(hand);
        ItemStack brush = player.getItemInHand(hand);
        var hit = ProjectileUtil.getHitResultOnViewVector(player, target -> !target.isSpectator() && target.isPickable(),
                player.blockInteractionRange());
        helper.assertTrue(hit instanceof BlockHitResult blockHit && blockHit.getBlockPos().equals(pos),
                "Test brush must aim at its archaeology block, got " + hit.getType() + " " + hit.getLocation()
                        + ", expected " + pos + ", eye " + player.getEyePosition() + ", view " + player.getViewVector(0)
                        + ", range " + player.blockInteractionRange());
        ((BrushItem) brush.getItem()).onUseTick(level, player, brush, 196);
        player.stopUsingItem();
        return pos;
    }

    private static BlockPos placeBlock(GameTestHelper helper, Block block, boolean finish) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        var level = helper.getLevel();
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        BrushableBlockEntity entity = (BrushableBlockEntity) level.getBlockEntity(pos);
        CompoundTag data = new CompoundTag();
        data.put("item", Items.DIAMOND.getDefaultInstance().save(level.registryAccess()));
        entity.loadWithComponents(data, level.registryAccess());
        ((BrushProgressAccess) entity).createsandustry$setBrushCount(finish ? 9 : 0);
        return pos;
    }
}
