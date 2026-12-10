package com.minechai.create_sandustry.mixin;

import com.minechai.create_sandustry.content.goldmechanism.GoldParts;
import com.minechai.create_sandustry.registry.ModItems;
import com.simibubi.create.content.logistics.filter.FilterItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FilterItem.class, remap = false)
public abstract class GoldPartFilterMixin {
    @Inject(method = "testDirect", at = @At("HEAD"), cancellable = true)
    private static void createsandustry$matchGoldState(ItemStack filter, ItemStack candidate, boolean exact,
                                                       CallbackInfoReturnable<Boolean> cir) {
        if (!exact && filter.is(ModItems.INCOMPLETE_GOLD_MECHANISM)) {
            cir.setReturnValue(GoldParts.value(filter) > 0
                    && GoldParts.filterIdentity(filter).equals(GoldParts.filterIdentity(candidate)));
        }
    }
}
