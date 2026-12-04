package com.minechai.create_sandustry.content.goldmechanism;

import java.util.HashSet;
import java.util.List;
import com.minechai.create_sandustry.CreateSandustry;
import com.minechai.create_sandustry.registry.ModDataComponents;
import com.minechai.create_sandustry.registry.ModItems;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.logistics.chute.ChuteBlockEntity;
import com.simibubi.create.content.logistics.funnel.AbstractFunnelBlock;
import com.simibubi.create.content.logistics.funnel.FunnelBlock;
import com.simibubi.create.content.logistics.funnel.FunnelBlockEntity;
import com.simibubi.create.content.logistics.tunnel.BrassTunnelBlockEntity;
import com.simibubi.create.content.logistics.tunnel.BeltTunnelBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlock;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlockEntity;
import com.simibubi.create.content.kinetics.crafter.RecipeGridHandler;
import com.simibubi.create.content.kinetics.deployer.BeltDeployerCallbacks;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.logistics.depot.DepotBehaviour;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe.SequencedAssembly;
import io.netty.buffer.Unpooled;
import net.createmod.catnip.math.Pointing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CreateSandustry.MODID)
@PrefixGameTestTemplate(false)
public final class GoldMechanismGameTests {
    @GameTest(template = "steam_whistle_empty", templateNamespace = CreateSandustry.MODID)
    public static void goldCrafterConsumesAllOrderedPairs(GameTestHelper h) {
        var level = h.getLevel();
        for (boolean subtract : List.of(false, true)) {
            var state = AllBlocks.MECHANICAL_CRAFTER.getDefaultState()
                    .setValue(MechanicalCrafterBlock.HORIZONTAL_FACING, Direction.SOUTH)
                    .setValue(MechanicalCrafterBlock.POINTING, subtract ? Pointing.DOWN : Pointing.RIGHT);
            var first = h.absolutePos(new BlockPos(2, 3, subtract ? 3 : 1));
            var second = first.relative(MechanicalCrafterBlock.getTargetDirection(state));
            var output = second.relative(MechanicalCrafterBlock.getTargetDirection(state));
            level.setBlockAndUpdate(output, Blocks.BARREL.defaultBlockState());
            level.setBlockAndUpdate(second, state);
            level.setBlockAndUpdate(first, state);
            var a = (MechanicalCrafterBlockEntity) level.getBlockEntity(first);
            var b = (MechanicalCrafterBlockEntity) level.getBlockEntity(second);
            var barrel = (BarrelBlockEntity) level.getBlockEntity(output);
            // Attach to the kinetic graph before driving the two meshing cogwheels.
            a.tick();
            b.tick();
            for (int left = 0; left < 10; left++) {
                for (int right = 0; right < 10; right++) {
                    a.setSpeed(128);
                    b.setSpeed(-128);
                    h.assertTrue(a.getInventory().insertItem(0, recorded(left), false).isEmpty(), "First slot accepted one");
                    h.assertTrue(b.getInventory().insertItem(0, recorded(right), false).isEmpty(), "Second slot accepted one");
                    for (int tick = 0; tick < 80 && barrel.isEmpty(); tick++) {
                        a.setSpeed(128);
                        b.setSpeed(-128);
                        a.tick();
                        b.tick();
                    }
                    var result = barrel.removeItemNoUpdate(0);
                    int expected = (10 + left + (subtract ? -right : right)) % 10;
                    h.assertTrue(result.getCount() == 1 && GoldParts.value(result) == expected
                                    && !result.has(AllDataComponents.SEQUENCED_ASSEMBLY),
                            "Crafter " + left + (subtract ? " - " : " + ") + right + " returned " + result);
                    h.assertTrue(barrel.isEmpty() && !a.craftingItemPresent() && !b.craftingItemPresent(),
                            "Both inputs consumed with no remainder");
                }
            }
            var ordinary = CraftingInput.of(subtract ? 1 : 2, subtract ? 2 : 1,
                    List.of(GoldParts.stack(1), GoldParts.stack(2)));
            h.assertTrue(!new GoldArithmeticRecipe(subtract).matches(ordinary, level), "Workbench must reject operation");
        }
        h.succeed();
    }

