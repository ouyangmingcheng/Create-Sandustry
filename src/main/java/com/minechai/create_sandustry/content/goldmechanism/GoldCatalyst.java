package com.minechai.create_sandustry.content.goldmechanism;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.minechai.create_sandustry.CreateSandustry;
import com.minechai.create_sandustry.registry.ModItems;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.deployer.DeployerApplicationRecipe;
import com.simibubi.create.content.kinetics.deployer.DeployerRecipeSearchEvent;
import com.simibubi.create.content.kinetics.deployer.ItemApplicationRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe.SequencedAssembly;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

public final class GoldCatalyst {
    public static final ResourceLocation PRECISION_ASSEMBLY =
            ResourceLocation.fromNamespaceAndPath("create", "sequenced_assembly/precision_mechanism");
    private static final ResourceLocation DEPLOYING_ID =
            ResourceLocation.fromNamespaceAndPath(CreateSandustry.MODID, "deploying/gold_mechanism_catalyst");
    private static final int PRIORITY = 1000;

    public static void onRecipeSearch(DeployerRecipeSearchEvent event) {
        var level = event.getBlockEntity().getLevel();
        var inputs = event.getInventory();
        if (level == null || !inputs.getItem(1).is(ModItems.GOLD_MECHANISM)) return;

        ItemStack work = inputs.getItem(0);
        var progress = work.get(AllDataComponents.SEQUENCED_ASSEMBLY);
        if (progress == null || progress.step() < 1 || isGoldPart(work)) return;
        event.addRecipe(() -> level.getRecipeManager().byKey(progress.id()).flatMap(holder -> {
            if (!(holder.value() instanceof SequencedAssemblyRecipe recipe)
                    || progress.step() >= totalSteps(recipe) || !work.is(recipe.getTransitionalItem().getItem())) {
                return Optional.empty();
            }
            ItemStack output = finishedResult(holder.id(), recipe, level.registryAccess());
            return output.isEmpty() ? Optional.empty()
                    : Optional.of(deployingRecipe(holder.id(), Ingredient.of(work.getItem()), output));
        }), PRIORITY);
    }

    public static List<RecipeHolder<DeployerApplicationRecipe>> displays(RecipeManager recipes, HolderLookup.Provider registries) {
        List<RecipeHolder<SequencedAssemblyRecipe>> assemblies = recipes.getAllRecipesFor(AllRecipeTypes.SEQUENCED_ASSEMBLY.getType());
        List<RecipeHolder<DeployerApplicationRecipe>> displays = new ArrayList<>();
        for (var holder : assemblies) {
            var recipe = holder.value();
            long total = totalSteps(recipe);
            ItemStack output = finishedResult(holder.id(), recipe, registries);
            if (total <= 1 || output.isEmpty()) continue;
            ItemStack work = recipe.getTransitionalItem().copyWithCount(1);
            work.set(AllDataComponents.SEQUENCED_ASSEMBLY, new SequencedAssembly(holder.id(), 1, 1f / total));
            displays.add(deployingRecipe(holder.id(), DataComponentIngredient.of(false, work), output));
        }
        return displays;
    }

    private static ItemStack finishedResult(ResourceLocation id, SequencedAssemblyRecipe assembly,
                                            HolderLookup.Provider registries) {
        if (id.equals(GoldParts.ASSEMBLY) || assembly instanceof GoldAssemblyRecipe || assembly.resultPool.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack work = assembly.getTransitionalItem();
        if (work.isEmpty() || isGoldPart(work)) return ItemStack.EMPTY;
        // Create exposes the first weighted result as the main output in its recipe viewer.
        ItemStack result = assembly.getResultItem(registries).copy();
        if (result.isEmpty() || isGoldPart(result)) return ItemStack.EMPTY;
        result.remove(AllDataComponents.SEQUENCED_ASSEMBLY);
        return result;
    }

    private static long totalSteps(SequencedAssemblyRecipe assembly) {
        return (long) assembly.getSequence().size() * assembly.getLoops();
    }

    private static boolean isGoldPart(ItemStack stack) {
        return stack.is(ModItems.GOLD_MECHANISM) || stack.is(ModItems.INCOMPLETE_GOLD_MECHANISM);
    }

    private static RecipeHolder<DeployerApplicationRecipe> deployingRecipe(ResourceLocation assemblyId,
                                                                          Ingredient input, ItemStack output) {
        var id = assemblyId.equals(PRECISION_ASSEMBLY) ? DEPLOYING_ID
                : DEPLOYING_ID.withSuffix("/" + assemblyId.getNamespace() + "/" + assemblyId.getPath());
        var recipe = new ItemApplicationRecipe.Builder<>(DeployerApplicationRecipe::new, id)
                .require(input)
                .require(ModItems.GOLD_MECHANISM.get())
                .output(output)
                .toolNotConsumed()
                .build();
        return new RecipeHolder<>(id, recipe);
    }

    private GoldCatalyst() {}
}
