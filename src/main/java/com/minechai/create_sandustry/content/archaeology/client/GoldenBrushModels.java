package com.minechai.create_sandustry.content.archaeology.client;

import com.minechai.create_sandustry.api.client.render.ProgressiveItemModel;
import com.minechai.create_sandustry.content.archaeology.GoldenBrushes;
import com.minechai.create_sandustry.registry.ModDataComponents;
import com.minechai.create_sandustry.registry.ModItems;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

public final class GoldenBrushModels {
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            var property = ResourceLocation.withDefaultNamespace("brushing");
            ItemProperties.register(ModItems.GOLDEN_BRUSH.get(), property,
                    ItemProperties.getProperty(Items.BRUSH.getDefaultInstance(), property));
        });
    }

    public static void onModelBake(ModelEvent.ModifyBakingResult event) {
        ProgressiveItemModel.install(event, ResourceLocation.withDefaultNamespace("brush"), ModItems.GOLDEN_BRUSH.getId(),
                GoldenBrushes.USES_REQUIRED, stack -> stack.getOrDefault(ModDataComponents.BRUSH_ARCHAEOLOGY_COUNT.get(), 0),
                Direction.UP);
    }

    private GoldenBrushModels() {}
}
