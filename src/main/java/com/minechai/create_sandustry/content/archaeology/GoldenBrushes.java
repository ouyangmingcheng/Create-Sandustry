package com.minechai.create_sandustry.content.archaeology;

import com.minechai.create_sandustry.registry.ModDataComponents;
import com.minechai.create_sandustry.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

public final class GoldenBrushes {
    public static final int USES_REQUIRED = 100;

    /** Called once after loot and the normal block transformation have completed. */
    public static void finishBrushing(ServerLevel level, BlockPos pos, Player player, ItemStack brush, EquipmentSlot slot) {
        if (brush.is(ModItems.GOLDEN_BRUSH.get())) {
            level.setBlockAndUpdate(pos, Blocks.GOLD_BLOCK.defaultBlockState());
        } else if (brush.is(Items.BRUSH)) {
            int count = Math.min(USES_REQUIRED, brush.getOrDefault(ModDataComponents.BRUSH_ARCHAEOLOGY_COUNT.get(), 0) + 1);
            if (count == USES_REQUIRED) {
                ItemStack golden = brush.transmuteCopy(ModItems.GOLDEN_BRUSH.get(), 1);
                golden.remove(ModDataComponents.BRUSH_ARCHAEOLOGY_COUNT.get());
                golden.set(DataComponents.MAX_DAMAGE, 1);
                golden.setDamageValue(0);
                player.setItemSlot(slot, golden);
                player.displayClientMessage(Component.translatable("message.createsandustry.golden_brush.evolved")
                        .withStyle(ChatFormatting.GOLD), true);
                return;
            }
            brush.set(ModDataComponents.BRUSH_ARCHAEOLOGY_COUNT.get(), count);
        }
        brush.hurtAndBreak(1, player, slot);
    }

    private GoldenBrushes() {}
}
