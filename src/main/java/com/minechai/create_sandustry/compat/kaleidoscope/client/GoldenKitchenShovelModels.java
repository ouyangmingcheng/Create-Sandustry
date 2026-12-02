package com.minechai.create_sandustry.compat.kaleidoscope.client;

import com.github.ysbbbbbb.kaleidoscopecookery.item.KitchenShovelItem;
import com.minechai.create_sandustry.api.client.render.ProgressiveItemModel;
import com.minechai.create_sandustry.compat.kaleidoscope.CookeryKitchenShovels;
import com.minechai.create_sandustry.compat.kaleidoscope.KitchenShovelProgress;
import com.minechai.create_sandustry.registry.ModDataComponents;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

public final class GoldenKitchenShovelModels {
    public static void onClientSetup(FMLClientSetupEvent event) {
        var shovel = CookeryKitchenShovels.GOLDEN_KITCHEN_SHOVEL;
        if (shovel.isBound()) {
            event.enqueueWork(() -> ItemProperties.register(shovel.get(), KitchenShovelItem.HAS_OIL_PROPERTY,
                    KitchenShovelItem::getTexture));
        }
    }

    public static void onModelBake(ModelEvent.ModifyBakingResult event) {
        var golden = CookeryKitchenShovels.GOLDEN_KITCHEN_SHOVEL;
        if (!golden.isBound()) {
            return;
        }
        ProgressiveItemModel.install(event,
                ResourceLocation.fromNamespaceAndPath("kaleidoscope_cookery", "kitchen_shovel"),
                golden.getId(), KitchenShovelProgress.DISHES_REQUIRED,
                stack -> {
                    KitchenShovelProgress progress = stack.get(ModDataComponents.KITCHEN_SHOVEL_PROGRESS.get());
                    return progress == null ? 0 : progress.dishes().size();
                }, Direction.UP);
    }

    private GoldenKitchenShovelModels() {}
}
