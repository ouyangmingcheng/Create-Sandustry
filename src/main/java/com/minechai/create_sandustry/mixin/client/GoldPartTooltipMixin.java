package com.minechai.create_sandustry.mixin.client;

import com.minechai.create_sandustry.content.goldmechanism.client.GoldPartDisplay;
import com.minechai.create_sandustry.registry.ModItems;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SequencedAssemblyRecipe.class, remap = false)
public abstract class GoldPartTooltipMixin {
    // Create indexes its sequence by the recorded step, even for foreign or negative records.
    @Inject(method = "addToTooltip", at = @At("HEAD"), cancellable = true)
    private static void createsandustry$guardGoldTooltip(ItemTooltipEvent event, CallbackInfo ci) {
        var stack = event.getItemStack();
        if (stack.is(ModItems.INCOMPLETE_GOLD_MECHANISM) && !GoldPartDisplay.hasActiveProgress(stack)) ci.cancel();
    }

    @ModifyVariable(method = "addToTooltip", at = @At("STORE"), name = "remaining")
    private static int createsandustry$showOnlyTheNextGoldStep(int remaining, ItemTooltipEvent event) {
        // The mod supplies the next material's value separately. The remaining deployer lines are repetitive.
        return event.getItemStack().is(ModItems.INCOMPLETE_GOLD_MECHANISM) ? Math.min(remaining, 1) : remaining;
    }
}
