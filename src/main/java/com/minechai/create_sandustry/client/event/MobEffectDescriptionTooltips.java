package com.minechai.create_sandustry.client.event;

import com.minechai.create_sandustry.CreateSandustry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.GatherEffectScreenTooltipsEvent;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = CreateSandustry.MODID, value = Dist.CLIENT)
public final class MobEffectDescriptionTooltips {
    @SubscribeEvent
    public static void onGatherEffectTooltip(GatherEffectScreenTooltipsEvent event) {
        Component description = getDescription(event.getEffectInstance());
        if (description != null) {
            event.getTooltip().add(description);
        }
    }

    @Nullable
    public static Component getDescription(MobEffectInstance effect) {
        String id = effect.getEffect().value().getDescriptionId();
        if (!id.startsWith("effect." + CreateSandustry.MODID + ".")) {
            return null;
        }

        String key = id + ".description";
        return I18n.exists(key) ? Component.translatable(key).withStyle(ChatFormatting.GRAY) : null;
    }

    private MobEffectDescriptionTooltips() {
    }
}
