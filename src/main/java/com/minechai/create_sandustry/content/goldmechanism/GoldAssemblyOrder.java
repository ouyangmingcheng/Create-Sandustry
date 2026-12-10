package com.minechai.create_sandustry.content.goldmechanism;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import com.minechai.create_sandustry.CreateSandustry;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

public final class GoldAssemblyOrder extends SavedData {
    private static final String NAME = "createsandustry_gold_assembly";
    final GoldAssemblyPlan plan;

    GoldAssemblyOrder(GoldAssemblyPlan plan) {
        this.plan = plan;
    }

    static GoldAssemblyOrder generate(long seed) {
        var generated = new GoldAssemblyOrder(new GoldAssemblyPlan(GoldAssemblyRules.generate(seed), 0));
        generated.setDirty();
        return generated;
    }

    static GoldAssemblyOrder load(CompoundTag tag, long seed) {
        List<Integer> oldOrder = IntStream.of(tag.getIntArray("Order")).boxed().toList();
        int version = tag.getInt("Version");
        if (version == GoldAssemblyPlan.VERSION) {
            return new GoldAssemblyOrder(new GoldAssemblyPlan(oldOrder, tag.getInt("LegacyProgress")));
        }
        if (version != 0) throw new IllegalArgumentException("Unknown gold assembly save version " + version);

        List<Integer> order = GoldAssemblyRules.isLegal(oldOrder) ? oldOrder : GoldAssemblyRules.generate(seed);
        // Both versions begin with the same installation of an ordinary Precision Mechanism.
        int compatible = oldOrder.isEmpty() ? 0 : 1;
        while (compatible > 0 && compatible <= oldOrder.size() && compatible < 9
                && oldOrder.get(compatible - 1).equals(order.get(compatible - 1))) {
            compatible++;
        }
        var migrated = new GoldAssemblyOrder(new GoldAssemblyPlan(order, compatible));
        migrated.setDirty();
        CreateSandustry.LOGGER.info("Migrated gold assembly v{} -> v{}: {} -> {} ({}; legacy workpieces valid through step {})",
                version, GoldAssemblyPlan.VERSION, oldOrder, order,
                order.equals(oldOrder) ? "old order is reachable" : "old order has unreachable or invalid stages", compatible);
        return migrated;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("Version", GoldAssemblyPlan.VERSION);
        tag.putIntArray("Order", plan.order());
        tag.putInt("LegacyProgress", plan.legacyProgress());
        return tag;
    }

    static GoldAssemblyOrder get(MinecraftServer server) {
        var overworld = server.overworld();
        return overworld.getDataStorage().computeIfAbsent(
                new Factory<>(() -> generate(overworld.getSeed()), (tag, registries) -> load(tag, overworld.getSeed())), NAME);
    }

    private static void bind(MinecraftServer server) {
        var manager = server.getRecipeManager();
        manager.byKey(GoldParts.ASSEMBLY).ifPresent(holder -> {
            if (!(holder.value() instanceof GoldAssemblyRecipe recipe) || recipe.isBound()) return;
            recipe.bind(get(server).plan);
            var arithmetic = GoldArithmeticRecipe.generate(recipe.plan());
            var ids = arithmetic.stream().map(RecipeHolder::id).collect(java.util.stream.Collectors.toSet());
            List<RecipeHolder<?>> recipes = new ArrayList<>(manager.getOrderedRecipes().size() + arithmetic.size());
            for (var existing : manager.getOrderedRecipes()) {
                if (!ids.contains(existing.id()) && !(existing.value() instanceof GoldArithmeticRecipe)) recipes.add(existing);
            }
            recipes.addAll(arithmetic);
            manager.replaceRecipes(recipes);
        });
    }

    public static void onServerStarted(ServerStartedEvent event) {
        bind(event.getServer());
    }

    // NeoForge posts this event before PlayerList constructs the vanilla recipe sync packet.
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        bind(event.getPlayerList().getServer());
    }
}