    @GameTest(template = "steam_whistle_empty", templateNamespace = CreateSandustry.MODID)
    public static void goldBootstrapAndDeployerValidation(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(pos, AllBlocks.DEPOT.getDefaultState());
        level.setBlockAndUpdate(pos.above(2), AllBlocks.DEPLOYER.getDefaultState());
        var depot = (DepotBlockEntity) level.getBlockEntity(pos);
        var hand = (DeployerBlockEntity) level.getBlockEntity(pos.above(2));
        hand.initialize();
        var recipe = (GoldAssemblyRecipe) level.getRecipeManager().byKey(GoldParts.ASSEMBLY).orElseThrow().value();
        var work = GoldParts.stack(0);
        for (int step = 0; step < 10; step++) {
            int value = recipe.requiredAt(step);
            ItemStack supply = GoldParts.stack(0);
            for (int n = 0; n < value; n++) {
                var one = deploy(h, hand, depot, GoldParts.stack(0), GoldParts.stack(0));
                supply = n == 0 ? one : add(h, supply, one);
            }
            hand.getPlayer().setItemInHand(InteractionHand.MAIN_HAND, GoldParts.stack((value + 1) % 10));
            h.assertTrue(hand.getRecipe(work) == null, "Wrong held value accepted at step " + step);
            if (step > 0) {
                hand.getPlayer().setItemInHand(InteractionHand.MAIN_HAND, supply);
                h.assertTrue(hand.getRecipe(GoldParts.stack(step)) == null, "Material accepted as workpiece");
                var corrupted = work.copy();
                corrupted.set(ModDataComponents.GOLD_PART_VALUE, step % 9 + 1);
                h.assertTrue(hand.getRecipe(corrupted) == null, "Mismatched value accepted");
                for (var record : List.of(new SequencedAssembly(ResourceLocation.withDefaultNamespace("other"), step, step / 10f),
                        new SequencedAssembly(GoldParts.ASSEMBLY, -1, 0f),
                        new SequencedAssembly(GoldParts.ASSEMBLY, step, Float.NaN))) {
                    corrupted = work.copy();
                    corrupted.set(AllDataComponents.SEQUENCED_ASSEMBLY, record);
                    h.assertTrue(hand.getRecipe(corrupted) == null, "Invalid record accepted: " + record);
                }
            }
            if (step == 9) {
                var nine = add(h, recorded(8), recorded(1));
                hand.getPlayer().setItemInHand(InteractionHand.MAIN_HAND, supply);
                h.assertTrue(GoldParts.value(nine) == 9 && !GoldParts.hasProgress(nine)
                        && hand.getRecipe(nine) == null, "8 + 1 bypassed final assembly");
            }
            work = deploy(h, hand, depot, work, supply);
            if (step < 9) {
                work = ItemStack.parseOptional(level.registryAccess(), (CompoundTag) work.save(level.registryAccess()));
                h.assertTrue(GoldParts.hasProgress(work) && GoldParts.value(work) == step + 1, "Native save round trip");
            }
        }
        h.assertTrue(work.is(ModItems.GOLD_MECHANISM) && work.getCount() == 1
                && !work.has(AllDataComponents.SEQUENCED_ASSEMBLY) && !work.has(ModDataComponents.GOLD_PART_VALUE),
                "Ten real installations must return one clean gold mechanism");
        h.succeed();
    }

    private static ItemStack deploy(GameTestHelper h, DeployerBlockEntity hand, DepotBlockEntity depot,
                                    ItemStack work, ItemStack supply) {
        hand.getPlayer().setItemInHand(InteractionHand.MAIN_HAND, supply);
        var holder = hand.getRecipe(work);
        h.assertTrue(holder != null && holder.id().equals(GoldParts.ASSEMBLY), "Deployer did not select gold assembly");
        var transported = new TransportedItemStack(work);
        depot.getBehaviour(DepotBehaviour.TYPE).setCenteredHeldItem(transported);
        BeltDeployerCallbacks.activate(transported, depot.getBehaviour(TransportedItemStackHandlerBehaviour.TYPE),
                hand, holder.value());
        h.assertTrue(hand.getPlayer().getMainHandItem().isEmpty(), "Mechanical hand must consume the installation part");
        var output = depot.getHeldItem();
        h.assertTrue(output.getCount() == 1, "Installation must return one workpiece");
        return output;
    }

    private static ItemStack add(GameTestHelper h, ItemStack a, ItemStack b) {
        var grid = new RecipeGridHandler.GroupedItems(b);
        new RecipeGridHandler.GroupedItems(a).mergeOnto(grid, Pointing.RIGHT);
        return RecipeGridHandler.tryToApplyRecipe(h.getLevel(), grid);
    }

    private static ItemStack recorded(int value) {
        var stack = GoldParts.stack(value);
        if (value != 0) stack.set(AllDataComponents.SEQUENCED_ASSEMBLY,
                new SequencedAssembly(GoldParts.ASSEMBLY, value, value / 10f));
        return stack;
    }

