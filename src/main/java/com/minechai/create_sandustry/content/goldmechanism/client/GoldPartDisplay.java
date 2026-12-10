package com.minechai.create_sandustry.content.goldmechanism.client;

import com.minechai.create_sandustry.content.goldmechanism.GoldAssemblyRecipe;
import com.minechai.create_sandustry.content.goldmechanism.GoldParts;
import com.minechai.create_sandustry.registry.ModDataComponents;
import com.minechai.create_sandustry.registry.ModItems;
import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.TooltipModifier;
import net.createmod.catnip.lang.FontHelper.Palette;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

public final class GoldPartDisplay {
    public static void register(IEventBus bus) {
        bus.addListener(FMLClientSetupEvent.class, event -> event.enqueueWork(() -> {
            ItemProperties.register(ModItems.INCOMPLETE_GOLD_MECHANISM.get(), ModDataComponents.GOLD_PART_VALUE.getId(),
                    (stack, level, entity, seed) -> GoldParts.value(stack) / 10f);
            var goldMechanism = ModItems.GOLD_MECHANISM.get();
            TooltipModifier.REGISTRY.register(goldMechanism, new ItemDescription.Modifier(goldMechanism, Palette.STANDARD_CREATE));
        }));
        bus.addListener(RegisterItemDecorationsEvent.class, event ->
                event.register(ModItems.INCOMPLETE_GOLD_MECHANISM.get(), (graphics, font, stack, x, y) -> {
                    int value = GoldParts.value(stack);
                    if (value < 1) return false;
                    var pose = graphics.pose();
                    pose.pushPose();
                    pose.translate(x + 1, y, 220);
                    pose.scale(.75f, .75f, 1);
                    graphics.drawString(font, Integer.toString(value), 0, 0, 0xFFFFCC55, true);
                    pose.popPose();
                    return false;
                }));
        NeoForge.EVENT_BUS.addListener(GoldPartDisplay::nextMaterial);
    }

    public static boolean hasActiveProgress(ItemStack stack) {
        return GoldParts.recordedProgress(stack) > 0 && GoldAssemblyRecipe.find(Minecraft.getInstance().level)
                .map(recipe -> recipe.plan().progress(stack) > 0).orElse(false);
    }

    private static void nextMaterial(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (!stack.is(ModItems.INCOMPLETE_GOLD_MECHANISM)) return;
        GoldAssemblyRecipe.find(Minecraft.getInstance().level).ifPresent(recipe -> {
            int step = recipe.plan().progress(stack);
            if (step > 0) {
                event.getToolTip().add(Component.translatable("tooltip.createsandustry.gold_part.workpiece")
                        .withStyle(ChatFormatting.GRAY));
                event.getToolTip().add(Component.translatable("tooltip.createsandustry.gold_part.next",
                        recipe.requiredAt(step)).withStyle(ChatFormatting.AQUA));
            } else if (GoldParts.hasAssemblyRecord(stack) || (GoldParts.isInstallationPart(stack)
                    && !recipe.plan().acceptsMaterial(stack, GoldParts.binding(stack).targetStep()))) {
                event.getToolTip().add(Component.translatable("tooltip.createsandustry.gold_part.incompatible")
                        .withStyle(ChatFormatting.RED));
            }
        });
    }

    private GoldPartDisplay() {}
}
