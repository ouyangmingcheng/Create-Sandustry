package com.minechai.create_sandustry.content.goldmechanism;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.minechai.create_sandustry.CreateSandustry;
import com.minechai.create_sandustry.content.goldmechanism.GoldAssemblyRules.Operation;
import com.minechai.create_sandustry.registry.ModRecipeTypes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingInput;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingRecipe;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

public final class GoldArithmeticRecipe extends MechanicalCraftingRecipe {
    private final GoldAssemblyPlan plan;
    private final Operation operation;

    GoldArithmeticRecipe(GoldAssemblyPlan plan, Operation operation) {
        super("", CraftingBookCategory.MISC, makePattern(plan, operation), plan.material(operation.stage()), false);
        if (operation.stage() <= 0 || plan.requiredAt(operation.stage()) != operation.result()) {
            throw new IllegalArgumentException("Operation does not supply the required gold assembly stage");
        }
        this.plan = plan;
        this.operation = operation;
    }

    private static ShapedRecipePattern makePattern(GoldAssemblyPlan plan, Operation operation) {
        return ShapedRecipePattern.of(Map.of('A', displayInput(plan, operation.left()), 'B', displayInput(plan, operation.right())),
                operation.subtract() ? List.of("A", "B") : List.of("AB"));
    }

    private static Ingredient displayInput(GoldAssemblyPlan plan, int stage) {
        ItemStack item = GoldParts.workpiece(stage, plan);
        return stage == 0 ? Ingredient.of(item.getItem()) : DataComponentIngredient.of(false, item);
    }

    private boolean matchesInputs(CraftingInput input) {
        if (!(input instanceof MechanicalCraftingInput) || input.width() != getWidth() || input.height() != getHeight()) return false;
        int left = plan.progress(input.getItem(0));
        int right = plan.progress(input.getItem(1));
        return (left == operation.left() && right == operation.right())
                || (!operation.subtract() && left == operation.right() && right == operation.left());
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return matchesInputs(input) && GoldAssemblyRecipe.find(level).map(recipe -> plan.equals(recipe.plan())).orElse(false);
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return matchesInputs(input) ? plan.material(operation.stage()) : ItemStack.EMPTY;
    }

    Operation operation() {
        return operation;
    }

    static List<RecipeHolder<GoldArithmeticRecipe>> generate(GoldAssemblyPlan plan) {
        List<RecipeHolder<GoldArithmeticRecipe>> recipes = new ArrayList<>();
        for (int stage = 1; stage <= 9; stage++) {
            for (Operation path : GoldAssemblyRules.paths(stage, plan.requiredAt(stage))) {
                var id = ResourceLocation.fromNamespaceAndPath(CreateSandustry.MODID, "mechanical_crafting/gold_stage_"
                        + stage + (path.subtract() ? "/subtract_" : "/add_") + path.left() + "_" + path.right());
                recipes.add(new RecipeHolder<>(id, new GoldArithmeticRecipe(plan, path)));
            }
        }
        return recipes;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeTypes.GOLD_ARITHMETIC.get();
    }

    public static final class Serializer implements RecipeSerializer<GoldArithmeticRecipe> {
        private static final MapCodec<GoldArithmeticRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                GoldAssemblyPlan.CODEC.fieldOf("plan").forGetter(recipe -> recipe.plan),
                Codec.BOOL.fieldOf("subtract").forGetter(recipe -> recipe.operation.subtract()),
                Codec.intRange(0, 9).fieldOf("left").forGetter(recipe -> recipe.operation.left()),
                Codec.intRange(0, 9).fieldOf("right").forGetter(recipe -> recipe.operation.right())
        ).apply(instance, (plan, subtract, left, right) -> new GoldArithmeticRecipe(plan, new Operation(subtract, left, right))));

        @Override
        public MapCodec<GoldArithmeticRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, GoldArithmeticRecipe> streamCodec() {
            return ByteBufCodecs.fromCodec(CODEC.codec()).cast();
        }
    }
}
