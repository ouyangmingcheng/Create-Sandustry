package com.minechai.create_sandustry.content.goldmechanism;

import java.util.List;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class GoldPartItem extends SequencedAssemblyItem {
    public GoldPartItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return GoldParts.hasProgress(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        int value = GoldParts.value(stack);
        if (value < 1) return;
        lines.add(Component.translatable("tooltip.createsandustry.gold_part.value", value).withStyle(ChatFormatting.GOLD));
        if (!GoldParts.hasProgress(stack)) {
            lines.add(Component.translatable("tooltip.createsandustry.gold_part.no_progress").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("tooltip.createsandustry.gold_part.material").withStyle(ChatFormatting.GRAY));
        }
    }
}
