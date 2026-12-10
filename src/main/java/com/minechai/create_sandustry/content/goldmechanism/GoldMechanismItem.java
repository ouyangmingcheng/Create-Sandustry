package com.minechai.create_sandustry.content.goldmechanism;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLEnvironment;

public final class GoldMechanismItem extends Item {
    private static final long COLOR_CYCLE_MILLIS = 4_000L;

    public GoldMechanismItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        Component name = super.getName(stack);
        // Resolve the translation only when displaying the name on the client.
        if (!FMLEnvironment.dist.isClient() || !RenderSystem.isOnRenderThread()) {
            return name;
        }

        String text = name.getString();
        int glyphCount = text.codePointCount(0, text.length());
        float phase = Math.floorMod(Util.getMillis(), COLOR_CYCLE_MILLIS) / (float) COLOR_CYCLE_MILLIS;
        var coloredName = Component.empty();
        for (int offset = 0, index = 0; offset < text.length(); index++) {
            int end = text.offsetByCodePoints(offset, 1);
            float hue = (phase + (float) index / glyphCount) % 1.0F;
            int color = Mth.hsvToRgb(hue, 0.7F, 1.0F);
            coloredName.append(Component.literal(text.substring(offset, end)).withColor(color));
            offset = end;
        }
        return coloredName;
    }
}
