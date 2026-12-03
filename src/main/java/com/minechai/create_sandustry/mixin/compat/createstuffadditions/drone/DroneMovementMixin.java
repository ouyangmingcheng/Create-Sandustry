package com.minechai.create_sandustry.mixin.compat.createstuffadditions.drone;

import com.minechai.create_sandustry.compat.createstuffadditions.DroneShaftMining;
import net.mcreator.createstuffadditions.entity.BrassDroneEntity;
import net.mcreator.createstuffadditions.procedures.BrassDroneOnEntityTickUpdateProcedure;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BrassDroneOnEntityTickUpdateProcedure.class, remap = false)
abstract class DroneMovementMixin {
    @Inject(method = "execute", at = @At("HEAD"), cancellable = true)
    private static void createsandustry$tickShaftTask(LevelAccessor world, Entity entity, CallbackInfo callback) {
        if (entity instanceof BrassDroneEntity drone
                && (world instanceof ServerLevel level ? DroneShaftMining.tick(level, drone) : DroneShaftMining.isActive(drone))) {
            callback.cancel();
        }
    }
}
