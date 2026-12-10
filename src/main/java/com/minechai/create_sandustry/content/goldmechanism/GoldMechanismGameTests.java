package com.minechai.create_sandustry.content.goldmechanism;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import com.minechai.create_sandustry.CreateSandustry;
import com.minechai.create_sandustry.content.goldmechanism.GoldAssemblyRules.Operation;
import com.minechai.create_sandustry.content.gravity.GravityMechanismAssembly;
import com.minechai.create_sandustry.registry.ModDataComponents;
import com.minechai.create_sandustry.registry.ModItems;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlock;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlockEntity;
import com.simibubi.create.content.kinetics.crafter.RecipeGridHandler;
import com.simibubi.create.content.kinetics.deployer.BeltDeployerCallbacks;
import com.simibubi.create.content.kinetics.deployer.DeployerApplicationRecipe;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.kinetics.deployer.ItemApplicationRecipe;
import com.simibubi.create.content.logistics.chute.ChuteBlockEntity;
import com.simibubi.create.content.logistics.depot.DepotBehaviour;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import com.simibubi.create.content.logistics.funnel.AbstractFunnelBlock;
import com.simibubi.create.content.logistics.funnel.FunnelBlock;
import com.simibubi.create.content.logistics.funnel.FunnelBlockEntity;
import com.simibubi.create.content.logistics.tunnel.BeltTunnelBlock;
import com.simibubi.create.content.logistics.tunnel.BrassTunnelBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe.SequencedAssembly;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;

import io.netty.buffer.Unpooled;
import net.createmod.catnip.math.Pointing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.wrapper.RecipeWrapper;

@GameTestHolder(CreateSandustry.MODID)
@PrefixGameTestTemplate(false)
public final class GoldMechanismGameTests {
    private static final List<Integer> FIXED_ORDER = List.of(9, 4, 7, 1, 6, 3, 8, 2, 5);
    private static final List<Operation> FIXED_PATH = List.of(new Operation(true, 0, 1), new Operation(false, 2, 2),
            new Operation(true, 0, 3), new Operation(true, 4, 3), new Operation(false, 5, 1),
            new Operation(true, 6, 3), new Operation(false, 7, 1), new Operation(true, 0, 8), new Operation(true, 9, 4));

