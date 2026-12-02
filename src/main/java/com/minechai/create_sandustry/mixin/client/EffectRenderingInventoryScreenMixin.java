package com.minechai.create_sandustry.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.minechai.create_sandustry.client.event.MobEffectDescriptionTooltips;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EffectRenderingInventoryScreen.class)
public abstract class EffectRenderingInventoryScreenMixin {
    @WrapOperation(method = "renderEffects", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/gui/screens/inventory/EffectRenderingInventoryScreen;renderLabels"
                    + "(Lnet/minecraft/client/gui/GuiGraphics;IILjava/lang/Iterable;)V"))
    private void createsandustry$showEffectDescription(EffectRenderingInventoryScreen<?> screen,
            GuiGraphics graphics, int renderX, int rowSpacing, Iterable<MobEffectInstance> effects,
            Operation<Void> original, @Local(argsOnly = true, ordinal = 0) int mouseX,
            @Local(argsOnly = true, ordinal = 1) int mouseY) {
        original.call(screen, graphics, renderX, rowSpacing, effects);

        // NeoForge gathers hover text in the compact layout only.
        if (mouseX < renderX || mouseX >= renderX + 120 || mouseY < screen.getGuiTop()) {
            return;
        }

        int rowTop = screen.getGuiTop();
        MobEffectInstance hovered = null;
        for (MobEffectInstance effect : effects) {
            if (mouseY < rowTop) {
                break;
            }
            if (mouseY < rowTop + 32) {
                hovered = effect;
            }
            rowTop += rowSpacing;
        }

        if (hovered != null) {
            Component description = MobEffectDescriptionTooltips.getDescription(hovered);
            if (description != null) {
                graphics.renderTooltip(Minecraft.getInstance().font, description, mouseX, mouseY);
            }
        }
    }
}
