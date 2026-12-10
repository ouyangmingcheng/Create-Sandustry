package com.minechai.create_sandustry.mixin.client;

import com.minechai.create_sandustry.content.goldmechanism.GoldArithmeticRecipe;
import com.simibubi.create.compat.jei.category.MechanicalCraftingCategory;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.CraftingRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(value = MechanicalCraftingCategory.class, remap = false)
public abstract class GoldArithmeticJeiMixin {
    @Inject(method = "draw(Lnet/minecraft/world/item/crafting/CraftingRecipe;Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;"
            + "Lnet/minecraft/client/gui/GuiGraphics;DD)V", at = @At("RETURN"))
    private void createsandustry$operationLabel(CraftingRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics,
                                               double mouseX, double mouseY, CallbackInfo ci) {
        if (recipe instanceof GoldArithmeticRecipe math) {
            String operation = math.getWidth() == 2 ? "addition" : "subtraction";
            graphics.drawString(Minecraft.getInstance().font, Component.translatable(
                    "tooltip.createsandustry.gold_part." + operation), 3, 3, 0x555555, false);
        }
    }
}
