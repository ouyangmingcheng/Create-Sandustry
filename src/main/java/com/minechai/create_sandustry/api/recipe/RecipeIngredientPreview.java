package com.minechai.create_sandustry.api.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;

/**
 * Selects input items for recipe animations without depending on JEI or client classes.
 * Returned stacks are independent, single-item display copies, retaining components.
 * Nothing is cached, so newly loaded recipes and ingredient tags are read directly.
 */
public final class RecipeIngredientPreview {
    /** One complete two-second bounce before changing ingredient alternatives. */
    public static final int VARIANT_DISPLAY_TICKS = 40;

    private RecipeIngredientPreview() {}

    /** Selects the recipe's first item ingredient, or EMPTY when it has none. */
    public static ItemStack firstInput(Recipe<?> recipe, double renderTicks) {
        return firstInput(recipe, ItemStack.EMPTY, renderTicks);
    }

    /**
     * Prefers a matching displayed input (for example JEI's currently visible slot).
     * Otherwise cycles through the first ingredient's alternatives every 40 ticks.
     */
    public static ItemStack firstInput(Recipe<?> recipe, ItemStack displayedInput, double renderTicks) {
        var inputs = recipe.getIngredients();
        return inputs.isEmpty() ? ItemStack.EMPTY : ingredient(inputs.getFirst(), displayedInput, renderTicks);
    }

    /** Selects a particular ingredient, including a non-first input of a recipe. */
    public static ItemStack ingredient(Ingredient ingredient, double renderTicks) {
        return ingredient(ingredient, ItemStack.EMPTY, renderTicks);
    }

    /**
     * Uses the displayed input only if it matches this ingredient; otherwise selects
     * a rotating ingredient alternative. Empty ingredients yield EMPTY. Invalid clocks
     * select the first alternative, and negative clocks wrap around deterministically.
     */
    public static ItemStack ingredient(Ingredient ingredient, ItemStack displayedInput, double renderTicks) {
        if (!displayedInput.isEmpty() && ingredient.test(displayedInput)) {
            return displayedInput.copyWithCount(1);
        }
        ItemStack[] alternatives = ingredient.getItems();
        if (alternatives.length == 0) return ItemStack.EMPTY;
        double ticks = Double.isFinite(renderTicks) ? renderTicks : 0;
        long cycle = (long) Math.floor(ticks / VARIANT_DISPLAY_TICKS);
        int index = (int) Math.floorMod(cycle, (long) alternatives.length);
        return alternatives[index].copyWithCount(1);
    }
}
