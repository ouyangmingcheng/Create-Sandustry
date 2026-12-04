package com.minechai.create_sandustry.content.goldmechanism;

import com.minechai.create_sandustry.CreateSandustry;
import com.minechai.create_sandustry.registry.ModDataComponents;
import com.minechai.create_sandustry.registry.ModItems;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

public final class GoldParts {
    public static final ResourceLocation ASSEMBLY = ResourceLocation.fromNamespaceAndPath(
            CreateSandustry.MODID, "sequenced_assembly/gold_mechanism");

    public static int value(ItemStack stack) {
        if (AllItems.PRECISION_MECHANISM.isIn(stack)) return 0;
        if (!stack.is(ModItems.INCOMPLETE_GOLD_MECHANISM)) return -1;
        int value = stack.getOrDefault(ModDataComponents.GOLD_PART_VALUE, -1);
        return value >= 1 && value <= 9 ? value : -1;
    }

    public static ItemStack stack(int value) {
        if (value == 0) return AllItems.PRECISION_MECHANISM.asStack();
        if (value < 1 || value > 9) throw new IllegalArgumentException("Invalid gold part value " + value);
        ItemStack stack = ModItems.INCOMPLETE_GOLD_MECHANISM.toStack();
        stack.set(ModDataComponents.GOLD_PART_VALUE, value);
        return stack;
    }

    static Ingredient material(int value) {
        return value == 0 ? Ingredient.of(AllItems.PRECISION_MECHANISM.get())
                : DataComponentIngredient.of(false, ModDataComponents.GOLD_PART_VALUE, value,
                        ModItems.INCOMPLETE_GOLD_MECHANISM.get());
    }

    public static boolean hasProgress(ItemStack stack) {
        var progress = stack.get(AllDataComponents.SEQUENCED_ASSEMBLY);
        int value = value(stack);
        return value > 0 && progress != null && ASSEMBLY.equals(progress.id())
                && progress.step() == value && progress.progress() == value / 10f;
    }

    private GoldParts() {}
}
