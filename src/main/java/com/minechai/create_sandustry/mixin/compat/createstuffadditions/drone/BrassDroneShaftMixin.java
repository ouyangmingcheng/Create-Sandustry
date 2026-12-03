package com.minechai.create_sandustry.mixin.compat.createstuffadditions.drone;

import com.minechai.create_sandustry.compat.createstuffadditions.DroneShaftMining;
import com.minechai.create_sandustry.compat.createstuffadditions.DroneShaftState;
import net.mcreator.createstuffadditions.entity.BrassDroneEntity;
import net.mcreator.createstuffadditions.entity.VaultModuleEntity;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BrassDroneEntity.class)
abstract class BrassDroneShaftMixin extends TamableAnimal implements DroneShaftState {
    @Unique
    private static final EntityDataAccessor<Boolean> createsandustry$shaftActive =
            SynchedEntityData.defineId(BrassDroneEntity.class, EntityDataSerializers.BOOLEAN);
    protected BrassDroneShaftMixin(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return super.canAddPassenger(passenger) || (getPassengers().size() == 1
                && DroneShaftMining.isDrillVaultPair(getFirstPassenger(), passenger));
    }

    @Override
    public void travel(Vec3 input) {
        if (!DroneShaftMining.isActive(this)) {
            super.travel(input);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(createsandustry$shaftActive, false);
    }

    @Override
    public boolean createsandustry$isFlyingShaft() {
        return getEntityData().get(createsandustry$shaftActive);
    }

    @Override
    public void createsandustry$setFlyingShaft(boolean active) {
        getEntityData().set(createsandustry$shaftActive, active);
    }

    @Inject(method = "getPassengerRidingPosition", at = @At("HEAD"), cancellable = true)
    private void createsandustry$positionPairedModules(Entity passenger, CallbackInfoReturnable<Vec3> callback) {
        if (getPassengers().size() == 2 && DroneShaftMining.isDrillVaultPair(getPassengers().get(0), getPassengers().get(1))) {
            // Keep the vault accessible above the hull and both modules inside the one-block shaft.
            callback.setReturnValue(position().add(0, passenger instanceof VaultModuleEntity ? 0.50 : 0.01, 0));
        }
    }
}
