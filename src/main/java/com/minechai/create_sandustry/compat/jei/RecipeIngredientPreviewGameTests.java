package com.minechai.create_sandustry.compat.jei;

import com.minechai.create_sandustry.CreateSandustry;
import com.minechai.create_sandustry.api.recipe.RecipeIngredientPreview;
import com.minechai.create_sandustry.content.gravity.BounceActivationRecipe;
import com.minechai.create_sandustry.content.sifting.SiftingRecipe;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;

import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CreateSandustry.MODID)
@PrefixGameTestTemplate(false)
public final class RecipeIngredientPreviewGameTests {
    private RecipeIngredientPreviewGameTests() {}

    @GameTest(template = "empty", templateNamespace = CreateSandustry.MODID, timeoutTicks = 20)
    public static void bounceAndSiftingPreviewsFollowEachRecipesInput(GameTestHelper h) {
        var firstBounce = new SequencedRecipe<>(recipe(BounceActivationRecipe::new, Ingredient.of(Items.AMETHYST_SHARD)));
        var secondBounce = new SequencedRecipe<>(recipe(BounceActivationRecipe::new, Ingredient.of(Items.GLOWSTONE_DUST)));
        var firstBelt = recipe(SiftingRecipe::new, Ingredient.of(Items.GRAVEL));
        var secondBelt = recipe(SiftingRecipe::new, Ingredient.of(Items.SAND));
        h.assertTrue(RecipeIngredientPreview.firstInput(firstBounce.getRecipe(), 0).is(Items.AMETHYST_SHARD)
                        && RecipeIngredientPreview.firstInput(secondBounce.getRecipe(), 0).is(Items.GLOWSTONE_DUST),
                "Bounce previews must follow each step's ingredient, without assuming a gravity mechanism");
        h.assertTrue(RecipeIngredientPreview.firstInput(firstBelt, 0).is(Items.GRAVEL)
                        && RecipeIngredientPreview.firstInput(secondBelt, 0).is(Items.SAND),
                "Belt previews must follow the current recipe without leaking a previous recipe's item");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = CreateSandustry.MODID, timeoutTicks = 20)
    public static void alternativeAndTaggedInputsCycleAndEmptyInputsStayEmpty(GameTestHelper h) {
        Ingredient alternatives = Ingredient.of(Items.CARROT, Items.POTATO);
        ItemStack[] candidates = alternatives.getItems();
        h.assertTrue(ItemStack.isSameItemSameComponents(RecipeIngredientPreview.ingredient(alternatives, 0), candidates[0])
                        && ItemStack.isSameItemSameComponents(RecipeIngredientPreview.ingredient(alternatives, 39.9), candidates[0])
                        && ItemStack.isSameItemSameComponents(RecipeIngredientPreview.ingredient(alternatives, 40), candidates[1])
                        && ItemStack.isSameItemSameComponents(RecipeIngredientPreview.ingredient(alternatives, 80), candidates[0]),
                "Each alternative must stay visible for one complete bounce and then cycle");
        Ingredient planks = Ingredient.of(ItemTags.PLANKS);
        ItemStack[] tagged = planks.getItems();
        h.assertTrue(tagged.length > 1, "Loaded plank tags must have multiple display alternatives");
        for (int index = 0; index < tagged.length; index++) {
            h.assertTrue(ItemStack.isSameItemSameComponents(
                            RecipeIngredientPreview.ingredient(planks, index * 40.0), tagged[index]),
                    "Tag-backed inputs must expose every matching item without registering textures");
        }
        h.assertTrue(RecipeIngredientPreview.ingredient(Ingredient.EMPTY, 0).isEmpty()
                        && RecipeIngredientPreview.ingredient(Ingredient.EMPTY, new ItemStack(Items.DIAMOND), 40).isEmpty(),
                "An empty ingredient must never invent a default animation item");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = CreateSandustry.MODID, timeoutTicks = 20)
    public static void displayedInputsKeepComponentsWithoutMutatingSlotsOrIngredientSamples(GameTestHelper h) {
        Ingredient alternatives = Ingredient.of(Items.CARROT, Items.POTATO);
        ItemStack displayed = new ItemStack(Items.POTATO, 8);
        Component name = Component.literal("JEI input component");
        displayed.set(DataComponents.CUSTOM_NAME, name);
        var beltRecipe = recipe(SiftingRecipe::new, alternatives);
        ItemStack preview = RecipeIngredientPreview.firstInput(beltRecipe, displayed, 0);
        h.assertTrue(preview.is(Items.POTATO) && preview.getCount() == 1
                        && name.equals(preview.get(DataComponents.CUSTOM_NAME)),
                "JEI's displayed matching variant must take precedence and retain model-relevant components");
        preview.setCount(32);
        preview.remove(DataComponents.CUSTOM_NAME);
        h.assertTrue(displayed.getCount() == 8 && name.equals(displayed.get(DataComponents.CUSTOM_NAME))
                        && alternatives.getItems()[0].getCount() == 1 && alternatives.getItems()[1].getCount() == 1,
                "Preview changes must not mutate JEI slots or cached ingredient samples");
        ItemStack fallback = RecipeIngredientPreview.firstInput(beltRecipe, new ItemStack(Items.DIAMOND), 40);
        h.assertTrue(ItemStack.isSameItemSameComponents(fallback, alternatives.getItems()[1]),
                "A displayed item from another recipe must fall back to this ingredient's alternatives");
        ItemStack sampleCopy = RecipeIngredientPreview.ingredient(alternatives, 0);
        sampleCopy.setCount(15);
        h.assertTrue(alternatives.getItems()[0].getCount() == 1,
                "Rotating previews must copy ingredient samples too");
        h.succeed();
    }

    private static <R extends StandardProcessingRecipe<?>> R recipe(StandardProcessingRecipe.Factory<R> factory,
                                                                    Ingredient input) {
        return new StandardProcessingRecipe.Builder<>(factory,
                ResourceLocation.fromNamespaceAndPath(CreateSandustry.MODID, "ingredient_preview_test"))
                .require(input).output(Items.GOLD_NUGGET).duration(40).build();
    }
}
