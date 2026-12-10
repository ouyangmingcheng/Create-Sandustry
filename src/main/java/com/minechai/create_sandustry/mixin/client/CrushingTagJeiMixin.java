package com.minechai.create_sandustry.mixin.client;

import com.llamalad7.mixinextras.sugar.Local;
import com.minechai.create_sandustry.content.crushing.TagCrushingRecipe;
import com.simibubi.create.compat.jei.category.CreateRecipeCategory;
import com.simibubi.create.compat.jei.category.CrushingCategory;
import com.simibubi.create.content.kinetics.crusher.AbstractCrushingRecipe;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.createmod.catnip.layout.LayoutHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CrushingCategory.class, remap = false)
public abstract class CrushingTagJeiMixin {
    @Inject(method = "setRecipe(Lmezz/jei/api/gui/builder/IRecipeLayoutBuilder;Lcom/simibubi/create/content/kinetics/crusher/AbstractCrushingRecipe;Lmezz/jei/api/recipe/IFocusGroup;)V",
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/compat/jei/category/CrushingCategory;layoutOutput(Lcom/simibubi/create/content/processing/recipe/StandardProcessingRecipe;)Ljava/util/List;"),
            cancellable = true)
    private void createsandustry$showTagOutput(IRecipeLayoutBuilder builder, AbstractCrushingRecipe recipe,
                                              IFocusGroup focuses, CallbackInfo ci,
                                              @Local(ordinal = 0) int xOffset, @Local(ordinal = 1) int yOffset) {
        if (!(recipe instanceof TagCrushingRecipe tagRecipe)) {
            return;
        }
        ci.cancel();
        var connection = Minecraft.getInstance().getConnection();
        List<ItemStack> candidates = connection == null ? List.of() : tagRecipe.candidates(connection.registryAccess())
                .stream().map(ItemStack::new).toList();
        LayoutHelper layout = LayoutHelper.centeredHorizontal(1, 1, 18, 18, 1);
        builder.addSlot(RecipeIngredientRole.OUTPUT, xOffset + layout.getX() + 1, yOffset + layout.getY() + 1)
                .setBackground(CreateRecipeCategory.getRenderedSlot(), -1, -1)
                .addItemStacks(candidates)
                .addRichTooltipCallback((slot, tooltip) -> {
                    tooltip.add(Component.translatable("recipe.createsandustry.tag_crushing.random_one",
                            "#" + tagRecipe.resultTag().location()));
                    if (candidates.isEmpty()) {
                        tooltip.add(Component.translatable("recipe.createsandustry.tag_crushing.empty"));
                    }
                });
    }
}
