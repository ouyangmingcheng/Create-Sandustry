package com.minechai.create_sandustry.content.kineticpress;

import java.util.List;

import com.minechai.create_sandustry.mixin.SequencedAssemblyRecipeAccessor;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** An assembly step bound to one input without setting Create's shared forced-result supplier. */
record KineticPressAssembly(ResourceLocation id, SequencedAssemblyRecipe parent, KineticPressRecipe recipe,
                            ItemStack input, List<ItemStack> possibleOutputs) {
    static @Nullable KineticPressAssembly find(Level level, ItemStack input) {
        var manager = level.getRecipeManager();
        var state = input.get(AllDataComponents.SEQUENCED_ASSEMBLY);
        if (state != null) {
            var holder = manager.byKey(state.id()).orElse(null);
            if (state.step() <= 0 || holder == null || !(holder.value() instanceof SequencedAssemblyRecipe parent)
                    || !input.is(parent.getTransitionalItem().getItem())) {
                return null;
            }
            return match(state.id(), parent, input, state.step(), level.random);
        }

        List<RecipeHolder<SequencedAssemblyRecipe>> assemblies =
                manager.getAllRecipesFor(AllRecipeTypes.SEQUENCED_ASSEMBLY.getType());
        for (var holder : assemblies) {
            if (!holder.value().getIngredient().test(input)) {
                continue;
            }
            KineticPressAssembly assembly = match(holder.id(), holder.value(), input, 0, level.random);
            if (assembly != null) {
                return assembly;
            }
        }
        return null;
    }

    private static @Nullable KineticPressAssembly match(ResourceLocation id, SequencedAssemblyRecipe parent,
                                                       ItemStack input, int step, RandomSource random) {
        var sequence = parent.getSequence();
        long totalSteps = (long) sequence.size() * parent.getLoops();
        if (step >= totalSteps || totalSteps > Integer.MAX_VALUE
                || !(sequence.get(step % sequence.size()).getRecipe() instanceof KineticPressRecipe press)) {
            return null;
        }

        // An intermediate result is deterministic. The final step instead reserves
        // space for each possible weighted output before it rolls one of them.
        List<ItemStack> possibleOutputs = step + 1 < totalSteps
                ? List.of(advance(parent, id, input, random))
                : parent.resultPool.stream()
                        .filter(output -> output.getChance() > 0)
                        .map(ProcessingOutput::getStack)
                        .toList();
        return possibleOutputs.isEmpty() || possibleOutputs.stream().anyMatch(ItemStack::isEmpty)
                ? null : new KineticPressAssembly(id, parent, press, input, possibleOutputs);
    }

    ItemStack advance(RandomSource random) {
        return advance(parent, id, input, random);
    }

    private static ItemStack advance(SequencedAssemblyRecipe parent, ResourceLocation id,
                                     ItemStack input, RandomSource random) {
        return ((SequencedAssemblyRecipeAccessor) parent).createsandustry$advance(id, input, random);
    }
}
