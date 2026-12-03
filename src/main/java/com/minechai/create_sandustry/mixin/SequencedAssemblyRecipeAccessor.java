package com.minechai.create_sandustry.mixin;

import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = SequencedAssemblyRecipe.class, remap = false)
public interface SequencedAssemblyRecipeAccessor {
    @Invoker("advance")
    ItemStack createsandustry$advance(ResourceLocation id, ItemStack input, RandomSource random);
}
