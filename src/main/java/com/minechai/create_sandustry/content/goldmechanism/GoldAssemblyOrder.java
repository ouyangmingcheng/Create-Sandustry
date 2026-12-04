package com.minechai.create_sandustry.content.goldmechanism;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

public final class GoldAssemblyOrder extends SavedData {
    private static final long SALT = 0x53414E44474F4C44L;
    private static final String NAME = "createsandustry_gold_assembly";
    final List<Integer> values;

    GoldAssemblyOrder(List<Integer> values) {
        this.values = List.copyOf(values);
        if (values.size() != 9 || values.stream().distinct().count() != 9
                || values.stream().anyMatch(i -> i < 1 || i > 9)) {
            throw new IllegalArgumentException("Expected a permutation of gold part values 1 through 9");
        }
    }

    static GoldAssemblyOrder generate(long seed) {
        var values = new ArrayList<>(IntStream.rangeClosed(1, 9).boxed().toList());
        Random random = new Random(seed ^ SALT);
        for (int i = values.size() - 1; i > 0; i--) {
            Collections.swap(values, i, random.nextInt(i + 1));
        }
        var generated = new GoldAssemblyOrder(values);
        generated.setDirty();
        return generated;
    }

    static GoldAssemblyOrder load(CompoundTag tag, HolderLookup.Provider registries) {
        return new GoldAssemblyOrder(IntStream.of(tag.getIntArray("Order")).boxed().toList());
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putIntArray("Order", values);
        return tag;
    }

    static GoldAssemblyOrder get(MinecraftServer server) {
        var overworld = server.overworld();
        return overworld.getDataStorage().computeIfAbsent(
                new Factory<>(() -> generate(overworld.getSeed()), GoldAssemblyOrder::load), NAME);
    }

    private static void bind(MinecraftServer server) {
        server.getRecipeManager().byKey(GoldParts.ASSEMBLY).ifPresent(holder -> {
            if (holder.value() instanceof GoldAssemblyRecipe recipe) recipe.bind(get(server));
        });
    }

    public static void onServerStarted(ServerStartedEvent event) {
        bind(event.getServer());
    }

    // NeoForge fires this before PlayerList builds the vanilla recipe packet, including on /reload.
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        bind(event.getPlayerList().getServer());
    }
}
