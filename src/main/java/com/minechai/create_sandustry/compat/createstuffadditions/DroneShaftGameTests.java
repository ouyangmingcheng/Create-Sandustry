package com.minechai.create_sandustry.compat.createstuffadditions;

import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

import com.minechai.create_sandustry.CreateSandustry;
import com.mojang.authlib.GameProfile;
import net.mcreator.createstuffadditions.entity.BrassDroneEntity;
import net.mcreator.createstuffadditions.entity.VaultModuleEntity;
import net.mcreator.createstuffadditions.init.CreateSaModEntities;
import net.mcreator.createstuffadditions.init.CreateSaModItems;
import net.mcreator.createstuffadditions.procedures.BrassDroneOnEntityTickUpdateProcedure;
import net.mcreator.createstuffadditions.procedures.FanModuleOnEntityTickUpdateProcedure;
import net.mcreator.createstuffadditions.procedures.MagnetModuleOnEntityTickUpdateProcedure;
import net.mcreator.createstuffadditions.world.inventory.VaultModuleGUIMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CreateSandustry.MODID)
@PrefixGameTestTemplate(false)
public final class DroneShaftGameTests {
    private DroneShaftGameTests() {}

    @GameTest(template = "time_bearing_empty", templateNamespace = CreateSandustry.MODID, timeoutTicks = 120)
    public static void shaftMiningReturnsAtBedrockAndRestoresPassengers(GameTestHelper helper) {
        if (ModList.get().isLoaded("create_sa")) {
            Scenarios.bedrockAndSave(helper);
        } else {
            helper.succeed();
        }
    }

    @GameTest(template = "time_bearing_empty", templateNamespace = CreateSandustry.MODID, timeoutTicks = 120)
    public static void shaftMiningKeepsFullBlockAndRecallsOnlySelectedDrone(GameTestHelper helper) {
        if (ModList.get().isLoaded("create_sa")) {
            Scenarios.capacityAndRecall(helper);
        } else {
            helper.succeed();
        }
    }

    @GameTest(template = "time_bearing_empty", templateNamespace = CreateSandustry.MODID, timeoutTicks = 40)
    public static void ordinaryDroneControllerStillDrivesFanAndMagnet(GameTestHelper helper) {
        if (ModList.get().isLoaded("create_sa")) {
            Scenarios.normalModules(helper);
        }
        helper.succeed();
    }

    @GameTest(template = "time_bearing_empty", templateNamespace = CreateSandustry.MODID, timeoutTicks = 80)
    public static void shaftMiningChecksProtectionAndStoresMixedDrops(GameTestHelper helper) {
        if (ModList.get().isLoaded("create_sa")) {
            Scenarios.protectionAndMixedDrops(helper);
        } else {
            helper.succeed();
        }
    }

    @GameTest(template = "time_bearing_empty", templateNamespace = CreateSandustry.MODID, timeoutTicks = 420)
    public static void shaftMiningResumesAfterChunkUnload(GameTestHelper helper) {
        if (ModList.get().isLoaded("create_sa")) {
            Scenarios.chunkReload(helper);
        } else {
            helper.succeed();
        }
    }

