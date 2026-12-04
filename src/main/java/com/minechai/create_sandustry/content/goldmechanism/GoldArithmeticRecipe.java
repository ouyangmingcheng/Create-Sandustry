package com.minechai.create_sandustry.content.goldmechanism;

import java.util.List;
import java.util.Map;
import com.minechai.create_sandustry.registry.ModItems;
import com.minechai.create_sandustry.registry.ModRecipeTypes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingInput;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingRecipe;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.level.Level;

public final class GoldArithmeticRecipe extends MechanicalCraftingRecipe {
    private final boolean subtract;

    public GoldArithmeticRecipe(boolean subtract) {
        super("", CraftingBookCategory.MISC, ShapedRecipePattern.of(Map.of('P',
                        Ingredient.of(AllItems.PRECISION_MECHANISM.get(), ModItems.INCOMPLETE_GOLD_MECHANISM.get())),
                subtract ? List.of("P", "P") : List.of("PP")), GoldParts.stack(0), false);
        this.subtract = subtract;
    }

    public int result(int a, int b) {
        return Math.floorMod(subtract ? a - b : a + b, 10);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return input instanceof MechanicalCraftingInput && input.width() == getWidth()
                && input.height() == getHeight() && GoldParts.value(input.getItem(0)) >= 0
                && GoldParts.value(input.getItem(1)) >= 0;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        if (!matches(input, null)) return ItemStack.EMPTY;
        return GoldParts.stack(result(GoldParts.value(input.getItem(0)), GoldParts.value(input.getItem(1))));
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeTypes.GOLD_ARITHMETIC.get();
    }

    public static final class Serializer implements RecipeSerializer<GoldArithmeticRecipe> {
        @Override
        public MapCodec<GoldArithmeticRecipe> codec() {
            return Codec.BOOL.fieldOf("subtract").xmap(GoldArithmeticRecipe::new, recipe -> recipe.subtract);
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, GoldArithmeticRecipe> streamCodec() {
            return ByteBufCodecs.BOOL.map(GoldArithmeticRecipe::new, recipe -> recipe.subtract).cast();
        }
    }
}
