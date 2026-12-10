package com.minechai.create_sandustry.content.crushing;

import com.google.gson.JsonParser;
import com.minechai.create_sandustry.CreateSandustry;
import com.minechai.create_sandustry.registry.ModRecipeTypes;
import com.mojang.serialization.JsonOps;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltPart;
import com.simibubi.create.content.kinetics.belt.BeltSlope;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.kinetics.crusher.CrushingRecipe;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlock;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlockEntity;
import com.simibubi.create.content.kinetics.millstone.MillingRecipe;
import com.simibubi.create.content.logistics.funnel.FunnelBlock;
import com.simibubi.create.content.logistics.funnel.FunnelBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

@GameTestHolder(CreateSandustry.MODID)
@PrefixGameTestTemplate(false)
public final class TagCrushingGameTests {
    private static final BlockPos POS = new BlockPos(1, 2, 1);
    private static final ResourceLocation ID = id("test_tag_crushing");
    private static final TagKey<Item> TAG = TagKey.create(Registries.ITEM, id("test_crushing_results"));
    private static final Item INPUT = Items.LIGHT_BLUE_STAINED_GLASS_PANE;

    @GameTest(template = "steam_whistle_empty")
    public static void tagCrushingCodecsAndUniformIndex(GameTestHelper test) {
        var registries = test.getLevel().registryAccess();
        var ops = registries.createSerializationContext(JsonOps.INSTANCE);
        var serializer = ModRecipeTypes.TAG_CRUSHING.get();
        String json = """
                {"ingredients":[{"item":"minecraft:light_blue_stained_glass_pane"}],
                 "processing_time":37,"result":{"tag":"createsandustry:test_crushing_results"}}
                """;
        TagCrushingRecipe recipe = serializer.codec().codec().parse(ops, JsonParser.parseString(json)).getOrThrow();
        test.assertTrue(recipe.getType() == AllRecipeTypes.CRUSHING.getType()
                && recipe.getSerializer() == serializer && recipe.getProcessingDuration() == 37
                && recipe.resultTag().equals(TAG), "JSON recipe must share Create's type and preserve the tag");
        test.assertTrue(!CrushingRecipe.class.isInstance(recipe),
                "Add-ons that copy fixed-output CrushingRecipe instances must skip deferred tag recipes");
        for (String invalid : List.of("0", "2", "1.5")) {
            String invalidJson = json.replace("\"tag\":", "\"count\":" + invalid + ",\"tag\":");
            test.assertTrue(serializer.codec().codec().parse(ops, JsonParser.parseString(invalidJson)).isError(),
                    "Accepted invalid result.count " + invalid);
        }
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            serializer.streamCodec().encode(buffer, recipe);
            var decoded = serializer.streamCodec().decode(buffer);
            test.assertTrue(decoded.resultTag().equals(TAG) && decoded.getProcessingDuration() == 37
                            && decoded.getIngredients().getFirst().test(new ItemStack(INPUT)) && !buffer.isReadable(),
                    "Recipe network round trip lost the tag, duration or ingredient");
            test.assertTrue(decoded.getResultItem(registries).isEmpty() && decoded.getRollableResults().isEmpty(),
                    "Preview must leave the tag result unresolved");
            var previousTags = itemTags();
            try {
                bindTag(List.of(Items.EMERALD.builtInRegistryHolder()));
                test.assertTrue(recipe.candidates(registries).size() == 1 && decoded.candidates(registries).isEmpty(),
                        "An unavailable server tag must suppress stale candidates on the client");
                buffer.clear();
                serializer.streamCodec().encode(buffer, recipe);
                var withAvailableTag = serializer.streamCodec().decode(buffer);
                test.assertTrue(withAvailableTag.candidates(registries).getFirst().value() == Items.EMERALD,
                        "An available server tag must use the synced registry's members");
            } finally {
                BuiltInRegistries.ITEM.bindTags(previousTags);
            }
        } finally {
            buffer.release();
        }