    @GameTest(template = "steam_whistle_empty", templateNamespace = CreateSandustry.MODID)
    public static void goldCrafterMatchesAllOrderedInputs(GameTestHelper helper) {
        var plan = new GoldAssemblyPlan(List.of(9, 4, 7, 1, 2, 3, 8, 6, 5), 0);
        withPlan(helper, plan, () -> {
            var level = helper.getLevel();
            for (boolean subtract : List.of(false, true)) {
                var state = AllBlocks.MECHANICAL_CRAFTER.getDefaultState()
                        .setValue(MechanicalCrafterBlock.HORIZONTAL_FACING, Direction.SOUTH)
                        .setValue(MechanicalCrafterBlock.POINTING, subtract ? Pointing.DOWN : Pointing.RIGHT);
                var first = helper.absolutePos(new BlockPos(2, 3, subtract ? 3 : 1));
                var second = first.relative(MechanicalCrafterBlock.getTargetDirection(state));
                var output = second.relative(MechanicalCrafterBlock.getTargetDirection(state));
                level.setBlockAndUpdate(output, Blocks.BARREL.defaultBlockState());
                level.setBlockAndUpdate(second, state);
                level.setBlockAndUpdate(first, state);
                var a = (MechanicalCrafterBlockEntity) level.getBlockEntity(first);
                var b = (MechanicalCrafterBlockEntity) level.getBlockEntity(second);
                var barrel = (BarrelBlockEntity) level.getBlockEntity(output);
                a.tick();
                b.tick();

                for (int left = 0; left <= 9; left++) {
                    for (int right = 0; right <= 9; right++) {
                        int stage = Math.max(left, right);
                        int result = Math.floorMod(subtract ? left - right : left + right, 10);
                        var leftInput = GoldParts.workpiece(left, plan);
                        var rightInput = GoldParts.workpiece(right, plan);
                        boolean legal = result != 0 && result == plan.requiredAt(stage);
                        var lookup = craft(helper, subtract, leftInput, rightInput);
                        helper.assertTrue(legal ? lookup != null && plan.acceptsMaterial(lookup, stage) : lookup == null,
                                left + (subtract ? " - " : " + ") + right + " recipe lookup disagrees");
                        if (!legal) continue;

                        a.setSpeed(128);
                        b.setSpeed(-128);
                        helper.assertTrue(a.getInventory().insertItem(0, leftInput, false).isEmpty(), "First slot rejected input");
                        helper.assertTrue(b.getInventory().insertItem(0, rightInput, false).isEmpty(), "Second slot rejected input");
                        for (int tick = 0; tick < 80 && barrel.isEmpty(); tick++) {
                            a.setSpeed(128);
                            b.setSpeed(-128);
                            a.tick();
                            b.tick();
                        }
                        var made = barrel.removeItemNoUpdate(0);
                        helper.assertTrue(made.getCount() == 1 && plan.acceptsMaterial(made, stage)
                                && !GoldParts.hasAssemblyRecord(made), "Crafter must create one bound installation part");
                        helper.assertTrue(barrel.isEmpty() && !a.craftingItemPresent() && !b.craftingItemPresent(),
                                "Both inputs must be consumed without remainders");
                    }
                }
            }
            for (var holder : GoldArithmeticRecipe.generate(plan)) {
                var route = holder.value().operation();
                var inputs = List.of(GoldParts.workpiece(route.left(), plan), GoldParts.workpiece(route.right(), plan));
                var table = CraftingInput.of(route.subtract() ? 1 : 2, route.subtract() ? 2 : 1, inputs);
                helper.assertTrue(!holder.value().matches(table, level) && holder.value().assemble(table, level.registryAccess()).isEmpty(),
                        "A regular crafting table must reject the operation");
            }
            helper.assertTrue(craft(helper, false, plan.material(2), GoldParts.workpiece(2, plan)) == null
                    && craft(helper, false, plan.material(1), plan.material(2)) == null
                    && craft(helper, false, GoldParts.stack(2), GoldParts.workpiece(2, plan)) == null,
                    "Installation parts and unbound parts must never be arithmetic inputs");
        });
        helper.succeed();
    }

    @GameTest(template = "steam_whistle_empty", templateNamespace = CreateSandustry.MODID)
    public static void goldBootstrapConsumes2657PrecisionMechanisms(GameTestHelper helper) {
        var plan = new GoldAssemblyPlan(FIXED_ORDER, 0);
        withPlan(helper, plan, () -> {
            var station = station(helper);
            int[] raw = {0};
            var result = produce(helper, station, 10, raw);
            helper.assertTrue(raw[0] == 2657 && result.is(ModItems.GOLD_MECHANISM) && result.getCount() == 1
                    && GoldParts.binding(result) == null && !GoldParts.hasAssemblyRecord(result), "Fixed recursive build and cost");
            for (int stage = 1; stage <= 9; stage++) {
                var workpiece = GoldParts.workpiece(stage, plan);
                var part = plan.material(stage);
                equip(station, part);
                helper.assertTrue(station.hand().getRecipe(part) == null, "An installation part cannot be a workpiece");
                var invalid = workpiece.copy();
                invalid.set(ModDataComponents.GOLD_PART_VALUE, stage % 9 + 1);
                helper.assertTrue(station.hand().getRecipe(invalid) == null, "Mismatched progress and value");
                var foreign = new SequencedAssembly(ResourceLocation.withDefaultNamespace("other"), stage, stage / 10f);
                invalid = workpiece.copy();
                invalid.set(AllDataComponents.SEQUENCED_ASSEMBLY, foreign);
                helper.assertTrue(station.hand().getRecipe(invalid) == null, "Foreign native progress");
                equip(station, GoldParts.stack(plan.requiredAt(stage)));
                helper.assertTrue(station.hand().getRecipe(workpiece) == null, "Unbound legacy installation part");
                equip(station, GoldParts.workpiece(plan.requiredAt(stage), plan));
                helper.assertTrue(station.hand().getRecipe(workpiece) == null, "A real workpiece cannot be directly installed");
                var wrongStep = part.copy();
                GoldParts.bind(wrongStep, plan.binding(stage % 9 + 1));
                equip(station, wrongStep);
                helper.assertTrue(station.hand().getRecipe(workpiece) == null, "Incorrect target with a matching value");
                var wrongWorld = part.copy();
                GoldParts.bind(wrongWorld, new GoldPartBinding(GoldAssemblyPlan.VERSION, 123456789, stage));
                equip(station, wrongWorld);
                helper.assertTrue(station.hand().getRecipe(workpiece) == null, "A different order cannot supply an installation");
            }
        });
        helper.succeed();
    }

