package com.minechai.create_sandustry.content.kineticpress;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import com.minechai.create_sandustry.compat.jei.KineticPressAssemblySubCategory;
import com.minechai.create_sandustry.registry.ModItems;
import com.minechai.create_sandustry.registry.ModRecipeTypes;
import com.simibubi.create.compat.jei.category.sequencedAssembly.SequencedAssemblySubCategory;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.recipe.ProcessingRecipeParams;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import com.simibubi.create.content.processing.sequenced.IAssemblyRecipe;

import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Server-authoritative recipe for the Gravity Kinetic Press. */
public final class KineticPressRecipe extends StandardProcessingRecipe<SingleRecipeInput> implements IAssemblyRecipe {
    public static final int MAX_RESULTS = 8;

    private final List<KineticPressOutput> outputs;
    private final int requiredHeight;
    private final int baseEnergy;

    public KineticPressRecipe(Ingredient ingredient, List<KineticPressOutput> results,
                              int processingTime, int requiredHeight, int baseEnergy) {
        super(ModRecipeTypes.KINETIC_PRESSING_INFO, createParams(ingredient, results, processingTime));
        if (requiredHeight < 1 || requiredHeight > 256) {
            throw new IllegalArgumentException("Kinetic Press required_height must be between 1 and 256");
        }
        if (baseEnergy < 0 || baseEnergy > KineticPressBlockEntity.MAX_ENERGY) {
            throw new IllegalArgumentException("Kinetic Press base_energy must be between 0 and "
                    + KineticPressBlockEntity.MAX_ENERGY + " FE");
        }
        this.outputs = List.copyOf(results);
        this.requiredHeight = requiredHeight;
        this.baseEnergy = baseEnergy;
    }

    private static ProcessingRecipeParams createParams(Ingredient ingredient, List<KineticPressOutput> results,
                                                       int processingTime) {
        if (ingredient == null || ingredient.isEmpty()) {
            throw new IllegalArgumentException("Kinetic Press ingredient must not be empty");
        }
        if (results == null || results.isEmpty() || results.size() > MAX_RESULTS) {
            throw new IllegalArgumentException("Kinetic Press results must contain 1 to " + MAX_RESULTS + " entries");
        }
        if (processingTime < 1) {
            throw new IllegalArgumentException("Kinetic Press processing_time must be at least 1 tick");
        }
        ItemStackHandler capacity = new ItemStackHandler(KineticPressOutputHandler.SLOT_COUNT);
        for (KineticPressOutput result : results) {
            if (result == null) throw new IllegalArgumentException("Kinetic Press result must not be null");
            ItemStack maximum = result.getMaximumStack();
            if (!maximum.isEmpty() && !ItemHandlerHelper.insertItemStacked(capacity, maximum, false).isEmpty()) {
                throw new IllegalArgumentException("Kinetic Press maximum outputs do not fit in the empty 9-slot output cache");
            }
        }
        return new PressParams(ingredient, results, processingTime);
    }

    public Ingredient ingredient() {
        return ingredients.getFirst();
    }

    public List<KineticPressOutput> results() {
        return outputs;
    }

    public int processingTime() {
        return getProcessingDuration();
    }

    public int requiredHeight() {
        return requiredHeight;
    }

    public int baseEnergy() {
        return baseEnergy;
    }

    public int calculateEnergyCost(int actualWorkingHeight, int extraEnergyPerMissingHeight) {
        long missing = Math.max(0, requiredHeight - actualWorkingHeight);
        return (int) Math.min(Integer.MAX_VALUE,
                (long) baseEnergy + missing * Math.max(0, extraEnergyPerMissingHeight));
    }

    public List<ItemStack> getMaximumOutputStacks() {
        return getMaximumOutputStacks(0);
    }

    List<ItemStack> getMaximumOutputStacks(int firstOutput) {
        List<ItemStack> maximum = new ArrayList<>();
        for (int i = firstOutput; i < outputs.size(); i++) {
            ItemStack stack = outputs.get(i).getMaximumStack();
            if (!stack.isEmpty()) {
                maximum.add(stack);
            }
        }
        return maximum;
    }

    /** Rolls only the ordinary outputs after the processor reserves FE and space. */
    List<ItemStack> rollIndependentOutputs(RandomSource random, int firstOutput) {
        List<ItemStack> rolled = new ArrayList<>();
        for (int i = firstOutput; i < outputs.size(); i++) {
            ItemStack stack = outputs.get(i).roll(random);
            if (!stack.isEmpty()) {
                rolled.add(stack);
            }
        }
        return rolled;
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return !input.isEmpty() && ingredient().test(input.item());
    }

    @Override
    protected int getMaxInputCount() {
        return 1;
    }

    @Override
    protected int getMaxOutputCount() {
        return MAX_RESULTS;
    }

    @Override
    protected boolean canSpecifyDuration() {
        return true;
    }

    @Override
    public String getGroup() {
        return "kinetic_pressing";
    }

    @Override
    public ItemStack getToastSymbol() {
        return new ItemStack(ModItems.KINETIC_PRESS.get());
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public Component getDescriptionForAssembly() {
        return Component.translatable("block.createsandustry.kinetic_press");
    }

    @Override
    public void addRequiredMachines(Set<ItemLike> machines) {
        machines.add(ModItems.KINETIC_PRESS.get());
    }

    @Override
    public void addAssemblyIngredients(List<Ingredient> ingredients) {
    }

    @Override
    public Supplier<Supplier<SequencedAssemblySubCategory>> getJEISubCategory() {
        return () -> KineticPressAssemblySubCategory::new;
    }

    private static final class PressParams extends ProcessingRecipeParams {
        private PressParams(Ingredient ingredient, List<KineticPressOutput> outputs, int duration) {
            ingredients.add(ingredient);
            processingDuration = duration;
            for (KineticPressOutput output : outputs) {
                results.add(new ProcessingOutput(output.getStack(), output.chance()) {
                    @Override
                    public ItemStack rollOutput(RandomSource random) {
                        return output.roll(random);
                    }
                });
            }
        }
    }
}