    private static final class Scenarios {
        private static void bedrockAndSave(GameTestHelper helper) {
            ShaftTestPlayer player = testPlayer(helper);
            BlockPos home = helper.absolutePos(new BlockPos(1, 7, 1));
            prepareColumn(helper, home);
            helper.getLevel().setBlockAndUpdate(home.below(), Blocks.DIRT.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(home.below(3), Blocks.DIRT.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(home.below(4), Blocks.BEDROCK.defaultBlockState());
            BrassDroneEntity drone = equip(helper, home, player);
            ItemStack controller = new ItemStack(CreateSaModItems.DRONE_CONTROLLER.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, controller);
            useController(player);
            helper.assertTrue(!DroneShaftMining.isActive(drone), "Ordinary right-click should keep the original mode");
            player.setShiftKeyDown(true);
            useController(player);
            player.setShiftKeyDown(false);
            helper.assertTrue(!DroneShaftMining.isActive(drone), "Sneaking right-click should change mode without starting");
            drone.setNoGravity(false);
            BlockPos clicked = home.below();
            player.gameMode.useItemOn(player, helper.getLevel(), controller, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(clicked), Direction.UP, clicked, false));
            helper.assertTrue(DroneShaftMining.isActive(drone) && ((DroneShaftState) drone).createsandustry$isFlyingShaft(),
                    "Right-clicking a block in shaft mode should start the selected drone and sync the flight");
            player.setYRot(173);
            player.setXRot(-80);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.getInventory().setItem(2, controller);
            helper.runAfterDelay(25, () -> {
                player.getInventory().setItem(2, ItemStack.EMPTY);
                player.setItemInHand(InteractionHand.MAIN_HAND, controller);
                CustomData.update(DataComponents.CUSTOM_DATA, controller, data -> data.putDouble("tagReach", 16));
            });
            helper.runAfterDelay(13, () -> {
                CompoundTag save = new CompoundTag();
                helper.assertTrue(drone.save(save), "Drone could not be saved");
                for (Entity passenger : drone.getPassengers()) {
                    passenger.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                }
                drone.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                var copy = (BrassDroneEntity) EntityType.loadEntityRecursive(save, helper.getLevel(), Function.identity());
                helper.assertTrue(copy != null && DroneShaftMining.isActive(copy)
                        && copy.getPassengers().size() == 2, "Active task and paired modules did not round-trip");
                helper.assertTrue(vault(copy).getCombinedInventory().getStackInSlot(0).getCount() == 1,
                        "Mined dirt did not round-trip with the vault");
                helper.assertTrue(helper.getLevel().tryAddFreshEntityWithPassengers(copy), "Saved drone did not reload");
            });
            helper.runAfterDelay(80, () -> {
                var restored = (BrassDroneEntity) helper.getLevel().getEntity(drone.getUUID());
                helper.assertTrue(restored != null && !DroneShaftMining.isActive(restored), "Drone did not finish returning");
                helper.assertTrue(!restored.isShiftKeyDown() && !restored.isNoGravity() && restored.getY() >= home.getY()
                                && restored.position().distanceTo(Vec3.atBottomCenterOf(home)) > 1,
                        "Drone should leave the excavated column and return to normal following");
                helper.assertTrue(controller.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                                .copyTag().getDouble("tagReach") == 0,
                        "Returning to the owner should clear prior crosshair control");
                Vec3 previousVelocity = restored.getDeltaMovement();
                Vec3 towardOwner = player.position().add(0, 2.8, 0).subtract(restored.position());
                BrassDroneOnEntityTickUpdateProcedure.execute(helper.getLevel(), restored);
                helper.assertTrue(restored.getDeltaMovement().subtract(previousVelocity).dot(towardOwner) > 0,
                        "The original flight procedure should steer toward the owner after the task");
                helper.assertTrue(helper.getLevel().getBlockState(home.below(4)).is(Blocks.BEDROCK), "Bedrock was broken");
                helper.assertTrue(vault(restored).getCombinedInventory().getStackInSlot(0).getCount() == 2,
                        "Both dirt drops should merge in the vault");
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.interactOn(vault(restored), InteractionHand.MAIN_HAND);
                helper.assertTrue(player.openedMenu instanceof VaultModuleGUIMenu
                                && player.openedMenu.getSlot(0).getItem().getCount() == 2,
                        "Original vault interaction did not open the menu backed by the mined inventory");
                player.remove(Entity.RemovalReason.DISCARDED);
                helper.succeed();
            });
        }

        private static void capacityAndRecall(GameTestHelper helper) {
            ServerPlayer player = testPlayer(helper);
            BlockPos home = helper.absolutePos(new BlockPos(1, 8, 1));
            BlockPos otherHome = home.east(3);
            prepareColumn(helper, home);
            prepareColumn(helper, otherHome);
            helper.getLevel().setBlockAndUpdate(home.below(), Blocks.MELON.defaultBlockState());
            BrassDroneEntity full = equip(helper, home, player);
            BrassDroneEntity other = equip(helper, otherHome, player);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CreateSaModItems.DRONE_CONTROLLER.get()));
            player.setShiftKeyDown(true);
            useController(player);
            player.setShiftKeyDown(false);
            helper.assertTrue(!DroneShaftMining.isActive(full) && !DroneShaftMining.isActive(other),
                    "An unbound controller must not choose automatically between two shaft drones");
            var inventory = vault(full).getCombinedInventory();
            inventory.setStackInSlot(0, new ItemStack(Items.MELON_SLICE, 63));
            for (int slot = 1; slot < 9; slot++) {
                inventory.setStackInSlot(slot, new ItemStack(Items.COBBLESTONE, 64));
            }
            chooseAndStart(helper, player, other);
            ItemStack otherController = player.getMainHandItem();
            chooseAndStart(helper, player, full);
            helper.runAfterDelay(16, () -> {
                helper.assertTrue(helper.getLevel().getBlockState(home.below()).is(Blocks.MELON),
                        "A melon was broken with space for only one slice");
                helper.assertTrue(inventory.getStackInSlot(0).getCount() == 63, "Simulation partially inserted loot");
                helper.assertTrue(DroneShaftMining.isActive(other),
                        "The inventory limit affected the wrong task");
                player.setItemInHand(InteractionHand.MAIN_HAND, otherController);
                useController(player);
                BlockPos obstruction = other.blockPosition().above();
                Vec3 waiting = other.position();
                helper.getLevel().setBlockAndUpdate(obstruction, Blocks.STONE.defaultBlockState());
                helper.runAfterDelay(10, () -> {
                    helper.assertTrue(DroneShaftMining.isActive(other) && other.position().equals(waiting),
                            "Returning drone moved through the obstruction");
                    helper.getLevel().setBlockAndUpdate(obstruction, Blocks.AIR.defaultBlockState());
                });
            });
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(!DroneShaftMining.isActive(full) && !DroneShaftMining.isActive(other)
                        && !other.isShiftKeyDown(), "The full drone and manually recalled drone should resume following");
                player.remove(Entity.RemovalReason.DISCARDED);
                helper.succeed();
            });
        }

        private static void normalModules(GameTestHelper helper) {
            var level = helper.getLevel();
            var player = testPlayer(helper);
            var drone = CreateSaModEntities.BRASS_DRONE.get().create(level);
            var fan = CreateSaModEntities.FAN_MODULE.get().create(level);
            var magnet = CreateSaModEntities.MAGNET_MODULE.get().create(level);
            drone.setPos(player.position().add(2, 0, 0));
            drone.tame(player);
            level.addFreshEntity(drone);
            level.addFreshEntity(fan);
            level.addFreshEntity(magnet);
            helper.assertTrue(fan.startRiding(drone) && !magnet.startRiding(drone), "Fan should still use a single mount");
            drone.positionRider(fan);
            Vec3 point = fan.position().add(1, -1, 0);
            ItemEntity item = new ItemEntity(level, point.x, point.y, point.z, new ItemStack(Items.IRON_INGOT));
            level.addFreshEntity(item);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CreateSaModItems.DRONE_CONTROLLER.get()));
            useController(player);
            BrassDroneOnEntityTickUpdateProcedure.execute(level, drone);
            helper.assertTrue(!DroneShaftMining.isActive(drone) && drone.getDeltaMovement().x < 0,
                    "An idle drone should follow the owner using the original controller");
            FanModuleOnEntityTickUpdateProcedure.execute(level, fan);
            helper.assertTrue(item.getDeltaMovement().x > 0, "Fan should still push item entities");
            fan.stopRiding();
            helper.assertTrue(magnet.startRiding(drone), "Magnet should still mount alone");
            drone.positionRider(magnet);
            MagnetModuleOnEntityTickUpdateProcedure.execute(level, magnet);
            helper.assertTrue(item.getDeltaMovement().x < 0, "Magnet should still pull item entities");
            player.remove(Entity.RemovalReason.DISCARDED);
        }

        private static void protectionAndMixedDrops(GameTestHelper helper) {
            var level = helper.getLevel();
            var player = testPlayer(helper);
            BlockPos home = helper.absolutePos(new BlockPos(1, 8, 1));
            prepareColumn(helper, home);
            level.setBlockAndUpdate(home.below(), Blocks.DIRT.defaultBlockState());
            level.setBlockAndUpdate(home.below(2), Blocks.DIRT.defaultBlockState());
            BrassDroneEntity drone = equip(helper, home, player);
            Consumer<BlockEvent.BreakEvent> protect = event -> {
                if (event.getLevel() == level && event.getPos().equals(home.below(2)) && event.getPlayer() == player) {
                    event.setCanceled(true);
                }
            };
            Consumer<BlockDropsEvent> mixedLoot = event -> {
                if (event.getLevel() == level && event.getPos().equals(home.below()) && event.getBreaker() == drone) {
                    Vec3 drop = Vec3.atCenterOf(event.getPos());
                    event.getDrops().add(new ItemEntity(level, drop.x, drop.y, drop.z, new ItemStack(Items.GOLD_NUGGET)));
                }
            };
            NeoForge.EVENT_BUS.addListener(protect);
            NeoForge.EVENT_BUS.addListener(mixedLoot);
            chooseAndStart(helper, player, drone);
            helper.runAfterDelay(55, () -> {
                NeoForge.EVENT_BUS.unregister(protect);
                NeoForge.EVENT_BUS.unregister(mixedLoot);
                player.remove(Entity.RemovalReason.DISCARDED);
                var inventory = vault(drone).getCombinedInventory();
                helper.assertTrue(level.getBlockState(home.below(2)).is(Blocks.DIRT), "Cancelled break removed dirt");
                helper.assertTrue(inventory.getStackInSlot(0).is(Items.DIRT)
                        && inventory.getStackInSlot(0).getCount() == 1
                        && inventory.getStackInSlot(1).is(Items.GOLD_NUGGET),
                        "Mixed drops did not enter separate slots or protected dirt entered the vault");
                helper.assertTrue(!DroneShaftMining.isActive(drone), "Protected block did not cause return");
                helper.succeed();
            });
        }

        private static void chunkReload(GameTestHelper helper) {
            var level = helper.getLevel();
            var player = testPlayer(helper);
            ChunkPos chunk = new ChunkPos(helper.absolutePos(new BlockPos(0, 6, 0)).east(768));
            BlockPos home = chunk.getBlockAt(8, 96, 8);
            level.setChunkForced(chunk.x, chunk.z, true);
            level.setBlockAndUpdate(home.below(), Blocks.DIRT.defaultBlockState());
            level.setBlockAndUpdate(home.below(10), Blocks.DIRT.defaultBlockState());
            level.setBlockAndUpdate(home.below(11), Blocks.BEDROCK.defaultBlockState());
            helper.startSequence().thenWaitUntil(() -> helper.assertTrue(level.isPositionEntityTicking(home),
                            "The forced shaft chunk is not yet ticking"))
                    .thenExecute(() -> startChunkReload(helper, home, chunk, player));
        }

        private static void startChunkReload(GameTestHelper helper, BlockPos home, ChunkPos chunk, ServerPlayer player) {
            var level = helper.getLevel();
            BrassDroneEntity original = equip(helper, home, player);
            UUID droneId = original.getUUID();
            chooseAndStart(helper, player, original);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(level.getBlockState(home.below()).isAir(),
                            "Drone has not yet mined the first dirt block"))
                    .thenExecute(() -> level.setChunkForced(chunk.x, chunk.z, false))
                    .thenWaitUntil(() -> helper.assertTrue(!level.hasChunkAt(home) && level.getEntity(droneId) == null,
                            "The shaft chunk and its entities have not unloaded"))
                    .thenExecute(() -> {
                        level.setChunkForced(chunk.x, chunk.z, true);
                        player.setPos(Vec3.atBottomCenterOf(home.west(3)));
                        helper.assertTrue(level.getBlockState(home.below(10)).is(Blocks.DIRT),
                                "The lower block was mined before the chunk was reloaded");
                    })
                    .thenWaitUntil(() -> helper.assertTrue(level.getEntity(droneId) instanceof BrassDroneEntity restored
                                    && restored != original && DroneShaftMining.isActive(restored),
                            "A saved, active drone has not reloaded"))
                    .thenWaitUntil(() -> helper.assertTrue(level.getEntity(droneId) instanceof BrassDroneEntity restored
                                    && !DroneShaftMining.isActive(restored),
                            "The reloaded drone has not completed its task"))
                    .thenExecute(() -> {
                        var restored = (BrassDroneEntity) level.getEntity(droneId);
                        helper.assertTrue(restored.getY() >= home.getY() && !restored.isShiftKeyDown()
                                        && vault(restored).getCombinedInventory().getStackInSlot(0).getCount() == 2,
                                "After reload the drone should mine the remaining block and return with both drops");
                        level.setChunkForced(chunk.x, chunk.z, false);
                        player.remove(Entity.RemovalReason.DISCARDED);
                    })
                    .thenSucceed();
        }

        private static ShaftTestPlayer testPlayer(GameTestHelper helper) {
            var level = helper.getLevel();
            ShaftTestPlayer player = new ShaftTestPlayer(level);
            player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(0, 10, 0))));
            level.addNewPlayer(player);
            return player;
        }

        private static void useController(ServerPlayer player) {
            player.gameMode.useItem(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
        }

        private static void prepareColumn(GameTestHelper helper, BlockPos home) {
            for (int y = -8; y <= 2; y++) {
                helper.getLevel().setBlockAndUpdate(home.above(y), Blocks.AIR.defaultBlockState());
            }
        }

        private static BrassDroneEntity equip(GameTestHelper helper, BlockPos home, ServerPlayer player) {
            var level = helper.getLevel();
            var drone = CreateSaModEntities.BRASS_DRONE.get().create(level);
            drone.setPos(Vec3.atBottomCenterOf(home));
            drone.tame(player);
            drone.setNoGravity(true);
            drone.setShiftKeyDown(true);
            level.addFreshEntity(drone);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CreateSaModItems.BRASS_DRILL_HEAD.get()));
            player.interactOn(drone, InteractionHand.MAIN_HAND);
            helper.assertTrue(drone.getPassengers().size() == 1, "Original drill install did not mount");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CreateSaModItems.VAULT_COMPONENT.get()));
            player.interactOn(drone, InteractionHand.MAIN_HAND);
            helper.assertTrue(drone.getPassengers().size() == 2, "Drill and vault did not mount together");
            Entity drill = drone.getFirstPassenger();
            VaultModuleEntity storage = vault(drone);
            drone.positionRider(drill);
            drone.positionRider(storage);
            helper.assertTrue(drill.position().distanceTo(drone.position().add(0, 0.01, 0)) < 0.01
                    && storage.position().distanceTo(drone.position().add(0, 0.5, 0)) < 0.01,
                    "Paired mounts should have separate heights within the same shaft column");
            return drone;
        }

        private static VaultModuleEntity vault(BrassDroneEntity drone) {
            return (VaultModuleEntity) drone.getPassengers().stream()
                    .filter(VaultModuleEntity.class::isInstance).findFirst().orElseThrow();
        }

        private static void chooseAndStart(GameTestHelper helper, ServerPlayer player, BrassDroneEntity drone) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CreateSaModItems.DRONE_CONTROLLER.get()));
            player.setShiftKeyDown(true);
            player.interactOn(drone, InteractionHand.MAIN_HAND);
            player.setShiftKeyDown(false);
            useController(player);
            helper.assertTrue(DroneShaftMining.isActive(drone), "Controller did not start the shaft task");
        }
    }

    private static final class ShaftTestPlayer extends FakePlayer {
        private AbstractContainerMenu openedMenu;

        private ShaftTestPlayer(ServerLevel level) {
            super(level, new GameProfile(UUID.randomUUID(), "shaft-test"));
        }

        @Override
        public OptionalInt openMenu(MenuProvider provider, Consumer<RegistryFriendlyByteBuf> extraData) {
            openedMenu = provider.createMenu(1, getInventory(), this);
            return OptionalInt.of(1);
        }
    }
}
