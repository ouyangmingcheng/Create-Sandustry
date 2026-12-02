package com.minechai.create_sandustry.compat.kaleidoscope;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.github.ysbbbbbb.kaleidoscopecookery.api.blockentity.IPot;
import com.github.ysbbbbbb.kaleidoscopecookery.blockentity.kitchen.PotBlockEntity;
import com.github.ysbbbbbb.kaleidoscopecookery.crafting.container.SimpleInput;
import com.github.ysbbbbbb.kaleidoscopecookery.crafting.recipe.FlexPotRecipe;
import com.github.ysbbbbbb.kaleidoscopecookery.init.ModBlocks;
import com.github.ysbbbbbb.kaleidoscopecookery.init.ModItems;
import com.github.ysbbbbbb.kaleidoscopecookery.init.ModRecipes;
import com.github.ysbbbbbb.kaleidoscopecookery.init.tag.TagMod;
import com.github.ysbbbbbb.kaleidoscopecookery.item.KitchenShovelItem;
import com.github.ysbbbbbb.kaleidoscopecookery.item.quality.Quality;
import com.github.ysbbbbbb.kaleidoscopecookery.item.quality.QualityEvaluator;
import com.github.ysbbbbbb.kaleidoscopecookery.item.quality.QualityUtils;
import com.minechai.create_sandustry.CreateSandustry;
import com.minechai.create_sandustry.registry.ModDataComponents;
import com.minechai.create_sandustry.registry.ModSounds;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CreateSandustry.MODID)
@PrefixGameTestTemplate(false)
public final class GoldenKitchenShovelGameTests {
    private static final String EVOLVE_COMMAND = "createsandustry evolve_kitchen_shovel";

    @GameTest(template = "steam_whistle_empty", templateNamespace = CreateSandustry.MODID)
    public static void goldenKitchenShovelCommandEvolvesHeldTool(GameTestHelper helper) {
        if (CookeryKitchenShovels.GOLDEN_KITCHEN_SHOVEL.isBound()) {
            CookeryTests.checkEvolutionCommand(helper);
        } else {
            var dispatcher = helper.getLevel().getServer().getCommands().getDispatcher();
            helper.assertTrue(dispatcher.findNode(List.of("createsandustry", "evolve_kitchen_shovel")) == null,
                    "The shovel command should only be available with Cookery");
            helper.succeed();
        }
    }

    @GameTest(template = "steam_whistle_empty", templateNamespace = CreateSandustry.MODID)
    public static void goldenKitchenShovelEvolvesAfterSixDifferentSuperbDishes(GameTestHelper helper) {
        if (CookeryKitchenShovels.GOLDEN_KITCHEN_SHOVEL.isBound()) {
            CookeryTests.checkEvolution(helper);
        } else {
            helper.succeed();
        }
    }

    @GameTest(template = "steam_whistle_empty", templateNamespace = CreateSandustry.MODID)
    public static void goldenKitchenShovelImprovesStirFryAndCanCarryOil(GameTestHelper helper) {
        if (CookeryKitchenShovels.GOLDEN_KITCHEN_SHOVEL.isBound()) {
            CookeryTests.checkCookingBonus(helper);
        } else {
            helper.succeed();
        }
    }