    @GameTest(template = "empty", templateNamespace = CreateSandustry.MODID)
    public static void goldOrderPersistenceAndRecipeSync(GameTestHelper h) {
        var registries = h.getLevel().registryAccess();
        var orders = new HashSet<List<Integer>>();
        for (long seed = 0; seed < 100; seed++) {
            var generated = GoldAssemblyOrder.generate(seed);
            h.assertTrue(generated.values.equals(GoldAssemblyOrder.generate(seed).values), "Seed determinism");
            orders.add(generated.values);
            var restored = GoldAssemblyOrder.load(generated.save(new CompoundTag(), registries), registries);
            var recipe = new GoldAssemblyRecipe();
            recipe.bind(restored);
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
            try {
                Recipe.STREAM_CODEC.encode(buf, recipe);
                var client = (GoldAssemblyRecipe) Recipe.STREAM_CODEC.decode(buf);
                h.assertTrue(client.getSequence().size() == 10 && client.requiredAt(0) == 0
                        && client.getLoops() == 1 && client.getOutputChance() == 1, "Client bootstrap and yield");
                for (int i = 1; i <= 9; i++) {
                    int required = generated.values.get(i - 1);
                    var held = client.getSequence().get(i).getRecipe().getIngredients().get(1);
                    h.assertTrue(client.requiredAt(i) == required && held.test(recorded(required))
                            && held.test(GoldParts.stack(required)), "Client must receive the stored order");
                }
            } finally {
                buf.release();
            }
        }
        h.assertTrue(orders.size() > 1, "Different world seeds generate different orders");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = CreateSandustry.MODID)
    public static void goldLogisticsFiltersAndStorage(GameTestHelper h) {
        var level = h.getLevel();
        for (int n = 1; n <= 9; n++) {
            var normal = recorded(n);
            var part = GoldParts.stack(n);
            var filter = AllItems.FILTER.asStack();
            filter.set(AllDataComponents.FILTER_ITEMS, ItemContainerContents.fromItems(List.of(part)));
            var loose = FilterItemStack.of(filter.copy());
            h.assertTrue(loose.test(level, normal) && loose.test(level, part)
                    && !loose.test(level, GoldParts.stack(n % 9 + 1)), "Filter must group by value");
            filter.set(AllDataComponents.FILTER_ITEMS_RESPECT_NBT, true);
            var exact = FilterItemStack.of(filter);
            h.assertTrue(!exact.test(level, normal) && exact.test(level, part), "Exact list distinguishes provenance");
            h.assertTrue(!ItemStack.isSameItemSameComponents(normal, part)
                    && !ItemStack.isSameItemSameComponents(part, GoldParts.stack(n % 9 + 1)), "Distinct stack components");
        }
        h.succeed();
    }

    @GameTest(template = "steam_whistle_empty", templateNamespace = CreateSandustry.MODID)
    public static void goldTransportThroughCreateDevices(GameTestHelper h) {
        var level = h.getLevel();
        var start = h.absolutePos(new BlockPos(1, 1, 1));
        var shaft = AllBlocks.SHAFT.getDefaultState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Z);
        level.setBlockAndUpdate(start, shaft);
        level.setBlockAndUpdate(start.east(3), shaft);
        BeltConnectorItem.createBelts(level, start, start.east(3));
        BeltBlock.initBelt(level, start);
        var belt = (BeltBlockEntity) level.getBlockEntity(start);
        var transported = new TransportedItemStack(recorded(7));
        transported.beltPosition = .5f;
        belt.getInventory().addItem(transported);
        belt.setSpeed(32);
        belt.getInventory().tick();
        h.assertTrue(transported.beltPosition != .5f && GoldParts.hasProgress(transported.stack), "Moving belt preserves workpiece");

        var tunnelPos = start.east().above();
        level.setBlockAndUpdate(tunnelPos, AllBlocks.BRASS_TUNNEL.getDefaultState()
                .setValue(BeltTunnelBlock.HORIZONTAL_AXIS, Direction.Axis.X));
        var tunnel = (BrassTunnelBlockEntity) level.getBlockEntity(tunnelPos);
        tunnel.initialize();
        tunnel.getBehaviour(FilteringBehaviour.TYPE).setFilter(Direction.EAST, GoldParts.stack(7));
        h.assertTrue(tunnel.testFlapFilter(Direction.EAST, transported.stack)
                && !tunnel.testFlapFilter(Direction.EAST, GoldParts.stack(6)), "Brass tunnel filters its output flap by value");

        var barrelPos = start.south(2);
        var funnelPos = barrelPos.east();
        level.setBlockAndUpdate(barrelPos, Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(funnelPos, AllBlocks.BRASS_FUNNEL.getDefaultState().setValue(FunnelBlock.FACING, Direction.EAST));
        var funnel = (FunnelBlockEntity) level.getBlockEntity(funnelPos);
        funnel.tick();
        funnel.getBehaviour(FilteringBehaviour.TYPE).setFilter(GoldParts.stack(7));
        h.assertTrue(!AbstractFunnelBlock.tryInsert(level, funnelPos, GoldParts.stack(8), false).isEmpty()
                        && AbstractFunnelBlock.tryInsert(level, funnelPos, transported.stack.copy(), false).isEmpty(),
                "Brass funnel inserts only matching values into the barrel");
        var barrel = (BarrelBlockEntity) level.getBlockEntity(barrelPos);
        h.assertTrue(GoldParts.hasProgress(barrel.getItem(0)), "Storage preserves the installed step");
        level.setBlockAndUpdate(barrelPos.above(), AllBlocks.CHUTE.getDefaultState());
        var chute = (ChuteBlockEntity) level.getBlockEntity(barrelPos.above());
        chute.setItem(GoldParts.stack(7));
        for (int tick = 0; tick < 30 && !chute.getItem().isEmpty(); tick++) chute.tick();
        h.assertTrue(chute.getItem().isEmpty() && GoldParts.value(barrel.getItem(1)) == 7
                && !GoldParts.hasProgress(barrel.getItem(1)), "Chute supplies a separate material-only stack");
        h.succeed();
    }
    private GoldMechanismGameTests() {}
}