    private static ItemStack produce(GameTestHelper helper, Station station, int stage, int[] raw) {
        if (stage == 0) {
            raw[0]++;
            return GoldParts.stack(0);
        }

        var work = produce(helper, station, stage - 1, raw);
        ItemStack supply;
        if (stage == 1) {
            supply = produce(helper, station, 0, raw);
        } else {
            Operation route = FIXED_PATH.get(stage - 2);
            var a = produce(helper, station, route.left(), raw);
            var b = produce(helper, station, route.right(), raw);
            supply = craft(helper, route.subtract(), a, b);
        }
        helper.assertTrue(supply != null && !supply.isEmpty(), "A genuine recursive supply is required");
        equip(station, supply);
        var selected = station.hand().getRecipe(work);
        helper.assertTrue(selected != null && selected.id().equals(GoldParts.ASSEMBLY), "Wrong deployment recipe");
        var result = activate(station, work, selected);
        helper.assertTrue(station.hand().getPlayer().getMainHandItem().isEmpty(), "Installation must consume the supply");
        return result;
    }

    private static ItemStack craft(GameTestHelper helper, boolean subtract, ItemStack a, ItemStack b) {
        var grid = new RecipeGridHandler.GroupedItems(b);
        new RecipeGridHandler.GroupedItems(a).mergeOnto(grid, subtract ? Pointing.DOWN : Pointing.RIGHT);
        return RecipeGridHandler.tryToApplyRecipe(helper.getLevel(), grid);
    }

    private static void withPlan(GameTestHelper helper, GoldAssemblyPlan plan, Runnable test) {
        var manager = helper.getLevel().getRecipeManager();
        var original = List.copyOf(manager.getOrderedRecipes());
        var assembly = new GoldAssemblyRecipe();
        assembly.bind(plan);
        List<RecipeHolder<?>> recipes = new ArrayList<>();
        for (var entry : original) {
            if (!entry.id().equals(GoldParts.ASSEMBLY) && !(entry.value() instanceof GoldArithmeticRecipe)) recipes.add(entry);
        }
        recipes.add(new RecipeHolder<>(GoldParts.ASSEMBLY, assembly));
        recipes.addAll(GoldArithmeticRecipe.generate(plan));
        manager.replaceRecipes(recipes);
        try {
            test.run();
        } finally {
            manager.replaceRecipes(original);
        }
    }