    private static final class CookeryTests {
        private static void checkEvolutionCommand(GameTestHelper helper) {
            ServerLevel level = helper.getLevel();
            try (FeedbackCapture feedback = new FeedbackCapture(level)) {
                ServerPlayer player = feedback.player;
                var commands = level.getServer().getCommands();
                var source = player.createCommandSourceStack().withPermission(2);
                ItemStack shovel = ModItems.KITCHEN_SHOVEL.toStack();
                shovel.setDamageValue(7);
                KitchenShovelItem.setHasOil(shovel, true);
                player.setItemInHand(InteractionHand.MAIN_HAND, shovel);
                ItemStack offhand = ModItems.KITCHEN_SHOVEL.toStack();
                player.setItemInHand(InteractionHand.OFF_HAND, offhand);

                commands.performPrefixedCommand(source.withPermission(0), EVOLVE_COMMAND);
                helper.assertTrue(player.getMainHandItem() == shovel && player.getOffhandItem() == offhand
                        && feedback.evolutions.isEmpty(), "The test command requires operator permission");

                commands.performPrefixedCommand(source, EVOLVE_COMMAND);
                ItemStack golden = player.getMainHandItem();
                helper.assertTrue(golden.is(CookeryKitchenShovels.GOLDEN_KITCHEN_SHOVEL.get())
                        && golden.getDamageValue() == 7 && KitchenShovelItem.hasOil(golden) && player.getOffhandItem() == offhand,
                        "The command should evolve a fresh main-hand shovel first and preserve its components");
                helper.assertTrue(feedback.evolutions.size() == 1 && feedback.hasSingleMessage("evolved"),
                        "The command should play the usual evolution feedback once");

                feedback.messages.clear();
                commands.performPrefixedCommand(source, EVOLVE_COMMAND);
                helper.assertTrue(player.getOffhandItem().is(CookeryKitchenShovels.GOLDEN_KITCHEN_SHOVEL.get())
                        && feedback.evolutions.size() == 2 && feedback.hasSingleMessage("evolved"),
                        "The off-hand shovel should evolve when it is the only held ordinary shovel");
                helper.assertFalse(feedback.receivedParticles, "Evolving a shovel in either hand must not emit particles");
                ItemStack spare = ModItems.KITCHEN_SHOVEL.toStack();
                player.getInventory().setItem(1, spare);
                feedback.messages.clear();
                commands.performPrefixedCommand(source, EVOLVE_COMMAND);
                helper.assertTrue(player.getInventory().getItem(1) == spare && feedback.evolutions.size() == 2
                        && feedback.messages.isEmpty(), "The command must only affect ordinary shovels held in a hand");
            }
            helper.succeed();
        }

