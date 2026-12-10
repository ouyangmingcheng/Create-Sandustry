package com.minechai.create_sandustry.mixin;

import com.minechai.create_sandustry.content.goldmechanism.GoldAssemblyRecipe;
import com.minechai.create_sandustry.content.goldmechanism.GoldParts;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SequencedAssemblyRecipe.class, remap = false)
public abstract class GoldAssemblyMixin {
    @Inject(method = "appliesTo", at = @At("HEAD"), cancellable = true)
    private void createsandustry$validateGoldInput(ResourceLocation id, ItemStack input, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof GoldAssemblyRecipe recipe) {
            cir.setReturnValue(id.equals(GoldParts.ASSEMBLY) && recipe.isBound() && recipe.plan().progress(input) >= 0);
        }
    }

    @Inject(method = "advance", at = @At("RETURN"))
    private void createsandustry$stampGoldValue(ResourceLocation id, ItemStack input, RandomSource random,
                                                CallbackInfoReturnable<ItemStack> cir) {
        if ((Object) this instanceof GoldAssemblyRecipe recipe && id.equals(GoldParts.ASSEMBLY)) {
            recipe.stampProgress(cir.getReturnValue());
        }
    }
}
