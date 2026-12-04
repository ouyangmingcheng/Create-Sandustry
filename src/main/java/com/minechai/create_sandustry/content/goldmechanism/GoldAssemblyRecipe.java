package com.minechai.create_sandustry.content.goldmechanism;

import java.util.ArrayList;
import java.util.List;
import com.minechai.create_sandustry.registry.ModItems;
import com.minechai.create_sandustry.registry.ModRecipeTypes;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.deployer.DeployerApplicationRecipe;
import com.simibubi.create.content.kinetics.deployer.ItemApplicationRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;

public final class GoldAssemblyRecipe extends SequencedAssemblyRecipe {
    private List<Integer> order = List.of();

    public GoldAssemblyRecipe() {
        super(AllRecipeTypes.SEQUENCED_ASSEMBLY.getSerializer());
        ingredient = GoldParts.material(0);
        transitionalItem = new ProcessingOutput(ModItems.INCOMPLETE_GOLD_MECHANISM.toStack(), 1);
        resultPool.add(new ProcessingOutput(ModItems.GOLD_MECHANISM.toStack(), 1));
        loops = 1;
    }

    void bind(GoldAssemblyOrder saved) {
        if (order.equals(saved.values)) return;
        var steps = new ArrayList<SequencedRecipe<?>>(10);
        for (int i = 0; i < 10; i++) {
            int required = i == 0 ? 0 : saved.values.get(i - 1);
            var deploying = new ItemApplicationRecipe.Builder<>(DeployerApplicationRecipe::new, GoldParts.ASSEMBLY)
                    .require(i == 0 ? ingredient : Ingredient.of(ModItems.INCOMPLETE_GOLD_MECHANISM.get()))
                    .require(GoldParts.material(required))
                    .output(ModItems.INCOMPLETE_GOLD_MECHANISM.get())
                    .build();
            steps.add(new SequencedRecipe<>(deploying));
        }
        sequence = List.copyOf(steps);
        order = saved.values;
    }

    public int requiredAt(int step) {
        return step == 0 ? 0 : order.get(step - 1);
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
            return StreamCodec.of((buf, recipe) -> {
                buf.writeVarIntArray(recipe.order.stream().mapToInt(Integer::intValue).toArray());
            }, buf -> {
                int[] values = buf.readVarIntArray(9);
                var recipe = new GoldAssemblyRecipe();
                if (values.length > 0) recipe.bind(new GoldAssemblyOrder(java.util.Arrays.stream(values).boxed().toList()));
                return recipe;
            });
        }
    }
}
