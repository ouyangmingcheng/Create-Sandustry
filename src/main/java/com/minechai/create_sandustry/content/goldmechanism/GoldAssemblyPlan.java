package com.minechai.create_sandustry.content.goldmechanism;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

public record GoldAssemblyPlan(List<Integer> order, int legacyProgress) {
    public static final int VERSION = 1;
    public static final Codec<GoldAssemblyPlan> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(VERSION, VERSION).fieldOf("version").forGetter(plan -> VERSION),
            Codec.intRange(1, 9).listOf(9, 9).fieldOf("order").forGetter(GoldAssemblyPlan::order),
            Codec.intRange(0, 9).fieldOf("legacy_progress").forGetter(GoldAssemblyPlan::legacyProgress)
    ).apply(instance, (version, order, legacyProgress) -> new GoldAssemblyPlan(order, legacyProgress)));
    public static final StreamCodec<RegistryFriendlyByteBuf, GoldAssemblyPlan> STREAM_CODEC =
            ByteBufCodecs.fromCodec(CODEC).cast();

    public GoldAssemblyPlan {
        order = List.copyOf(order);
        if (!GoldAssemblyRules.isLegal(order) || legacyProgress < 0 || legacyProgress > 9) {
            throw new IllegalArgumentException("Invalid recursive gold assembly plan");
        }
    }

    public int requiredAt(int step) {
        return step == 0 ? 0 : order.get(step - 1);
    }

    public GoldPartBinding binding(int targetStep) {
        int identity = 0;
        for (int value : order) identity = identity * 10 + value;
        return new GoldPartBinding(VERSION, identity, targetStep);
    }

    /** Returns the native assembly step that belongs to this order, or -1 for an invalid input. */
    public int progress(ItemStack stack) {
        if (GoldParts.isBase(stack)) return 0;
        int step = GoldParts.recordedProgress(stack);
        if (step < 1) return -1;
        GoldPartBinding proof = GoldParts.binding(stack);
        if (proof == null) return step <= legacyProgress ? step : -1;
        return proof.equals(binding(0)) ? step : -1;
    }

    public boolean acceptsMaterial(ItemStack stack, int step) {
        return step == 0 ? GoldParts.isBase(stack) : GoldParts.value(stack) == requiredAt(step)
                && !GoldParts.hasAssemblyRecord(stack) && binding(step).equals(GoldParts.binding(stack));
    }

    public ItemStack material(int step) {
        if (step == 0) return GoldParts.stack(0);
        ItemStack result = GoldParts.stack(requiredAt(step));
        GoldParts.bind(result, binding(step));
        return result;
    }
}
