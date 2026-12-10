package com.minechai.create_sandustry.content.goldmechanism;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record GoldPartBinding(int version, int orderIdentity, int targetStep) {
    public static final Codec<GoldPartBinding> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("version").forGetter(GoldPartBinding::version),
            Codec.intRange(123456789, 987654321).fieldOf("order").forGetter(GoldPartBinding::orderIdentity),
            Codec.intRange(0, 9).fieldOf("target_step").forGetter(GoldPartBinding::targetStep)
    ).apply(instance, GoldPartBinding::new));
}
