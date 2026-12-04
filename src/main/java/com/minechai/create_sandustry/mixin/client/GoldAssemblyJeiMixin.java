package com.minechai.create_sandustry.mixin.client;

import java.util.List;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.minechai.create_sandustry.compat.jei.GoldAssemblyPages;
import com.minechai.create_sandustry.content.goldmechanism.GoldAssemblyRecipe;
import com.simibubi.create.compat.jei.category.CreateRecipeCategory;
import com.simibubi.create.compat.jei.category.SequencedAssemblyCategory;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Keep all of Create's recipe slots and let JEI paginate the ten machine steps. */
@Pseudo
@Mixin(value = SequencedAssemblyCategory.class, remap = false)
public abstract class GoldAssemblyJeiMixin extends CreateRecipeCategory<SequencedAssemblyRecipe> {
    protected GoldAssemblyJeiMixin(Info<SequencedAssemblyRecipe> info) {
        super(info);
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, RecipeHolder<SequencedAssemblyRecipe> holder,
                                   IFocusGroup focuses) {
        super.createRecipeExtras(builder, holder, focuses);
        if (holder.value() instanceof GoldAssemblyRecipe gold && gold.getSequence().size() == 10) {
            var inputs = builder.getRecipeSlots().getSlots(RecipeIngredientRole.INPUT);
            var steps = List.copyOf(inputs.subList(1, inputs.size()));
            var pages = new GoldAssemblyPages(gold, steps);
            builder.addSlottedWidget(pages, steps);
            builder.addInputHandler(pages);
        }
    }

    @ModifyExpressionValue(method = {"draw", "getTooltipStrings"},
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/processing/sequenced/SequencedAssemblyRecipe;"
                    + "getSequence()Ljava/util/List;"), require = 4)
    private List<SequencedRecipe<?>> createsandustry$drawStepsInWidget(List<SequencedRecipe<?>> steps,
            @Local(argsOnly = true) SequencedAssemblyRecipe recipe) {
        return recipe instanceof GoldAssemblyRecipe ? List.of() : steps;
    }
}