        private static void checkEvolution(GameTestHelper helper) {
            ServerLevel level = helper.getLevel();
            try (FeedbackCapture feedback = new FeedbackCapture(level)) {
                ServerPlayer player = feedback.player;
                PotBlockEntity pot = placePot(helper);
                ItemStack shovel = ModItems.KITCHEN_SHOVEL.toStack();
                Component customName = Component.literal("Kitchen test shovel");
                shovel.set(DataComponents.CUSTOM_NAME, customName);
                shovel.setDamageValue(12);
                player.setItemInHand(InteractionHand.MAIN_HAND, shovel);

                String[] dishes = {"candied_potato", "fondant_spider_eye", "slime_ball_meal",
                        "sweet_and_sour_ender_pearls", "sticky_candy", "fondant_pie"};
                cook(level, pot, player, dishes[0], Quality.SUPERB, false);
                helper.assertTrue(progress(shovel) == 0, "An unfinished stir count must not award a dish");
                cook(level, pot, player, dishes[0], Quality.SUPERB, true);
                cook(level, pot, player, dishes[0], Quality.SUPERB, true);
                helper.assertTrue(progress(shovel) == 1, "A repeated dish must count only once");
                cook(level, pot, player, dishes[1], Quality.EXCELLENT, true);
                helper.assertTrue(progress(shovel) == 1, "Excellent is below Superb");

                for (int i = 1; i < dishes.length - 1; i++) {
                    cook(level, pot, player, dishes[i], Quality.SUPERB, true);
                    helper.assertTrue(progress(shovel) == i + 1, "One new dish should advance the shovel: " + dishes[i]);
                }
                KitchenShovelItem.setHasOil(shovel, true);
                helper.assertTrue(feedback.evolutions.isEmpty() && feedback.dings.isEmpty() && feedback.messages.isEmpty(),
                        "Partial progress and repeated dishes must not play shovel feedback");
                startCooking(level, pot, player, dishes[5], Quality.SUPERB, true);
                pot.loadWithComponents(pot.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
                player.setItemInHand(InteractionHand.MAIN_HAND, Items.BOWL.getDefaultInstance());
                player.getInventory().setItem(1, ItemStack.parseOptional(level.registryAccess(),
                        (CompoundTag) shovel.save(level.registryAccess())));
                finishCooking(level, pot);
                ItemStack golden = player.getInventory().getItem(1);
                helper.assertTrue(golden.is(CookeryKitchenShovels.GOLDEN_KITCHEN_SHOVEL.get()),
                        "The original shovel must evolve even when a bowl is selected for serving");
                helper.assertTrue(golden.getDamageValue() == 12 && golden.getHoverName().equals(customName)
                        && KitchenShovelItem.hasOil(golden) && progress(golden) == 0,
                        "Evolution must retain damage, name and oil while clearing progress");
                helper.assertTrue(pot.takeOutProduct(level, player, player.getMainHandItem()), "A bowl should serve the finished dish");
                helper.assertTrue(feedback.evolutions.size() == 1 && feedback.evolutions.getFirst().distanceTo(player.getEyePosition()) < 1
                        && feedback.dings.isEmpty() && feedback.hasSingleMessage("evolved"),
                        "Evolution must chime at the player and show the evolution message exactly once, including after serving");
                helper.succeed();
            } catch (RuntimeException e) {
                CreateSandustry.LOGGER.error("Golden kitchen shovel progression test failed", e);
                throw e;
            }
        }

        private static void checkCookingBonus(GameTestHelper helper) {
            ServerLevel level = helper.getLevel();
            try (FeedbackCapture feedback = new FeedbackCapture(level)) {
                checkCookingBonus(helper, level, feedback);
            }
        }

        private static void checkCookingBonus(GameTestHelper helper, ServerLevel level, FeedbackCapture feedback) {
            ServerPlayer player = feedback.player;
            PotBlockEntity pot = placePot(helper);
            player.setPos(Vec3.atCenterOf(pot.getBlockPos()));
            ItemStack golden = CookeryKitchenShovels.GOLDEN_KITCHEN_SHOVEL.toStack();
            player.setItemInHand(InteractionHand.MAIN_HAND, golden);
            helper.assertTrue(golden.is(TagMod.KITCHEN_SHOVEL) && golden.is(TagMod.KITCHEN_SHOVELS) && golden.is(ItemTags.SHOVELS),
                    "The golden item must support stir-frying, oil interactions and shovel tags");
            KitchenShovelItem.setHasOil(golden, true);
            helper.assertTrue(pot.onPlaceOil(level, player, golden) && !KitchenShovelItem.hasOil(golden),
                    "The wok must accept oil carried by the golden shovel");

            boolean improved = false;
            boolean unchanged = false;
            for (int attempt = 0; attempt < 64 && !(improved && unchanged); attempt++) {
                feedback.messages.clear();
                feedback.dings.clear();
                feedback.sparks.clear();
                cook(level, pot, player, "candied_potato", Quality.EXCELLENT, true);
                pot.tick(level);
                Quality result = QualityUtils.getQuality(pot.getResult());
                if (result == Quality.SUPERB) {
                    feedback.assertSparksScatter(helper, pot.getBlockPos());
                    helper.assertTrue(feedback.dings.size() == 1 && BlockPos.containing(feedback.dings.getFirst()).equals(pot.getBlockPos())
                            && feedback.hasSingleMessage("superb"), "A bonus to Superb must ring once at the wok and notify its cook");
                } else {
                    helper.assertTrue(feedback.sparks.isEmpty() && feedback.dings.isEmpty() && feedback.messages.isEmpty(),
                            "An unchanged dish must not trigger quality feedback");
                }
                improved |= result == Quality.SUPERB;
                unchanged |= result == Quality.EXCELLENT;
            }
            helper.assertTrue(improved && unchanged, "The bonus must sometimes raise Excellent to Superb");
            feedback.messages.clear();
            feedback.dings.clear();
            feedback.sparks.clear();
            cook(level, pot, player, "candied_potato", Quality.SUPERB, true);
            helper.assertTrue(feedback.sparks.isEmpty() && feedback.dings.isEmpty() && feedback.messages.isEmpty(),
                    "Naturally Superb dishes must not trigger quality feedback");
            for (int attempt = 0; attempt < 64 && feedback.dings.isEmpty(); attempt++) {
                cook(level, pot, player, "candied_potato", Quality.STANDARD, true);
                helper.assertTrue(feedback.dings.size() == (QualityUtils.getQuality(pot.getResult()) == Quality.EXCELLENT ? 1 : 0),
                        "The wok should ring exactly when Standard rises to Excellent");
            }
            helper.assertTrue(feedback.dings.size() == 1 && feedback.messages.isEmpty() && feedback.evolutions.isEmpty(),
                    "An upgrade below Superb should only play feedback at the wok");
            feedback.assertSparksScatter(helper, pot.getBlockPos());
            helper.succeed();
        }

        private static final class FeedbackCapture implements AutoCloseable {
            private final List<Vec3> evolutions = new ArrayList<>();
            private final List<Vec3> dings = new ArrayList<>();
            private final List<ClientboundLevelParticlesPacket> sparks = new ArrayList<>();
            private boolean receivedParticles;
            private final List<Component> messages = new ArrayList<>();
            private final ServerPlayer player;

            private FeedbackCapture(ServerLevel level) {
                var server = level.getServer();
                GameProfile profile = new GameProfile(UUID.randomUUID(), "SandustryCook");
                CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
                player = new ServerPlayer(server, level, profile, cookie.clientInformation()) {
                    @Override
                    public void displayClientMessage(Component message, boolean overlay) {
                        if (overlay) messages.add(message);
                        super.displayClientMessage(message, overlay);
                    }
                };
                player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player, cookie) {
                    @Override
                    public void send(Packet<?> packet) {
                        if (packet instanceof ClientboundLevelParticlesPacket particles) {
                            receivedParticles = true;
                            if (particles.getParticle() == CookeryKitchenShovels.GOLDEN_WOK_SPARK.get()) {
                                sparks.add(particles);
                            }
                        }
                        super.send(packet);
                    }
                };
                playersByUuid(level).put(player.getUUID(), player);
                level.players().add(player);
                NeoForge.EVENT_BUS.register(this);
            }

            @SubscribeEvent
            public void onSound(PlayLevelSoundEvent.AtPosition event) {
                if (event.getLevel() != player.serverLevel() || event.getSound() == null) return;
                if (event.getSound().value() == ModSounds.KITCHEN_SHOVEL_EVOLVE.get()) evolutions.add(event.getPosition());
                if (event.getSound().value() == ModSounds.KITCHEN_SHOVEL_QUALITY_UP.get()) dings.add(event.getPosition());
            }

            private boolean hasSingleMessage(String suffix) {
                return messages.size() == 1 && messages.getFirst().getContents() instanceof TranslatableContents contents
                        && contents.getKey().equals("message.createsandustry.golden_kitchen_shovel." + suffix);
            }

            private void assertSparksScatter(GameTestHelper helper, BlockPos pos) {
                var quadrants = new HashSet<Integer>();
                for (var spark : sparks) {
                    double dx = spark.getX() - (pos.getX() + 0.5);
                    double dz = spark.getZ() - (pos.getZ() + 0.5);
                    helper.assertTrue(Math.hypot(dx, dz) > 0.2 && spark.getY() > pos.getY() + 0.25
                            && spark.getCount() == 0 && spark.getYDist() > 0 && dx * spark.getXDist() + dz * spark.getZDist() > 0,
                            "Golden sparks should start around the rim and travel outwards and upwards");
                    quadrants.add((dx >= 0 ? 2 : 0) + (dz >= 0 ? 1 : 0));
                }
                helper.assertTrue(quadrants.size() == 4, "Golden sparks must spread to all sides of the wok");
            }

            @Override
            public void close() {
                NeoForge.EVENT_BUS.unregister(this);
                player.serverLevel().players().remove(player);
                playersByUuid(player.serverLevel()).remove(player.getUUID());
            }
        }

