package com.minechai.create_sandustry.compat.kaleidoscope.client;

import com.minechai.create_sandustry.compat.kaleidoscope.CookeryKitchenShovels;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.client.particle.SpriteSet;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

public final class GoldenWokSpark extends SimpleAnimatedParticle {
    private GoldenWokSpark(ClientLevel level, double x, double y, double z,
                           double vx, double vy, double vz, SpriteSet sprites) {
        super(level, x, y, z, sprites, 0.025F);
        xd = vx;
        yd = vy;
        zd = vz;
        lifetime = 12 + random.nextInt(6);
        quadSize *= 0.75F;
        setColor(0xFFE16A);
        setFadeColor(0xFFF2A3);
        setSpriteFromAge(sprites);
    }

    public static void registerProviders(RegisterParticleProvidersEvent event) {
        var spark = CookeryKitchenShovels.GOLDEN_WOK_SPARK;
        if (spark.isBound()) {
            event.registerSpriteSet(spark.get(), sprites -> (type, level, x, y, z, vx, vy, vz) ->
                    new GoldenWokSpark(level, x, y, z, vx, vy, vz, sprites));
        }
    }
}
