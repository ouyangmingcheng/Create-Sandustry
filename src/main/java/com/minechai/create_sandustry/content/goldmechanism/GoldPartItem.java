package com.minechai.create_sandustry.content.goldmechanism;

import java.util.List;

import com.minechai.create_sandustry.content.goldmechanism.client.GoldPartDisplay;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.fml.loading.FMLEnvironment;

public final class GoldPartItem extends SequencedAssemblyItem {
    public GoldPartItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return FMLEnvironment.dist.isClient() && GoldPartDisplay.hasActiveProgress(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        int value = GoldParts.value(stack);
        if (value < 1) return;
        lines.add(Component.translatable("tooltip.createsandustry.gold_part.value", value).withStyle(ChatFormatting.GOLD));
        if (GoldParts.isInstallationPart(stack)) {
            int target = GoldParts.binding(stack).targetStep();
            lines.add(Component.translatable("tooltip.createsandustry.gold_part.target", target * 10, (target + 1) * 10)
                    .withStyle(ChatFormatting.AQUA));
            lines.add(Component.translatable("tooltip.createsandustry.gold_part.material").withStyle(ChatFormatting.GRAY));
        } else if (!GoldParts.hasAssemblyRecord(stack)) {
            lines.add(Component.translatable("tooltip.createsandustry.gold_part.obsolete").withStyle(ChatFormatting.RED));
        }
    }
}
