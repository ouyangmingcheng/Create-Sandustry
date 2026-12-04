package com.minechai.create_sandustry.mixin;

import com.minechai.create_sandustry.content.goldmechanism.GoldAssemblyRecipe;
import com.minechai.create_sandustry.content.goldmechanism.GoldParts;
import com.minechai.create_sandustry.registry.ModDataComponents;
import com.simibubi.create.AllDataComponents;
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
            boolean start = GoldParts.value(input) == 0 && !input.has(AllDataComponents.SEQUENCED_ASSEMBLY);
            cir.setReturnValue(id.equals(GoldParts.ASSEMBLY) && recipe.getSequence().size() == 10
                    && (start || GoldParts.hasProgress(input)));
        }
    }

    @Inject(method = "advance", at = @At("RETURN"))
    private void createsandustry$stampGoldValue(ResourceLocation id, ItemStack input, RandomSource random,
                                                CallbackInfoReturnable<ItemStack> cir) {
        if ((Object) this instanceof GoldAssemblyRecipe && id.equals(GoldParts.ASSEMBLY)) {
            ItemStack result = cir.getReturnValue();
            var progress = result.get(AllDataComponents.SEQUENCED_ASSEMBLY);
            if (progress != null) result.set(ModDataComponents.GOLD_PART_VALUE, progress.step());
        }
    }
}