        List<Holder<Item>> all = candidateItems();
        for (int index = 0; index < all.size(); index++) {
            int selected = index;
            RandomSource fixed = new LegacyRandomSource(0) {
                @Override
                public int nextInt(int bound) {
                    test.assertTrue(bound == all.size(), "Draw used an incorrect bound");
                    return selected;
                }
            };
            ItemStack result = recipe.chooseResult(all, fixed);
            test.assertTrue(result.is(all.get(index)) && result.getCount() == 1, "Incorrect draw at index " + index);
        }
        test.assertTrue(recipe.chooseResult(all.subList(0, 1), RandomSource.create(0)).is(all.getFirst()),
                "A one-member tag must select its only member");
        test.succeed();
    }

    @GameTest(template = "steam_whistle_empty")
    public static void tagCrushingDeliversOverflowThroughFunnelAfterSave(GameTestHelper test) {
        withRecipeAndTag(test, recipe(INPUT), candidateItems(), () -> {
            var crusher = crusher(test);
            var funnelPos = POS.below();
            var chestPos = funnelPos.below();
            test.setBlock(chestPos, Blocks.CHEST);
            test.setBlock(funnelPos, AllBlocks.ANDESITE_FUNNEL.getDefaultState()
                    .setValue(FunnelBlock.FACING, Direction.UP));
            var funnel = test.<FunnelBlockEntity>getBlockEntity(funnelPos);
            funnel.tick();
            IItemHandler chest = capability(test, chestPos);
            for (int slot = 0; slot < chest.getSlots(); slot++) {
                chest.insertItem(slot, new ItemStack(Items.ROTTEN_FLESH, 64), false);
            }
            IItemHandler handler = capability(test, POS);
            test.assertTrue(handler.insertItem(0, new ItemStack(INPUT, 64), true).isEmpty()
                    && crusher.inventory.isEmpty(), "Simulation changed inventory or rejected a full stack");
            test.assertTrue(handler.insertItem(0, new ItemStack(INPUT, 64), false).isEmpty()
                    && crusher.inventory.remainingTime == 37, "Capability did not start the full batch with recipe time");
            settle(test, crusher);
            var expected = contents(crusher.inventory);
            test.assertTrue(expected.size() > 31 && count(expected) == 64 && crusher.inventory.getSlots() > 32,
                    "A batch with more than 31 distinct results must conserve all 64 items");
            crusher.tick();
            test.assertTrue(contents(crusher.inventory).equals(expected), "Blocked output changed settled items");
            test.assertTrue(handler.insertItem(0, new ItemStack(INPUT), false).is(INPUT), "Accepted an overlapping batch");

            var restored = restore(test, crusher);
            bindTag(List.of(Items.EMERALD.builtInRegistryHolder()));
            test.getLevel().getRecipeManager().replaceRecipes(List.of());
            for (int slot = 0; slot < chest.getSlots(); slot++) {
                chest.extractItem(slot, 64, false);
            }
            restored.tick();
            Map<Item, Integer> collected = contents(chest);
            contents(restored.inventory).forEach((item, count) -> collected.merge(item, count, Integer::sum));
            test.assertTrue(collected.equals(expected) && !contents(chest).isEmpty(),
                    "Reload or partial funnel delivery lost or rerolled items");
            drainFunnel(test, restored, chest, expected);
            test.assertTrue(restored.inventory.isEmpty() && restored.inventory.getSlots() == 32,
                    "A finished overflow batch must release the crusher and restore its slot count");
        });
        test.succeed();
    }

    @GameTest(template = "steam_whistle_empty")
    public static void tagCrushingDeliversToBeltWhenItRestarts(GameTestHelper test) {
        withRecipeAndTag(test, recipe(INPUT), List.of(Items.EMERALD.builtInRegistryHolder()), () -> {
            var crusher = crusher(test);
            var beltPos = POS.below();
            var beltState = AllBlocks.BELT.getDefaultState().setValue(BeltBlock.SLOPE, BeltSlope.HORIZONTAL)
                    .setValue(BeltBlock.HORIZONTAL_FACING, Direction.EAST);
            test.setBlock(beltPos, beltState.setValue(BeltBlock.PART, BeltPart.START));
            var belt = test.<BeltBlockEntity>getBlockEntity(beltPos);
            belt.setController(belt.getBlockPos());
            belt.beltLength = 2;
            test.setBlock(beltPos.east(), beltState.setValue(BeltBlock.PART, BeltPart.END));
            var end = test.<BeltBlockEntity>getBlockEntity(beltPos.east());
            end.setController(belt.getBlockPos());
            end.beltLength = 2;
            end.index = 1;

            capability(test, POS).insertItem(0, new ItemStack(INPUT, 64), false);
            settle(test, crusher);
            crusher.tick();
            test.assertTrue(contents(crusher.inventory).equals(Map.of(Items.EMERALD, 64)),
                    "A stopped belt must leave settled output in the crusher");
            belt.setSpeed(32);
            crusher.tick();
            belt.getInventory().tick();
            var transported = belt.getInventory().getTransportedItems();
            test.assertTrue(crusher.inventory.isEmpty() && transported.size() == 1
                            && transported.getFirst().stack.is(Items.EMERALD)
                            && transported.getFirst().stack.getCount() == 64,
                    "The running belt must receive the entire settled stack once");
        });
        test.succeed();
    }

    @GameTest(template = "steam_whistle_empty")
    public static void tagCrushingDismantlesOverflowAndProcessesRepeatedBatches(GameTestHelper test) {
        withRecipeAndTag(test, recipe(INPUT), List.of(Items.EMERALD.builtInRegistryHolder()), () -> {
            var crusher = crusher(test);
            var beltInput = crusher.getBehaviour(DirectBeltInputBehaviour.TYPE);
            for (int batch = 0; batch < 2; batch++) {
                test.assertTrue(beltInput.handleInsertion(new ItemStack(INPUT, 64), Direction.DOWN, false).isEmpty(),
                        "Belt input could not deliver a full batch");
                settle(test, crusher);
                test.assertTrue(contents(crusher.inventory).equals(Map.of(Items.EMERALD, 64)),
                        "Repeated draws must merge into a full stack");
                crusher.tick();
                test.assertTrue(crusher.inventory.isEmpty(), "Ejection did not clear the previous batch");
                test.assertTrue(removeDrops(test).equals(Map.of(Items.EMERALD, 64)),
                        "Ejection did not deliver the full batch exactly once");
            }
            bindTag(candidateItems());
            capability(test, POS).insertItem(0, new ItemStack(INPUT, 64), false);
            settle(test, crusher);
            Map<Item, Integer> settled = contents(crusher.inventory);
            test.assertTrue(settled.size() > 31, "Dismantling fixture needs an overflow batch");
            test.setBlock(POS, Blocks.AIR);
            test.assertTrue(removeDrops(test).equals(settled), "Dismantling did not drop every settled item once");
        });
        test.succeed();
    }

    @GameTest(template = "steam_whistle_empty")
    public static void tagCrushingResolvesAtSettlementAndReturnsInvalidInput(GameTestHelper test) {
        withRecipeAndTag(test, recipe(INPUT), List.of(Items.DIAMOND.builtInRegistryHolder()), () -> {
            var crusher = crusher(test);
            Vec3 center = test.absolutePos(POS).getCenter();
            ItemEntity dropped = new ItemEntity(test.getLevel(), center.x, center.y - .3, center.z, new ItemStack(INPUT));
            test.getLevel().addFreshEntity(dropped);
            ((CrushingWheelControllerBlock) crusher.getBlockState().getBlock())
                    .checkEntityForProcessing(test.getLevel(), crusher.getBlockPos(), dropped);
            crusher.tick();
            crusher.tick();
            test.assertTrue(!dropped.isAlive() && crusher.inventory.getStackInSlot(0).is(INPUT),
                    "Dropped item did not enter the normal intake");
            bindTag(List.of(Items.EMERALD.builtInRegistryHolder()));
            settle(test, crusher);
            test.assertTrue(contents(crusher.inventory).equals(Map.of(Items.EMERALD, 1)),
                    "One input must produce one item from the tag current at settlement");
            crusher.tick();
            removeDrops(test);

            var manager = test.getLevel().getRecipeManager();
            for (int failure = 0; failure < 3; failure++) {
                manager.replaceRecipes(List.of(recipe(INPUT)));
                bindTag(List.of(Items.DIAMOND.builtInRegistryHolder()));
                ItemStack input = new ItemStack(INPUT, 64);
                input.set(DataComponents.CUSTOM_NAME, Component.literal("return whole stack"));
                capability(test, POS).insertItem(0, input, false);
                crusher = restore(test, crusher);
                switch (failure) {
                    case 0 -> bindTag(List.of());
                    case 1 -> bindTag(null);
                    case 2 -> manager.replaceRecipes(List.of());
                }
                settle(test, crusher);
                test.assertTrue(ItemStack.matches(input, crusher.inventory.getStackInSlot(0)),
                        "An invalid recipe must preserve the unconsumed input and its components");
                crusher.tick();
                test.assertTrue(removeDrops(test).equals(Map.of(INPUT, 64)) && crusher.inventory.isEmpty(),
                        "Invalid input must be returned through normal output without loss");
            }
        });
        test.succeed();
    }

    @GameTest(template = "steam_whistle_empty")
    public static void tagCrushingPreservesCraftingRemainderAndOrdinaryRecipes(GameTestHelper test) {
        withRecipeAndTag(test, recipe(Items.HONEY_BOTTLE), List.of(Items.EMERALD.builtInRegistryHolder()), () -> {
            var crusher = crusher(test);
            capability(test, POS).insertItem(0, new ItemStack(Items.HONEY_BOTTLE, 16), false);
            settle(test, crusher);
            test.assertTrue(contents(crusher.inventory).equals(Map.of(Items.EMERALD, 16, Items.GLASS_BOTTLE, 1)),
                    "The entire stack gets one draw per item and Create's batch crafting remainder");
            crusher.tick();
            removeDrops(test);

            var ordinary = new StandardProcessingRecipe.Builder<>(CrushingRecipe::new, id("ordinary_crushing"))
                    .withItemIngredients(Ingredient.of(INPUT))
                    .withItemOutputs(new ProcessingOutput(new ItemStack(Items.DIAMOND), 1),
                            new ProcessingOutput(new ItemStack(Items.EMERALD), 0)).build();
            var milling = new StandardProcessingRecipe.Builder<>(MillingRecipe::new, id("ordinary_milling"))
                    .withItemIngredients(Ingredient.of(INPUT))
                    .withSingleItemOutput(new ItemStack(Items.LAPIS_LAZULI)).build();
            var millHolder = new RecipeHolder<>(id("ordinary_milling"), milling);
            var manager = test.getLevel().getRecipeManager();
            manager.replaceRecipes(List.of(millHolder, new RecipeHolder<>(id("ordinary_crushing"), ordinary)));
            capability(test, POS).insertItem(0, new ItemStack(INPUT, 2), false);
            settle(test, crusher);
            test.assertTrue(contents(crusher.inventory).equals(Map.of(Items.DIAMOND, 2)),
                    "Ordinary crushing must take priority and keep its chance behavior");
            crusher.tick();
            removeDrops(test);
            manager.replaceRecipes(List.of(millHolder));
            capability(test, POS).insertItem(0, new ItemStack(INPUT, 2), false);
            settle(test, crusher);
            test.assertTrue(contents(crusher.inventory).equals(Map.of(Items.LAPIS_LAZULI, 2)),
                    "Create milling fallback stopped working");
        });
        test.succeed();
    }

    private static void drainFunnel(GameTestHelper test, CrushingWheelControllerBlockEntity crusher,
                                    IItemHandler chest, Map<Item, Integer> expected) {
        Map<Item, Integer> collected = new HashMap<>();
        for (int delivery = 0; delivery < 4; delivery++) {
            contents(chest).forEach((item, count) -> collected.merge(item, count, Integer::sum));
            for (int slot = 0; slot < chest.getSlots(); slot++) {
                chest.extractItem(slot, 64, false);
            }
            crusher.tick();
        }
        test.assertTrue(collected.equals(expected) && contents(chest).isEmpty(),
                "Multiple funnel deliveries must preserve the exact result counts");
    }

    private static void settle(GameTestHelper test, CrushingWheelControllerBlockEntity crusher) {
        test.getLevel().random.setSeed(42);
        for (int tick = 0; tick < 10 && !crusher.inventory.appliedRecipe; tick++) {
            crusher.tick();
        }
        test.assertTrue(crusher.inventory.appliedRecipe, "Crusher did not settle through its normal tick");
    }

    private static CrushingWheelControllerBlockEntity crusher(GameTestHelper test) {
        test.setBlock(POS, AllBlocks.CRUSHING_WHEEL_CONTROLLER.getDefaultState()
                .setValue(CrushingWheelControllerBlock.FACING, Direction.DOWN)
                .setValue(CrushingWheelControllerBlock.VALID, true));
        var crusher = test.<CrushingWheelControllerBlockEntity>getBlockEntity(POS);
        crusher.crushingspeed = 32;
        return crusher;
    }

    private static CrushingWheelControllerBlockEntity restore(GameTestHelper test,
                                                               CrushingWheelControllerBlockEntity crusher) {
        var registries = test.getLevel().registryAccess();
        var saved = crusher.saveWithoutMetadata(registries);
        var restored = (CrushingWheelControllerBlockEntity) crusher.getType()
                .create(crusher.getBlockPos(), crusher.getBlockState());
        restored.loadWithComponents(saved, registries);
        test.getLevel().setBlockEntity(restored);
        return restored;
    }

    private static IItemHandler capability(GameTestHelper test, BlockPos pos) {
        return test.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, test.absolutePos(pos), Direction.UP);
    }

    private static Map<Item, Integer> contents(IItemHandler inventory) {
        Map<Item, Integer> counts = new HashMap<>();
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            add(counts, inventory.getStackInSlot(slot));
        }
        return counts;
    }

    private static Map<Item, Integer> removeDrops(GameTestHelper test) {
        Map<Item, Integer> counts = new HashMap<>();
        test.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(test.absolutePos(POS)).inflate(1.5))
                .forEach(entity -> {
                    add(counts, entity.getItem());
                    entity.discard();
                });
        return counts;
    }

    private static void add(Map<Item, Integer> counts, ItemStack stack) {
        if (!stack.isEmpty()) {
            counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
        }
    }

    private static int count(Map<Item, Integer> items) {
        return items.values().stream().mapToInt(Integer::intValue).sum();
    }

    private static RecipeHolder<TagCrushingRecipe> recipe(Item input) {
        return new RecipeHolder<>(ID, new TagCrushingRecipe(Ingredient.of(input), 37, TAG));
    }

    private static List<Holder<Item>> candidateItems() {
        return BuiltInRegistries.ITEM.holders()
                .filter(holder -> holder.key().location().getNamespace().equals("minecraft") && holder.value() != Items.AIR
                        && holder.value() != INPUT && holder.value() != Items.ROTTEN_FLESH
                        && holder.value().getDefaultInstance().getMaxStackSize() == 64)
                .limit(84).map(holder -> (Holder<Item>) holder).toList();
    }

    private static void withRecipeAndTag(GameTestHelper test, RecipeHolder<TagCrushingRecipe> recipe,
                                         List<Holder<Item>> candidates, Runnable assertions) {
        var manager = test.getLevel().getRecipeManager();
        var previousRecipes = new ArrayList<>(manager.getRecipes());
        var previousTags = itemTags();
        try {
            bindTag(candidates);
            manager.replaceRecipes(List.of(recipe));
            assertions.run();
        } finally {
            manager.replaceRecipes(previousRecipes);
            BuiltInRegistries.ITEM.bindTags(previousTags);
        }
    }

    private static Map<TagKey<Item>, List<Holder<Item>>> itemTags() {
        Map<TagKey<Item>, List<Holder<Item>>> result = new HashMap<>();
        BuiltInRegistries.ITEM.getTags().forEach(pair -> result.put(pair.getFirst(), pair.getSecond().stream().toList()));
        return result;
    }

    private static void bindTag(List<Holder<Item>> candidates) {
        var tags = itemTags();
        if (candidates == null) {
            tags.remove(TAG);
        } else {
            tags.put(TAG, candidates);
        }
        BuiltInRegistries.ITEM.bindTags(tags);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CreateSandustry.MODID, path);
    }
}