    @GameTest(template = "empty", templateNamespace = CreateSandustry.MODID)
    public static void goldMigrationAndRecipeSync(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var orders = new HashSet<List<Integer>>();
        for (long seed = 0; seed < 32; seed++) {
            var generated = GoldAssemblyOrder.generate(seed);
            helper.assertTrue(generated.plan.equals(GoldAssemblyOrder.generate(seed).plan), "Seed determinism");
            orders.add(generated.plan.order());
            var restored = GoldAssemblyOrder.load(generated.save(new CompoundTag(), registries), seed + 1);
            var assembly = new GoldAssemblyRecipe();
            assembly.bind(restored.plan);
            helper.assertTrue(restored.plan.equals(generated.plan), "Saved plan must survive a different seed on read");
            var decoded = (GoldAssemblyRecipe) roundTrip(helper, assembly);
            helper.assertTrue(decoded.plan().equals(restored.plan) && decoded.getSequence().size() == 10
                    && decoded.requiredAt(0) == 0 && decoded.getOutputChance() == 1, "Client plan and ten steps");
            for (var route : GoldArithmeticRecipe.generate(restored.plan)) {
                var decodedRoute = (GoldArithmeticRecipe) roundTrip(helper, route.value());
                helper.assertTrue(decodedRoute.operation().equals(route.value().operation())
                        && restored.plan.acceptsMaterial(decodedRoute.getResultItem(registries), decodedRoute.operation().stage()),
                        "Client receives the exact operation and its bound output");
            }
        }
        helper.assertTrue(orders.size() > 1, "World variation");

        var legal = new CompoundTag();
        legal.putIntArray("Order", FIXED_ORDER);
        var retained = GoldAssemblyOrder.load(legal, 0);
        helper.assertTrue(retained.plan.order().equals(FIXED_ORDER) && retained.plan.legacyProgress() == 9,
                "A reachable legacy order and all completed work are preserved");
        for (int stage = 1; stage <= 9; stage++) {
            var legacy = GoldParts.workpiece(stage, retained.plan);
            legacy.remove(ModDataComponents.GOLD_PART_BINDING);
            helper.assertTrue(retained.plan.progress(legacy) == stage, "Legacy workpiece remains valid");
        }

        var invalid = new CompoundTag();
        invalid.putIntArray("Order", List.of(8, 2, 6, 4, 7, 3, 1, 5, 9));
        var migrated = GoldAssemblyOrder.load(invalid, 23);
        helper.assertTrue(migrated.plan.order().equals(GoldAssemblyRules.generate(23)) && migrated.plan.legacyProgress() == 1,
                "Unreachable save keeps only the common bootstrap step");
        var obsolete = GoldParts.workpiece(2, migrated.plan);
        obsolete.remove(ModDataComponents.GOLD_PART_BINDING);
        helper.assertTrue(migrated.plan.progress(obsolete) == -1, "Incompatible legacy progress must remain invalid");
        helper.assertTrue(GoldAssemblyOrder.load(migrated.save(new CompoundTag(), registries), 0).plan.equals(migrated.plan),
                "Migration must persist and never repeat");
        helper.succeed();
    }

