package com.minechai.create_sandustry.compat.kaleidoscope.client;

import com.github.ysbbbbbb.kaleidoscopecookery.item.KitchenShovelItem;
import com.minechai.create_sandustry.CreateSandustry;
import com.minechai.create_sandustry.compat.kaleidoscope.CookeryKitchenShovels;
import com.simibubi.create.foundation.item.ItemDescription;
import net.createmod.catnip.lang.FontHelper.Palette;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = CreateSandustry.MODID, value = Dist.CLIENT)
public final class GoldenKitchenShovelTooltip {
    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        var goldenShovel = CookeryKitchenShovels.GOLDEN_KITCHEN_SHOVEL;
        ItemStack stack = event.getItemStack();
        if (!goldenShovel.isBound() || !stack.is(goldenShovel.get())) {
            return;
        }

        String key = stack.getItem().getDescriptionId() + ".tooltip.";
        ItemDescription.Builder description = new ItemDescription.Builder(Palette.STANDARD_CREATE)
                .addSummary(I18n.get(key + "summary"));
        if (KitchenShovelItem.hasOil(stack)) {
            description.addSummary(I18n.get(key + "has_oil"));
        }
        event.getToolTip().addAll(1, description.build().getCurrentLines());
    }

    private GoldenKitchenShovelTooltip() {}
}
