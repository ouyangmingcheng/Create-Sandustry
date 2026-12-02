package com.minechai.create_sandustry.mixin.compat.kaleidoscope;

import com.github.ysbbbbbb.kaleidoscopecookery.api.blockentity.IPot;
import com.minechai.create_sandustry.compat.kaleidoscope.CookeryKitchenShovels;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.github.ysbbbbbb.kaleidoscopecookery.blockentity.kitchen.PotBlockEntity", remap = false)
public abstract class KaleidoscopePotBlockEntityMixin {
    @Shadow private int status;
    @Shadow private int stirFryCount;
    @Shadow private ItemStack result;
    @Shadow public abstract boolean isEmpty();

    @Inject(method = "onShovelHit", at = @At("HEAD"))
    private void createsandustry$recordStir(Level level, LivingEntity user, ItemStack shovel, CallbackInfo ci) {
        if (level instanceof ServerLevel && (status == IPot.PUT_INGREDIENT && !isEmpty()
                || status == IPot.COOKING && stirFryCount > 0)) {
            CookeryKitchenShovels.recordStir((BlockEntity) (Object) this, user, shovel);
        }
    }

    @Inject(method = "tickCooking", at = @At("TAIL"))
    private void createsandustry$finishCooking(Level level, RandomSource random, CallbackInfo ci) {
        if (level instanceof ServerLevel serverLevel && status == IPot.FINISHED
                && CookeryKitchenShovels.GOLDEN_KITCHEN_SHOVEL.isBound()) {
            BlockEntity pot = (BlockEntity) (Object) this;
            if (stirFryCount == 0) {
                CookeryKitchenShovels.finishCooking(pot, serverLevel, result);
            } else {
                CookeryKitchenShovels.clearStir(pot);
            }
        }
    }

    @Inject(method = "reset", at = @At("HEAD"))
    private void createsandustry$clearStir(CallbackInfo ci) {
        BlockEntity pot = (BlockEntity) (Object) this;
        if (pot.getLevel() instanceof ServerLevel && CookeryKitchenShovels.GOLDEN_KITCHEN_SHOVEL.isBound()) {
            CookeryKitchenShovels.clearStir(pot);
        }
    }
}
