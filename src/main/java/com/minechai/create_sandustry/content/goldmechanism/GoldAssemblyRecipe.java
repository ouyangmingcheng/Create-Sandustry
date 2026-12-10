package com.minechai.create_sandustry.content.goldmechanism;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.minechai.create_sandustry.registry.ModDataComponents;
import com.minechai.create_sandustry.registry.ModItems;
import com.minechai.create_sandustry.registry.ModRecipeTypes;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.deployer.DeployerApplicationRecipe;
import com.simibubi.create.content.kinetics.deployer.ItemApplicationRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.items.wrapper.RecipeWrapper;
import org.jetbrains.annotations.Nullable;

public final class GoldAssemblyRecipe extends SequencedAssemblyRecipe {
    private @Nullable GoldAssemblyPlan plan;

    public GoldAssemblyRecipe() {
        super(AllRecipeTypes.SEQUENCED_ASSEMBLY.getSerializer());
        ingredient = Ingredient.of(GoldParts.stack(0).getItem());
        transitionalItem = new ProcessingOutput(ModItems.INCOMPLETE_GOLD_MECHANISM.toStack(), 1);
        resultPool.add(new ProcessingOutput(ModItems.GOLD_MECHANISM.toStack(), 1));
        loops = 1;
    }

    void bind(GoldAssemblyPlan plan) {
        var steps = new ArrayList<SequencedRecipe<?>>(10);
        for (int i = 0; i < 10; i++) {
            int step = i;
            var deploying = new ItemApplicationRecipe.Builder<>(
                    params -> new DeployerApplicationRecipe(params) {
                        @Override
                        public boolean matches(RecipeWrapper input, Level level) {
                            return plan.progress(input.getItem(0)) == step && plan.acceptsMaterial(input.getItem(1), step);
                        }
                    }, GoldParts.ASSEMBLY)
                    .require(step == 0 ? ingredient : Ingredient.of(ModItems.INCOMPLETE_GOLD_MECHANISM.get()))
                    .require(step == 0 ? ingredient : DataComponentIngredient.of(false, plan.material(step)))
                    .output(ModItems.INCOMPLETE_GOLD_MECHANISM.get())
                    .build();
            steps.add(new SequencedRecipe<>(deploying));
        }
        sequence = List.copyOf(steps);
        this.plan = plan;
    }

    public boolean isBound() {
        return plan != null;
    }

    public GoldAssemblyPlan plan() {
        if (plan == null) throw new IllegalStateException("Gold assembly order is not bound");
        return plan;
    }

    public int requiredAt(int step) {
        return plan().requiredAt(step);
    }

    public void stampProgress(ItemStack stack) {
        var progress = stack.get(AllDataComponents.SEQUENCED_ASSEMBLY);
        if (progress != null) {
            stack.set(ModDataComponents.GOLD_PART_VALUE, progress.step());
            GoldParts.bind(stack, plan().binding(0));
        }
    }

    public static Optional<GoldAssemblyRecipe> find(@Nullable Level level) {
        if (level == null) return Optional.empty();
        return level.getRecipeManager().byKey(GoldParts.ASSEMBLY)
                .flatMap(holder -> holder.value() instanceof GoldAssemblyRecipe recipe && recipe.isBound()
                        ? Optional.of(recipe) : Optional.empty());
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeTypes.GOLD_ASSEMBLY.get();
    }

    public static final class Serializer implements RecipeSerializer<GoldAssemblyRecipe> {
        @Override
        public MapCodec<GoldAssemblyRecipe> codec() {
            return MapCodec.unit(GoldAssemblyRecipe::new);
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, GoldAssemblyRecipe> streamCodec() {
            return GoldAssemblyPlan.STREAM_CODEC.map(plan -> {
                var recipe = new GoldAssemblyRecipe();
                recipe.bind(plan);
                return recipe;
            }, GoldAssemblyRecipe::plan);
        }
    }
}