        @SuppressWarnings("unchecked")
        private static Map<UUID, ServerPlayer> playersByUuid(ServerLevel level) {
            // Mock connections cannot negotiate the optional mods' login payloads.
            try {
                var field = PlayerList.class.getDeclaredField("playersByUUID");
                field.setAccessible(true);
                return (Map<UUID, ServerPlayer>) field.get(level.getServer().getPlayerList());
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Cannot register the test player", e);
            }
        }

        private static PotBlockEntity placePot(GameTestHelper helper) {
            BlockPos pos = new BlockPos(1, 2, 1);
            helper.setBlock(pos.below(), Blocks.CAMPFIRE);
            helper.setBlock(pos, ModBlocks.POT.get());
            return (PotBlockEntity) helper.getBlockEntity(pos);
        }

        private static int progress(ItemStack shovel) {
            KitchenShovelProgress progress = shovel.get(ModDataComponents.KITCHEN_SHOVEL_PROGRESS.get());
            return progress == null ? 0 : progress.dishes().size();
        }

        private static void cook(ServerLevel level, PotBlockEntity pot, ServerPlayer player,
                                 String dish, Quality quality, boolean stirFully) {
            startCooking(level, pot, player, dish, quality, stirFully);
            finishCooking(level, pot);
        }

        private static void startCooking(ServerLevel level, PotBlockEntity pot, ServerPlayer player,
                                         String dish, Quality quality, boolean stirFully) {
            ResourceLocation recipeId = ResourceLocation.fromNamespaceAndPath("kaleidoscope_cookery", "flex_pot/" + dish);
            FlexPotRecipe recipe = (FlexPotRecipe) level.getRecipeManager().byKey(recipeId).orElseThrow().value();
            pot.reset();
            pot.onPlaceOil(level, player, ModItems.OIL.toStack());
            pot.addAllIngredients(findIngredients(level, recipe, recipeId, quality), player);
            ItemStack shovel = player.getMainHandItem();
            pot.onShovelHit(level, player, shovel);
            if (stirFully) {
                for (int stir = 1; stir < recipe.stirFryCount(); stir++) {
                    pot.onShovelHit(level, player, shovel);
                }
            }
            if (!pot.getResult().is(recipe.result().getItem()) || QualityUtils.getQuality(pot.getResult()) != quality) {
                throw new IllegalStateException("Unexpected result for " + recipeId + ": " + pot.getResult()
                        + " (" + QualityUtils.getQuality(pot.getResult()) + ")");
            }
        }

