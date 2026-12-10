package com.minechai.create_sandustry.content.goldmechanism;

import com.minechai.create_sandustry.CreateSandustry;
import com.minechai.create_sandustry.registry.ModDataComponents;
import com.minechai.create_sandustry.registry.ModItems;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe.SequencedAssembly;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public final class GoldParts {
    public static final ResourceLocation ASSEMBLY = ResourceLocation.fromNamespaceAndPath(
            CreateSandustry.MODID, "sequenced_assembly/gold_mechanism");

    public static int value(ItemStack stack) {
        if (AllItems.PRECISION_MECHANISM.isIn(stack)) return 0;
        if (!stack.is(ModItems.INCOMPLETE_GOLD_MECHANISM)) return -1;
        int value = stack.getOrDefault(ModDataComponents.GOLD_PART_VALUE, -1);
        return value >= 1 && value <= 9 ? value : -1;
    }

    public static boolean isBase(ItemStack stack) {
        return value(stack) == 0 && !hasAssemblyRecord(stack) && binding(stack) == null;
    }

    static ItemStack stack(int value) {
        if (value == 0) return AllItems.PRECISION_MECHANISM.asStack();
        if (value < 1 || value > 9) throw new IllegalArgumentException("Invalid gold part value " + value);
        ItemStack stack = ModItems.INCOMPLETE_GOLD_MECHANISM.toStack();
        stack.set(ModDataComponents.GOLD_PART_VALUE, value);
        return stack;
    }

    static ItemStack workpiece(int step, GoldAssemblyPlan plan) {
        ItemStack result = stack(step);
        if (step > 0) {
            result.set(AllDataComponents.SEQUENCED_ASSEMBLY, new SequencedAssembly(ASSEMBLY, step, step / 10f));
            bind(result, plan.binding(0));
        }
        return result;
    }

    public static boolean hasAssemblyRecord(ItemStack stack) {
        return stack.has(AllDataComponents.SEQUENCED_ASSEMBLY);
    }

    public static int recordedProgress(ItemStack stack) {
        var progress = stack.get(AllDataComponents.SEQUENCED_ASSEMBLY);
        int value = value(stack);
        return value > 0 && progress != null && ASSEMBLY.equals(progress.id())
                && progress.step() == value && progress.progress() == value / 10f ? value : -1;
    }

    public static @Nullable GoldPartBinding binding(ItemStack stack) {
        return stack.get(ModDataComponents.GOLD_PART_BINDING);
    }

    static void bind(ItemStack stack, GoldPartBinding binding) {
        stack.set(ModDataComponents.GOLD_PART_BINDING, binding);
    }

    public static boolean isInstallationPart(ItemStack stack) {
        var binding = binding(stack);
        return value(stack) > 0 && !hasAssemblyRecord(stack) && binding != null && binding.targetStep() > 0;
    }

    /** Logical identity used by JEI and loose logistics filters. */
    public static FilterIdentity filterIdentity(ItemStack stack) {
        if (recordedProgress(stack) > 0 && (binding(stack) == null || binding(stack).targetStep() == 0)) {
            return new FilterIdentity(value(stack), true, null);
        }
        if (isInstallationPart(stack)) return new FilterIdentity(value(stack), false, binding(stack));
        return new FilterIdentity(value(stack), false, null);
    }

    public record FilterIdentity(int value, boolean unfinishedAssembly, @Nullable GoldPartBinding installation) {}

    private GoldParts() {}
}
