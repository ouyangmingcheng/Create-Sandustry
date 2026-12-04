package com.minechai.create_sandustry.mixin.client;

import com.minechai.create_sandustry.content.goldmechanism.GoldArithmeticRecipe;
import com.minechai.create_sandustry.content.goldmechanism.GoldParts;
import com.simibubi.create.compat.jei.category.MechanicalCraftingCategory;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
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
    @Inject(method = "setRecipe(Lmezz/jei/api/gui/builder/IRecipeLayoutBuilder;Lnet/minecraft/world/item/crafting/CraftingRecipe;Lmezz/jei/api/recipe/IFocusGroup;)V",
            at = @At("HEAD"), cancellable = true)
    private void createsandustry$linkedExamples(IRecipeLayoutBuilder builder, CraftingRecipe recipe, IFocusGroup focuses,
                                               CallbackInfo ci) {
        if (!(recipe instanceof GoldArithmeticRecipe math)) return;
        ci.cancel();
        int x = MechanicalCraftingCategory.getXPadding(recipe) + 1;
        int y = MechanicalCraftingCategory.getYPadding(recipe) + 1;
        boolean horizontal = math.getWidth() == 2;
        var a = builder.addSlot(RecipeIngredientRole.INPUT, x, y);
        var b = builder.addSlot(RecipeIngredientRole.INPUT, horizontal ? x + 19 : x, horizontal ? y : y + 19);
        var result = builder.addSlot(RecipeIngredientRole.OUTPUT, 134, 81);
        for (int left = 0; left < 10; left++) {
            for (int right = 0; right < 10; right++) {
                a.addItemStack(GoldParts.stack(left));
                b.addItemStack(GoldParts.stack(right));
                result.addItemStack(GoldParts.stack(math.result(left, right)));
            }
        }
        builder.createFocusLink(a, b, result);
    }

    @Inject(method = "draw(Lnet/minecraft/world/item/crafting/CraftingRecipe;Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;Lnet/minecraft/client/gui/GuiGraphics;DD)V",
            at = @At("RETURN"))
    private void createsandustry$operationLabel(CraftingRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics,
                                               double mouseX, double mouseY, CallbackInfo ci) {
        if (recipe instanceof GoldArithmeticRecipe math) {
            String operation = math.getWidth() == 2 ? "addition" : "subtraction";
            graphics.drawString(Minecraft.getInstance().font, Component.translatable(
                    "tooltip.createsandustry.gold_part." + operation), 3, 3, 0x555555, false);
        }
    }
}