        private static List<ItemStack> findIngredients(ServerLevel level, FlexPotRecipe recipe,
                                                       ResourceLocation recipeId, Quality quality) {
            List<ItemStack[]> ingredients = recipe.ingredients().stream()
                    .filter(ingredient -> !ingredient.isEmpty())
                    .map(ingredient -> ingredient.getItems())
                    .toList();
            ItemStack first = ingredients.getFirst()[0];
            boolean singleIngredient = ingredients.size() == 1;
            ItemStack second = singleIngredient ? ItemStack.EMPTY : ingredients.get(1)[0];
            for (int firstCount = 1; firstCount <= 9; firstCount++) {
                int maxSecond = singleIngredient ? 0 : 9 - firstCount;
                for (int secondCount = singleIngredient ? 0 : 1; secondCount <= maxSecond; secondCount++) {
                    List<ItemStack> inputs = NonNullList.withSize(9, ItemStack.EMPTY);
                    for (int index = 0; index < firstCount + secondCount; index++) {
                        inputs.set(index, (index < firstCount ? first : second).copy());
                    }
                    if (QualityEvaluator.evaluate(inputs, recipe.ingredients(), recipeId, level.getSeed()) != quality) {
                        continue;
                    }
                    SimpleInput recipeInput = new SimpleInput(inputs);
                    var manager = level.getRecipeManager();
                    // Exact recipes take precedence over the quality-bearing flexible recipes.
                    if (manager.getRecipeFor(ModRecipes.POT_RECIPE, recipeInput, level).isEmpty()
                            && manager.getRecipeFor(ModRecipes.FLEX_POT_RECIPE, recipeInput, level)
                                    .filter(match -> match.id().equals(recipeId)).isPresent()) {
                        return inputs;
                    }
                }
            }
            throw new IllegalStateException("No inputs yield " + quality + " for " + recipeId);
        }

        private static void finishCooking(ServerLevel level, PotBlockEntity pot) {
            int ticks = pot.getCurrentTick();
            for (int tick = 0; tick < ticks; tick++) {
                pot.tick(level);
            }
            if (pot.getStatus() != IPot.FINISHED) {
                throw new IllegalStateException("The wok did not reach its finished state");
            }
        }
    }
}