    private static Recipe<?> roundTrip(GameTestHelper helper, Recipe<?> recipe) {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            Recipe.STREAM_CODEC.encode(buffer, recipe);
            return Recipe.STREAM_CODEC.decode(buffer);
        } finally {
            buffer.release();
        }
    }

    @GameTest(template = "steam_whistle_empty", templateNamespace = CreateSandustry.MODID)
    public static void goldCatalystReusesOneToolAtEveryNativeStep(GameTestHelper helper) {
        var level = helper.getLevel();
        var station = station(helper);
        var catalyst = ModItems.GOLD_MECHANISM.toStack();
        catalyst.set(DataComponents.CUSTOM_NAME, Component.literal("Verified catalyst"));
        equip(station, catalyst);
        var nativeRecipe = (SequencedAssemblyRecipe) level.getRecipeManager().byKey(GoldCatalyst.PRECISION_ASSEMBLY)
                .orElseThrow().value();
        int total = nativeRecipe.getSequence().size() * nativeRecipe.getLoops();
        for (int repeat = 0; repeat < 16; repeat++) {
            for (int step = 1; step < total; step++) {
                var work = nativeRecipe.getTransitionalItem().copyWithCount(1);
                work.set(AllDataComponents.SEQUENCED_ASSEMBLY,
                        new SequencedAssembly(GoldCatalyst.PRECISION_ASSEMBLY, step, (float) step / total));
                var selected = station.hand().getRecipe(work);
                helper.assertTrue(selected != null && selected.value() instanceof ItemApplicationRecipe deploying
                        && deploying.shouldKeepHeldItem(), "Gold must be a native reusable deploying tool");
                var result = activate(station, work, selected);
                helper.assertTrue(AllItems.PRECISION_MECHANISM.isIn(result) && result.getCount() == 1
                                && !GoldParts.hasAssemblyRecord(result)
                                && ItemStack.matches(catalyst, station.hand().getPlayer().getMainHandItem()),
                        "Catalyst must restore one ordinary precision mechanism and retain the exact held stack");
            }
        }
        var withoutProgress = nativeRecipe.getTransitionalItem();
        var invalid = withoutProgress.copy();
        invalid.set(AllDataComponents.SEQUENCED_ASSEMBLY, new SequencedAssembly(GoldCatalyst.PRECISION_ASSEMBLY, total, 1f));
        for (var bad : List.of(withoutProgress, invalid, GoldParts.stack(0), AllItems.GOLDEN_SHEET.asStack(), Items.STICK.getDefaultInstance())) {
            helper.assertTrue(station.hand().getRecipe(bad) == null, "Catalyst accepted an invalid precision workpiece");
        }
        var plan = GoldAssemblyRecipe.find(level).orElseThrow().plan();
        for (int step = 1; step <= 9; step++) {
            var work = GoldParts.workpiece(step, plan);
            helper.assertTrue(station.hand().getRecipe(work) == null
                    && station.hand().getRecipe(plan.material(step)) == null, "Catalyst cannot self-replicate");
        }
        helper.succeed();
    }

    @GameTest(template = "steam_whistle_empty", templateNamespace = CreateSandustry.MODID)
    public static void goldCatalystFinishesGravityAndAddonAssemblies(GameTestHelper helper) {
        var level = helper.getLevel();
        var station = station(helper);
        var catalyst = ModItems.GOLD_MECHANISM.toStack();
        equip(station, catalyst);
        assertCatalysis(helper, station, catalyst, GravityMechanismAssembly.createIncomplete(level),
                ModItems.GRAVITY_MECHANISM.toStack());

        if (ModList.get().isLoaded("create_connected")) {
            var id = ResourceLocation.fromNamespaceAndPath("create_connected", "sequenced_assembly/control_chip");
            var chip = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("create_connected", "control_chip"));
            var assembly = (SequencedAssemblyRecipe) level.getRecipeManager().byKey(id).orElseThrow().value();
            helper.assertTrue(assembly.resultPool.size() > 1, "Control Chip assembly must have scrap alternatives");
            var first = (DeployerApplicationRecipe) assembly.getSequence().getFirst().getRecipe();
            var inputs = new ItemStackHandler(2);
            inputs.setStackInSlot(0, assembly.getIngredient().getItems()[0].copy());
            inputs.setStackInSlot(1, first.getRequiredHeldItem().getItems()[0].copy());
            var startingRecipe = SequencedAssemblyRecipe.getRecipe(level, new RecipeWrapper(inputs),
                    AllRecipeTypes.DEPLOYING.getType(), DeployerApplicationRecipe.class).orElseThrow();
            helper.assertTrue(startingRecipe.id().equals(id), "Start the real addon assembly through Create");
            var chipWork = startingRecipe.value().rollResults(level.random).getFirst();
            assertCatalysis(helper, station, catalyst, chipWork, new ItemStack(chip));
            CreateSandustry.LOGGER.info("Gold Catalyst GameTest completed Create: Connected's Control Chip assembly");
        }
        helper.succeed();
    }

    @GameTest(template = "steam_whistle_empty", templateNamespace = CreateSandustry.MODID)
    public static void goldCatalystPreservesDeclaredOutputAndBlocksGoldAliases(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        var original = List.copyOf(manager.getOrderedRecipes());
        var station = station(helper);
        var catalyst = ModItems.GOLD_MECHANISM.toStack();
        equip(station, catalyst);

        var base = (SequencedAssemblyRecipe) manager.byKey(GoldCatalyst.PRECISION_ASSEMBLY).orElseThrow().value();
        var id = ResourceLocation.fromNamespaceAndPath("test_addon", "sequenced_assembly/weighted");
        var assembly = (SequencedAssemblyRecipe) roundTrip(helper, base);
        var expected = new ItemStack(Items.COPPER_INGOT, 3);
        expected.set(DataComponents.CUSTOM_NAME, Component.literal("Configured output"));
        var configured = expected.copy();
        configured.set(AllDataComponents.SEQUENCED_ASSEMBLY, new SequencedAssembly(id, 1, 0.25f));
        assembly.resultPool.clear();
        assembly.resultPool.add(new ProcessingOutput(configured, 1));
        assembly.resultPool.add(new ProcessingOutput(new ItemStack(Items.REDSTONE), 99));
        List<RecipeHolder<?>> recipes = new ArrayList<>(original);
        recipes.add(new RecipeHolder<>(id, assembly));
        manager.replaceRecipes(recipes);
        try {
            var work = assembly.getTransitionalItem();
            work.set(AllDataComponents.SEQUENCED_ASSEMBLY, new SequencedAssembly(id, 1, 0.1f));
            assertCatalysis(helper, station, catalyst, work, expected);
            var display = GoldCatalyst.displays(manager, level.registryAccess()).stream()
                    .filter(entry -> entry.value().getProcessedItem().getItems()[0].get(AllDataComponents.SEQUENCED_ASSEMBLY)
                            .id().equals(id)).findFirst().orElseThrow();
            helper.assertTrue(display.value().shouldKeepHeldItem()
                    && ItemStack.matches(display.value().getResultItem(level.registryAccess()), expected),
                    "JEI must expose the same deterministic result and retained catalyst");

            assembly.resultPool.set(0, new ProcessingOutput(ModItems.GOLD_MECHANISM.toStack(), 1));
            helper.assertTrue(station.hand().getRecipe(work) == null, "Even a third-party alias cannot produce a gold catalyst");
            helper.assertTrue(GoldCatalyst.displays(manager, level.registryAccess()).stream().noneMatch(entry ->
                            entry.value().getResultItem(level.registryAccess()).is(ModItems.GOLD_MECHANISM)),
                    "Gold catalyst must have no self-replicating JEI recipe");
        } finally {
            manager.replaceRecipes(original);
        }
        helper.succeed();
    }

    private static void assertCatalysis(GameTestHelper helper, Station station, ItemStack catalyst, ItemStack work,
                                        ItemStack expected) {
        helper.assertTrue(!work.isEmpty(), "A real unfinished assembly is needed");
        var selected = station.hand().getRecipe(work);
        helper.assertTrue(selected != null && selected.value() instanceof ItemApplicationRecipe application
                && application.shouldKeepHeldItem() && application.getRollableResults().size() == 1,
                "Catalysis must select a single-output native deploying recipe");
        helper.assertTrue(ItemStack.matches(activate(station, work, selected), expected)
                && ItemStack.matches(station.hand().getPlayer().getMainHandItem(), catalyst),
                "Catalysis must finish in one operation without consuming the tool");
    }

    @GameTest(template = "empty", templateNamespace = CreateSandustry.MODID)
    public static void goldFiltersSeparateStageAndProvenance(GameTestHelper helper) {
        var level = helper.getLevel();
        var plan = new GoldAssemblyPlan(FIXED_ORDER, 9);
        for (int n = 1; n <= 9; n++) {
            var part = plan.material(n);
            var work = GoldParts.workpiece(GoldParts.value(part), plan);
            var wrongTarget = part.copy();
            GoldParts.bind(wrongTarget, plan.binding(n % 9 + 1));
            var filter = AllItems.FILTER.asStack();
            filter.set(AllDataComponents.FILTER_ITEMS, ItemContainerContents.fromItems(List.of(part)));
            var loose = FilterItemStack.of(filter.copy());
            helper.assertTrue(!loose.test(level, work) && loose.test(level, part) && !loose.test(level, wrongTarget)
                    && !loose.test(level, GoldParts.stack(GoldParts.value(part))), "The filter distinguishes all three states");
            filter.set(AllDataComponents.FILTER_ITEMS_RESPECT_NBT, true);
            helper.assertTrue(FilterItemStack.of(filter).test(level, part)
                    && !FilterItemStack.of(filter).test(level, work), "Exact filter remains exact");
            helper.assertTrue(!ItemStack.isSameItemSameComponents(work, part)
                    && !ItemStack.isSameItemSameComponents(wrongTarget, part), "States cannot merge");
        }
        helper.succeed();
    }

    @GameTest(template = "steam_whistle_empty", templateNamespace = CreateSandustry.MODID)
    public static void goldTransportThroughCreateDevices(GameTestHelper h) {
        var level = h.getLevel();
        var plan = GoldAssemblyRecipe.find(level).orElseThrow().plan();
        var part = plan.material(plan.order().indexOf(7) + 1);
        var start = h.absolutePos(new BlockPos(1, 1, 1));
        var shaft = AllBlocks.SHAFT.getDefaultState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Z);
        level.setBlockAndUpdate(start, shaft);
        level.setBlockAndUpdate(start.east(3), shaft);
        BeltConnectorItem.createBelts(level, start, start.east(3));
        BeltBlock.initBelt(level, start);
        var belt = (BeltBlockEntity) level.getBlockEntity(start);
        var transported = new TransportedItemStack(GoldParts.workpiece(7, plan));
        transported.beltPosition = .5f;
        belt.getInventory().addItem(transported);
        belt.setSpeed(32);
        belt.getInventory().tick();
        h.assertTrue(transported.beltPosition != .5f && (plan.progress(transported.stack) == 7), "Moving belt preserves workpiece");

        var tunnelPos = start.east().above();
        level.setBlockAndUpdate(tunnelPos, AllBlocks.BRASS_TUNNEL.getDefaultState()
                .setValue(BeltTunnelBlock.HORIZONTAL_AXIS, Direction.Axis.X));
        var tunnel = (BrassTunnelBlockEntity) level.getBlockEntity(tunnelPos);
        tunnel.initialize();
        tunnel.getBehaviour(FilteringBehaviour.TYPE).setFilter(Direction.EAST, GoldParts.workpiece(7, plan));
        h.assertTrue(tunnel.testFlapFilter(Direction.EAST, transported.stack)
                && !tunnel.testFlapFilter(Direction.EAST, GoldParts.stack(6)), "Brass tunnel filters its output flap by value");

        var barrelPos = start.south(2);
        var funnelPos = barrelPos.east();
        level.setBlockAndUpdate(barrelPos, Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(funnelPos, AllBlocks.BRASS_FUNNEL.getDefaultState().setValue(FunnelBlock.FACING, Direction.EAST));
        var funnel = (FunnelBlockEntity) level.getBlockEntity(funnelPos);
        funnel.tick();
        funnel.getBehaviour(FilteringBehaviour.TYPE).setFilter(GoldParts.workpiece(7, plan));
        h.assertTrue(!AbstractFunnelBlock.tryInsert(level, funnelPos, GoldParts.stack(8), false).isEmpty()
                        && AbstractFunnelBlock.tryInsert(level, funnelPos, transported.stack.copy(), false).isEmpty(),
                "Brass funnel inserts only matching values into the barrel");
        var barrel = (BarrelBlockEntity) level.getBlockEntity(barrelPos);
        h.assertTrue((plan.progress(barrel.getItem(0)) == 7), "Storage preserves the installed step");
        level.setBlockAndUpdate(barrelPos.above(), AllBlocks.CHUTE.getDefaultState());
        var chute = (ChuteBlockEntity) level.getBlockEntity(barrelPos.above());
        chute.setItem(part);
        for (int tick = 0; tick < 30 && !chute.getItem().isEmpty(); tick++) chute.tick();
        h.assertTrue(chute.getItem().isEmpty() && GoldParts.value(barrel.getItem(1)) == 7
                && GoldParts.isInstallationPart(barrel.getItem(1)), "Chute supplies a separate material-only stack");
        h.succeed();
    }

    @GameTest(template = "steam_whistle_empty", templateNamespace = CreateSandustry.MODID)
    public static void goldCatalystWorksOnBeltWithBlockedOutput(GameTestHelper helper) {
        var level = helper.getLevel();
        var start = helper.absolutePos(new BlockPos(1, 1, 1));
        var shaft = AllBlocks.SHAFT.getDefaultState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Z);
        level.setBlockAndUpdate(start, shaft);
        level.setBlockAndUpdate(start.east(3), shaft);
        BeltConnectorItem.createBelts(level, start, start.east(3));
        BeltBlock.initBelt(level, start);
        var center = start.east();
        var belt = (BeltBlockEntity) level.getBlockEntity(center);
        level.setBlockAndUpdate(center.above(2), AllBlocks.DEPLOYER.getDefaultState()
                .setValue(com.simibubi.create.content.kinetics.deployer.DeployerBlock.FACING, Direction.DOWN));
        var hand = (DeployerBlockEntity) level.getBlockEntity(center.above(2));
        hand.initialize();
        var tool = ModItems.GOLD_MECHANISM.toStack();
        hand.getPlayer().setItemInHand(InteractionHand.MAIN_HAND, tool);

        var target = center.south(2);
        var funnel = target.north();
        level.setBlockAndUpdate(target, Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(funnel, AllBlocks.BRASS_FUNNEL.getDefaultState().setValue(FunnelBlock.FACING, Direction.NORTH));
        ((FunnelBlockEntity) level.getBlockEntity(funnel)).tick();
        var barrel = (BarrelBlockEntity) level.getBlockEntity(target);
        for (int slot = 0; slot < barrel.getContainerSize(); slot++) barrel.setItem(slot, new ItemStack(Items.IRON_INGOT, 64));

        var nativeRecipe = (SequencedAssemblyRecipe) level.getRecipeManager().byKey(GoldCatalyst.PRECISION_ASSEMBLY)
                .orElseThrow().value();
        var workpiece = nativeRecipe.getTransitionalItem().copy();
        int total = nativeRecipe.getLoops() * nativeRecipe.getSequence().size();
        workpiece.set(AllDataComponents.SEQUENCED_ASSEMBLY, new SequencedAssembly(GoldCatalyst.PRECISION_ASSEMBLY, 1, 1f / total));
        var carried = new TransportedItemStack(workpiece);
        carried.beltPosition = 1.5f;
        belt.getInventory().addItem(carried);
        belt.getInventory().tick();
        var catalyst = hand.getRecipe(workpiece);
        helper.assertTrue(catalyst != null, "Belt must find the catalyst recipe");
        BeltDeployerCallbacks.activate(carried, belt.getBehaviour(TransportedItemStackHandlerBehaviour.TYPE), hand, catalyst.value());
        belt.getInventory().tick();
        var processed = belt.getInventory().getTransportedItems().stream().filter(item -> !item.stack.isEmpty()).toList();
        helper.assertTrue(processed.size() == 1 && GoldParts.isBase(processed.getFirst().stack), "Belt keeps exactly one finished input");
        var precision = processed.getFirst().stack;
        var blocked = AbstractFunnelBlock.tryInsert(level, funnel, precision.copy(), false);
        helper.assertTrue(ItemStack.matches(precision, blocked) && ItemStack.matches(tool, hand.getPlayer().getMainHandItem()),
                "A full output and retained catalyst cannot cause a second result");
        helper.assertTrue(hand.getRecipe(precision) == null, "The finished output cannot be catalyzed again");
        barrel.removeItemNoUpdate(0);
        helper.assertTrue(AbstractFunnelBlock.tryInsert(level, funnel, blocked, false).isEmpty()
                && ItemStack.matches(precision, barrel.getItem(0)), "Output moves once after the obstruction clears");
        helper.succeed();
    }

    private record Station(DeployerBlockEntity hand, DepotBlockEntity depot) {}

    private static Station station(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(pos, AllBlocks.DEPOT.getDefaultState());
        level.setBlockAndUpdate(pos.above(2), AllBlocks.DEPLOYER.getDefaultState());
        var hand = (DeployerBlockEntity) level.getBlockEntity(pos.above(2));
        hand.initialize();
        return new Station(hand, (DepotBlockEntity) level.getBlockEntity(pos));
    }

    private static void equip(Station station, ItemStack held) {
        station.hand().getPlayer().setItemInHand(InteractionHand.MAIN_HAND, held);
    }

    private static ItemStack activate(Station station, ItemStack work, RecipeHolder<?> recipe) {
        var transported = new TransportedItemStack(work);
        station.depot().getBehaviour(DepotBehaviour.TYPE).setCenteredHeldItem(transported);
        BeltDeployerCallbacks.activate(transported, station.depot().getBehaviour(TransportedItemStackHandlerBehaviour.TYPE),
                station.hand(), recipe.value());
        return station.depot().getHeldItem();
    }

    private GoldMechanismGameTests() {}
}
