package com.minechai.create_sandustry.compat.kaleidoscope;

import java.util.List;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

public record KitchenShovelProgress(UUID shovelId, List<ResourceLocation> dishes) {
    public static final int DISHES_REQUIRED = 6;

    public static final Codec<KitchenShovelProgress> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("shovel_id").forGetter(KitchenShovelProgress::shovelId),
            ResourceLocation.CODEC.listOf(0, DISHES_REQUIRED - 1).fieldOf("dishes").forGetter(KitchenShovelProgress::dishes)
    ).apply(instance, KitchenShovelProgress::new));

    public static final StreamCodec<ByteBuf, KitchenShovelProgress> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, KitchenShovelProgress::shovelId,
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list(DISHES_REQUIRED - 1)), KitchenShovelProgress::dishes,
            KitchenShovelProgress::new
    );

    public KitchenShovelProgress {
        dishes = dishes.stream().distinct().toList();
    }
}
