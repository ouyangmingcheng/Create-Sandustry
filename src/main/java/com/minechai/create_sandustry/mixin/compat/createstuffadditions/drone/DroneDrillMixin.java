package com.minechai.create_sandustry.mixin.compat.createstuffadditions.drone;

import com.minechai.create_sandustry.compat.createstuffadditions.DroneShaftMining;
import net.mcreator.createstuffadditions.entity.BrassDroneEntity;
import net.mcreator.createstuffadditions.procedures.DrillModuleOnEntityTickUpdateProcedure;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DrillModuleOnEntityTickUpdateProcedure.class, remap = false)
abstract class DroneDrillMixin {
    @Inject(method = "execute", at = @At("HEAD"), cancellable = true)
    private static void createsandustry$skipManualDrilling(LevelAccessor world, Entity entity, CallbackInfo callback) {
        if (entity != null && entity.getVehicle() instanceof BrassDroneEntity drone
                && DroneShaftMining.isActive(drone)) {
            callback.cancel();
        }
    }
}
