package com.minechai.create_sandustry.compat.createstuffadditions;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.mcreator.createstuffadditions.entity.BrassDroneEntity;
import net.mcreator.createstuffadditions.entity.DrillModuleEntity;
import net.mcreator.createstuffadditions.entity.VaultModuleEntity;
import net.mcreator.createstuffadditions.init.CreateSaModEntities;
import net.mcreator.createstuffadditions.init.CreateSaModItems;
import net.mcreator.createstuffadditions.network.CreateSaModVariables;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.GameMasterBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

public final class DroneShaftMining {
    private static final String TASK = "createsandustry:shaft_task";
    private static final String BINDING = "createsandustry:shaft_drone";
    private static final String SHAFT_MODE = "createsandustry:shaft_mode";
    private static final int VAULT_SLOTS = 9;
    private static final int STEP_INTERVAL = 5;

    private DroneShaftMining() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(DroneShaftMining::selectDrone);
        NeoForge.EVENT_BUS.addListener(DroneShaftMining::useController);
        NeoForge.EVENT_BUS.addListener(DroneShaftMining::useControllerOnBlock);
    }

    private static void selectDrone(PlayerInteractEvent.EntityInteract event) {
        Entity target = event.getTarget();
        if (target instanceof BrassDroneEntity drone && installSecondModule(event, drone)) {
            return;
        }
        Entity vehicle = target instanceof DrillModuleEntity || target instanceof VaultModuleEntity
                ? target.getVehicle() : target;
        if (!(vehicle instanceof BrassDroneEntity drone) || !event.getItemStack().is(CreateSaModItems.DRONE_CONTROLLER.get())
                || !event.getEntity().isShiftKeyDown() || !drone.isOwnedBy(event.getEntity()) || !hasDrill(drone)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));
        if (event.getEntity() instanceof ServerPlayer player) {
            switchMode(player, event.getItemStack(), drone);
        }
    }

    private static boolean installSecondModule(PlayerInteractEvent.EntityInteract event, BrassDroneEntity drone) {
        if (drone.getPassengers().size() != 1) {
            return false;
        }
        var rules = CreateSaModVariables.MapVariables.get(event.getLevel());
        ItemStack stack = event.getItemStack();
        boolean drill = drone.getFirstPassenger() instanceof VaultModuleEntity
                && stack.is(CreateSaModItems.BRASS_DRILL_HEAD.get()) && rules.enableDrillDroneModule;
        boolean storage = drone.getFirstPassenger() instanceof DrillModuleEntity
                && stack.is(CreateSaModItems.VAULT_COMPONENT.get()) && rules.enableVaultDroneModule;
        if (!drill && !storage) {
            return false;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));
        if (event.getLevel() instanceof ServerLevel level && drone.isOwnedBy(event.getEntity())) {
            Entity module = drill ? CreateSaModEntities.DRILL_MODULE.get().create(level)
                    : CreateSaModEntities.VAULT_MODULE.get().create(level);
            if (module != null) {
                module.moveTo(drone.getX(), drone.getY(), drone.getZ(), drone.getYRot(), 0);
                if (level.addFreshEntity(module) && module.startRiding(drone)) {
                    if (!event.getEntity().getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                    level.playSound(null, drone.blockPosition(), SoundEvents.METAL_PLACE, SoundSource.NEUTRAL);
                } else {
                    module.discard();
                }
            }
        }
        return true;
    }

    private static void useController(PlayerInteractEvent.RightClickItem event) {
        if (handleController(event.getEntity(), event.getItemStack())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));
        }
    }

    private static void useControllerOnBlock(PlayerInteractEvent.RightClickBlock event) {
        if (handleController(event.getEntity(), event.getItemStack())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));
        }
    }

    private static void switchMode(ServerPlayer player, ItemStack stack, BrassDroneEntity drone) {
        CompoundTag previous = controllerData(stack);
        boolean shaftMode = !previous.getBoolean(SHAFT_MODE) || !boundTo(previous, drone);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> {
            data.putUUID(BINDING, drone.getUUID());
            data.putBoolean(SHAFT_MODE, shaftMode);
            resetVanillaControls(data);
        });
        if (!shaftMode && isActive(drone)) {
            recall(drone.getPersistentData().getCompound(TASK), player);
        }
        tell(player, shaftMode ? "mode_shaft" : "mode_manual");
    }

    private static CompoundTag controllerData(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    private static boolean boundTo(CompoundTag data, BrassDroneEntity drone) {
        return data.hasUUID(BINDING) && data.getUUID(BINDING).equals(drone.getUUID());
    }

    private static void resetVanillaControls(CompoundTag data) {
        data.putBoolean("tagAction", false);
        data.putBoolean("tagPulseAction", false);
        data.putDouble("tagReach", 0);
    }

    private static boolean handleController(Player actor, ItemStack stack) {
        if (!stack.is(CreateSaModItems.DRONE_CONTROLLER.get())) {
            return false;
        }
        CompoundTag data = controllerData(stack);
        boolean switchMode = actor.isShiftKeyDown();
        if (!switchMode && !data.getBoolean(SHAFT_MODE)) {
            return false;
        }
        if (!(actor instanceof ServerPlayer player)) {
            return data.getBoolean(SHAFT_MODE) || (switchMode && (data.hasUUID(BINDING) || !nearbyDrillDrones(actor).isEmpty()));
        }
        BrassDroneEntity drone = data.hasUUID(BINDING)
                && player.serverLevel().getEntity(data.getUUID(BINDING)) instanceof BrassDroneEntity bound
                && bound.isAlive() && bound.isOwnedBy(actor) ? bound : null;
        List<BrassDroneEntity> candidates = switchMode && (drone == null || !hasDrill(drone))
                ? nearbyDrillDrones(actor)
                : List.of();
        if (switchMode && !data.getBoolean(SHAFT_MODE) && candidates.isEmpty() && (drone == null || !hasDrill(drone))) {
            return false;
        }
        if (candidates.size() > 1) {
            tell(player, "choose");
        } else if (candidates.size() == 1) {
            switchMode(player, stack, candidates.getFirst());
        } else if (drone == null) {
            tell(player, "unavailable");
        } else if (switchMode) {
            if (hasDrill(drone)) {
                switchMode(player, stack, drone);
            } else {
                tell(player, "modules");
            }
        } else {
            toggleTask(player, drone);
        }
        return true;
    }

    private static List<BrassDroneEntity> nearbyDrillDrones(Player actor) {
        return actor.level().getEntitiesOfClass(BrassDroneEntity.class, actor.getBoundingBox().inflate(16),
                nearby -> nearby.isAlive() && nearby.isOwnedBy(actor) && hasDrill(nearby));
    }

    private static void toggleTask(ServerPlayer player, BrassDroneEntity drone) {
        if (isActive(drone)) {
            CompoundTag task = drone.getPersistentData().getCompound(TASK);
            if (task.hasUUID("Owner") && task.getUUID("Owner").equals(player.getUUID())) {
                recall(task, player);
            }
            return;
        }
        if (vault(drone) == null || !hasDrill(drone)) {
            tell(player, "modules");
            return;
        }
        CompoundTag task = new CompoundTag();
        task.putUUID("Owner", player.getUUID());
        task.putString("Dimension", player.serverLevel().dimension().location().toString());
        task.putDouble("HomeY", drone.getY());
        task.putInt("ShaftX", drone.getBlockX());
        task.putInt("ShaftZ", drone.getBlockZ());
        task.putBoolean("HadNoGravity", drone.isNoGravity());
        task.putString("Stage", "align");
        drone.getPersistentData().put(TASK, task);
        hold(drone);
        tell(player, "started");
    }

    public static boolean isActive(Entity drone) {
        if (drone.level().isClientSide()) {
            return drone instanceof DroneShaftState state && state.createsandustry$isFlyingShaft();
        }
        return drone.getPersistentData().contains(TASK, CompoundTag.TAG_COMPOUND);
    }

    public static boolean isDrillVaultPair(Entity first, Entity second) {
        return (first instanceof DrillModuleEntity && second instanceof VaultModuleEntity)
                || (first instanceof VaultModuleEntity && second instanceof DrillModuleEntity);
    }

    private static boolean hasDrill(BrassDroneEntity drone) {
        return drone.getPassengers().stream().anyMatch(DrillModuleEntity.class::isInstance);
    }

    private static VaultModuleEntity vault(BrassDroneEntity drone) {
        for (Entity passenger : drone.getPassengers()) {
            if (passenger instanceof VaultModuleEntity vault && vault.isAlive()) {
                return vault;
            }
        }
        return null;
    }

    public static boolean tick(ServerLevel level, BrassDroneEntity drone) {
        if (!isActive(drone)) {
            return false;
        }
        CompoundTag task = drone.getPersistentData().getCompound(TASK);
        if (!level.dimension().location().toString().equals(task.getString("Dimension"))) {
            finish(drone, task, null);
            return true;
        }
        hold(drone);
        if (drone.tickCount % STEP_INTERVAL != 0) {
            return true;
        }
        ServerPlayer owner = level.getEntity(task.getUUID("Owner")) instanceof ServerPlayer player ? player : null;
        double mouthY = task.getDouble("HomeY");
        double x = task.getInt("ShaftX") + 0.5;
        double z = task.getInt("ShaftZ") + 0.5;
        switch (task.getString("Stage")) {
            case "align" -> {
                if (move(level, drone, new Vec3(x, mouthY, z))) {
                    task.putString("Stage", "mine");
                } else {
                    recall(task, owner);
                }
            }
            case "mine" -> {
                VaultModuleEntity vault = vault(drone);
                BlockPos next = BlockPos.containing(x, drone.getY() - 1, z);
                if (!level.hasChunkAt(next)) {
                    return true;
                }
                if (vault == null || !hasDrill(drone) || level.isOutsideBuildHeight(next)) {
                    recall(task, owner);
                    return true;
                }
                BlockState state = level.getBlockState(next);
                if (!state.isAir()) {
                    if (owner == null) {
                        return true;
                    }
                    if (!mine(level, drone, vault, owner, next, state)) {
                        recall(task, owner);
                        return true;
                    }
                }
                if (!move(level, drone, new Vec3(x, drone.getY() - 1, z))) {
                    recall(task, owner);
                }
            }
            case "return" -> {
                if (drone.getY() >= mouthY) {
                    leaveShaft(level, drone, task, owner, x, mouthY, z);
                } else if (move(level, drone, new Vec3(x, Math.min(mouthY, drone.getY() + 1), z))) {
                    task.remove("Warned");
                } else {
                    warnBlocked(task, owner);
                }
            }
            default -> finish(drone, task, owner);
        }
        return true;
    }

    private static void leaveShaft(ServerLevel level, BrassDroneEntity drone, CompoundTag task,
                                   ServerPlayer owner, double shaftX, double mouthY, double shaftZ) {
        if (owner == null || !owner.isAlive() || !owner.getBoundingBox().inflate(60).contains(drone.position())) {
            return;
        }
        Vec3 followPoint = owner.position().add(0, 2.8, 0);
        Vec3 shaftCenter = new Vec3(shaftX, 0, shaftZ);
        Vec3 horizontal = new Vec3(drone.getX(), 0, drone.getZ()).subtract(shaftCenter);
        if (horizontal.horizontalDistanceSqr() >= 1.0
                || (followPoint.y >= mouthY + 1 && drone.position().distanceToSqr(followPoint) < 0.25)) {
            if (owner.getInventory().contains(stack -> stack.is(CreateSaModItems.DRONE_CONTROLLER.get()))) {
                finish(drone, task, owner);
            }
            return;
        }

        Vec3 destination = new Vec3(followPoint.x, Math.max(mouthY, followPoint.y), followPoint.z);
        Vec3 delta = destination.subtract(drone.position());
        if (delta.lengthSqr() < 1.0e-8) {
            return;
        }
        Vec3 sideways = new Vec3(delta.x, 0, delta.z);
        Vec3 step = delta.scale(Math.min(1, 0.75 / delta.length()));
        if ((sideways.horizontalDistanceSqr() > 1.0e-8
                && move(level, drone, drone.position().add(sideways.scale(Math.min(1, 0.75 / sideways.length())))))
                || move(level, drone, drone.position().add(step))) {
            task.remove("Warned");
        } else {
            warnBlocked(task, owner);
        }
    }

    private static void warnBlocked(CompoundTag task, ServerPlayer owner) {
        if (owner != null && !task.getBoolean("Warned")) {
            tell(owner, "blocked");
            task.putBoolean("Warned", true);
        }
    }

    private static void hold(BrassDroneEntity drone) {
        ((DroneShaftState) drone).createsandustry$setFlyingShaft(true);
        drone.setNoGravity(true);
        drone.setDeltaMovement(Vec3.ZERO);
        drone.fallDistance = 0;
    }

    private static void recall(CompoundTag task, ServerPlayer owner) {
        if (!task.getString("Stage").equals("return")) {
            task.putString("Stage", "return");
            tell(owner, "returning");
        }
    }

    private static void finish(BrassDroneEntity drone, CompoundTag task, ServerPlayer owner) {
        ((DroneShaftState) drone).createsandustry$setFlyingShaft(false);
        drone.setNoGravity(task.getBoolean("HadNoGravity"));
        drone.getPersistentData().remove(TASK);
        if (owner != null) {
            drone.setShiftKeyDown(false);
            drone.getPersistentData().putBoolean("tagStatic", false);
            for (int slot = 0; slot < owner.getInventory().getContainerSize(); slot++) {
                ItemStack stack = owner.getInventory().getItem(slot);
                if (stack.is(CreateSaModItems.DRONE_CONTROLLER.get()) && boundTo(controllerData(stack), drone)) {
                    CustomData.update(DataComponents.CUSTOM_DATA, stack, DroneShaftMining::resetVanillaControls);
                }
            }
            tell(owner, "home");
        }
    }

    private static void tell(ServerPlayer player, String message) {
        if (player != null) {
            player.displayClientMessage(Component.translatable("message.createsandustry.drone." + message), true);
        }
    }

    private static boolean move(ServerLevel level, BrassDroneEntity drone, Vec3 destination) {
        Vec3 delta = destination.subtract(drone.position());
        if (delta.lengthSqr() < 1.0e-10) {
            return true;
        }
        if (!clear(level, drone, drone.getBoundingBox(), delta)) {
            return false;
        }
        for (Entity module : drone.getPassengers()) {
            AABB box = module.getDimensions(module.getPose()).makeBoundingBox(drone.getPassengerRidingPosition(module));
            if (!clear(level, module, box, delta)) {
                return false;
            }
        }
        drone.setPos(destination);
        return true;
    }

    private static boolean clear(ServerLevel level, Entity entity, AABB box, Vec3 delta) {
        AABB swept = box.expandTowards(delta).deflate(1.0e-7);
        return level.hasChunksAt(BlockPos.containing(swept.minX, swept.minY, swept.minZ),
                BlockPos.containing(swept.maxX, swept.maxY, swept.maxZ))
                && !level.getBlockCollisions(entity, swept).iterator().hasNext();
    }

    private static boolean mine(ServerLevel level, BrassDroneEntity drone, VaultModuleEntity vault, ServerPlayer owner,
                                BlockPos pos, BlockState state) {
        var mode = owner.gameMode.getGameModeForPlayer();
        if (state.getDestroySpeed(level, pos) < 0 || state.getBlock() instanceof GameMasterBlock
                || !level.getWorldBorder().isWithinBounds(pos) || !level.mayInteract(owner, pos)
                || owner.blockActionRestricted(level, pos, mode) || !EventHooks.canEntityGrief(level, drone)) {
            return false;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        // Attribute the break to the owner for claims without using the owner's held tool.
        if (NeoForge.EVENT_BUS.post(new DroneShaftBreakEvent(level, pos, state, owner)).isCanceled()
                || !unchanged(level, pos, state, blockEntity)) {
            return false;
        }
        CompoundTag blockData = blockEntity == null ? null : blockEntity.saveWithFullMetadata(level.registryAccess());

        // The upstream drill uses empty-tool loot. Roll once, including global loot modifiers.
        List<ItemEntity> drops = new ArrayList<>();
        if (level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) {
            for (ItemStack stack : Block.getDrops(state, level, pos, blockEntity)) {
                if (!stack.isEmpty()) {
                    drops.add(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack));
                }
            }
        }
        BlockDropsEvent dropEvent = new BlockDropsEvent(level, pos, state, blockEntity, drops, drone, ItemStack.EMPTY);
        NeoForge.EVENT_BUS.post(dropEvent);
        List<ItemStack> loot = dropEvent.isCanceled() ? List.of()
                : drops.stream().map(ItemEntity::getItem).filter(stack -> !stack.isEmpty()).map(ItemStack::copy).toList();

        IItemHandlerModifiable inventory = vault.getCombinedInventory();
        if (vault.getVehicle() != drone || !vault.isAlive() || !unchanged(level, pos, state, blockEntity)
                || (blockData != null && !blockData.equals(blockEntity.saveWithFullMetadata(level.registryAccess())))
                || plan(inventory, loot) == null) {
            return false;
        }
        if (!state.onDestroyedByPlayer(level, pos, owner, false, state.getFluidState())
                || level.getBlockState(pos) == state) {
            return false;
        }
        // Removal can run synchronous mod callbacks. Re-read the inventory before writing.
        ItemStackHandler result = vault.isAlive() && vault.getVehicle() == drone ? plan(inventory, loot) : null;
        if (result != null) {
            for (int slot = 0; slot < VAULT_SLOTS; slot++) {
                inventory.setStackInSlot(slot, result.getStackInSlot(slot));
            }
        } else {
            // The block is already gone. Preserve the rolled loot if a removal callback took the space.
            for (ItemStack stack : loot) {
                ItemEntity item = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
                item.setDefaultPickUpDelay();
                level.addFreshEntity(item);
            }
        }
        state.getBlock().destroy(level, pos, state);
        level.levelEvent(2001, pos, Block.getId(state));
        level.gameEvent(drone, GameEvent.BLOCK_DESTROY, pos);
        if (!dropEvent.isCanceled()) {
            state.spawnAfterBreak(level, pos, ItemStack.EMPTY, false);
            ExperienceOrb.award(level, Vec3.atCenterOf(pos), dropEvent.getDroppedExperience());
        }
        return result != null;
    }

    private static boolean unchanged(ServerLevel level, BlockPos pos, BlockState state, BlockEntity blockEntity) {
        return level.hasChunkAt(pos) && level.getBlockState(pos) == state && level.getBlockEntity(pos) == blockEntity;
    }

    private static ItemStackHandler plan(IItemHandlerModifiable inventory, List<ItemStack> loot) {
        ItemStackHandler simulated = new ItemStackHandler(VAULT_SLOTS);
        for (int slot = 0; slot < VAULT_SLOTS; slot++) {
            simulated.setStackInSlot(slot, inventory.getStackInSlot(slot).copy());
        }
        for (ItemStack stack : loot) {
            ItemStack remaining = stack.copy();
            for (int slot = 0; slot < VAULT_SLOTS && !remaining.isEmpty(); slot++) {
                remaining = simulated.insertItem(slot, remaining, false);
            }
            if (!remaining.isEmpty()) {
                return null;
            }
        }
        return simulated;
    }
}
