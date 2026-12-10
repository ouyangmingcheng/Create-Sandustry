package com.minechai.create_sandustry.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.minechai.create_sandustry.CreateSandustry;
import com.minechai.create_sandustry.content.crushing.TagCrushingRecipe;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingInventory;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.item.ItemHelper;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CrushingWheelControllerBlockEntity.class, remap = false)
public abstract class CrushingWheelTagRecipeMixin extends SmartBlockEntity {
    @Unique private static final String SANDUSTRY_RECIPE = "SandustryTagCrushingRecipe";
    @Unique private static final String SANDUSTRY_TAG = "SandustryTagCrushingTag";
    @Unique private int createsandustry$baseSlots;
    @Unique private ResourceLocation createsandustry$recipeId;
    @Unique private ResourceLocation createsandustry$tagId;

    @Shadow public ProcessingInventory inventory;

    protected CrushingWheelTagRecipeMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void createsandustry$rememberInventorySize(BlockEntityType<?> type, BlockPos pos, BlockState state,
                                                      CallbackInfo ci) {
        createsandustry$baseSlots = inventory.getSlots();
    }

    @Inject(method = "itemInserted", at = @At("TAIL"))
    private void createsandustry$rememberRecipe(ItemStack stack, CallbackInfo ci,
                                              @Local Optional<? extends RecipeHolder<?>> selected) {
        // ProcessingInventory also calls itemInserted during a successful insertion simulation.
        if (level.isClientSide || stack.isEmpty()) {
            return;
        }
        RecipeHolder<?> holder = selected.orElse(null);
        if (holder != null && holder.value() instanceof TagCrushingRecipe recipe) {
            createsandustry$remember(holder.id(), recipe);
            setChanged();
        }
    }

    @Inject(method = "applyRecipe", at = @At(value = "INVOKE", target = "Ljava/util/Optional;isPresent()Z"),
            cancellable = true)
    private void createsandustry$settleTagRecipe(CallbackInfo ci,
                                                @Local Optional<? extends RecipeHolder<?>> selected) {
        RecipeHolder<?> holder = createsandustry$recipeId == null ? selected.orElse(null)
                : level.getRecipeManager().byKey(createsandustry$recipeId).orElse(null);
        if (createsandustry$recipeId == null && (holder == null || !(holder.value() instanceof TagCrushingRecipe))) {
            return;
        }

        ci.cancel();
        ItemStack input = inventory.getStackInSlot(0);
        if (holder == null || !(holder.value() instanceof TagCrushingRecipe recipe)
                || !recipe.matches(new SingleRecipeInput(input), level)) {
            createsandustry$returnInput("recipe was removed or its input no longer matches");
            return;
        }
        createsandustry$remember(holder.id(), recipe);
        List<Holder<Item>> candidates = recipe.candidates(level.registryAccess());
        if (candidates.isEmpty()) {
            createsandustry$returnInput("result tag is missing or empty");
            return;
        }

        List<ItemStack> outputs = new ArrayList<>();
        for (int roll = 0; roll < input.getCount(); roll++) {
            ItemHelper.addToList(recipe.chooseResult(candidates, level.random), outputs);
        }
        // Match Create's single crafting remainder for a complete input stack.
        if (input.hasCraftingRemainingItem()) {
            ItemHelper.addToList(input.getCraftingRemainingItem(), outputs);
        }

        // Create persists the inventory size and iterates all its slots for delivery and dismantling.
        inventory.clear();
        if (outputs.size() + 1 > inventory.getSlots()) {
            inventory.setSize(outputs.size() + 1);
        }
        for (int index = 0; index < outputs.size(); index++) {
            inventory.setStackInSlot(index + 1, outputs.get(index));
        }
        setChanged();
    }

    @Unique
    private void createsandustry$remember(ResourceLocation id, TagCrushingRecipe recipe) {
        createsandustry$recipeId = id;
        createsandustry$tagId = recipe.resultTag().location();
    }

    @Unique
    private void createsandustry$returnInput(String reason) {
        CreateSandustry.LOGGER.warn("Returning crushing input for recipe {} and item tag #{}: {}",
                createsandustry$recipeId, createsandustry$tagId, reason);
        // tick marks the batch applied and sends slot 0 along the ordinary output path.
        inventory.remainingTime = 0;
        setChanged();
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void createsandustry$finishDelivery(CallbackInfo ci) {
        if (createsandustry$recipeId != null && !level.isClientSide && inventory.isEmpty()) {
            createsandustry$finishBatch();
        }
    }

    @Inject(method = "clearContent", at = @At("RETURN"), remap = true)
    private void createsandustry$finishClearedBatch(CallbackInfo ci) {
        if (createsandustry$recipeId != null) {
            createsandustry$finishBatch();
        }
    }

    @Unique
    private void createsandustry$finishBatch() {
        createsandustry$recipeId = null;
        createsandustry$tagId = null;
        if (inventory.getSlots() != createsandustry$baseSlots) {
            inventory.setSize(createsandustry$baseSlots);
        }
        // Stock item ejection clears the inventory without marking the chunk dirty.
        setChanged();
        sendData();
    }

    @Inject(method = "write", at = @At("TAIL"))
    private void createsandustry$saveBatch(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket,
                                          CallbackInfo ci) {
        if (!clientPacket && createsandustry$recipeId != null) {
            tag.putString(SANDUSTRY_RECIPE, createsandustry$recipeId.toString());
            tag.putString(SANDUSTRY_TAG, createsandustry$tagId.toString());
        }
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void createsandustry$loadBatch(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket,
                                          CallbackInfo ci) {
        if (!clientPacket) {
            createsandustry$recipeId = tag.contains(SANDUSTRY_RECIPE)
                    ? ResourceLocation.tryParse(tag.getString(SANDUSTRY_RECIPE)) : null;
            createsandustry$tagId = tag.contains(SANDUSTRY_TAG)
                    ? ResourceLocation.tryParse(tag.getString(SANDUSTRY_TAG)) : null;
        }
    }
}
