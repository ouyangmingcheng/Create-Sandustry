package com.minechai.create_sandustry.content.crushing;

import com.minechai.create_sandustry.registry.ModRecipeTypes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.crusher.AbstractCrushingRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingRecipeParams;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * One deferred item result, resolved by the wheel controller.
 * Add-ons can recognize fixed-output crushing recipes by Create's concrete CrushingRecipe class.
 */
public final class TagCrushingRecipe extends AbstractCrushingRecipe {
    private final TagKey<Item> resultTag;
    private final boolean syncedTagAvailable;

    public TagCrushingRecipe(Ingredient ingredient, int processingTime, TagKey<Item> resultTag) {
        this(ingredient, processingTime, resultTag, true);
    }

    private TagCrushingRecipe(Ingredient ingredient, int processingTime, TagKey<Item> resultTag,
                              boolean syncedTagAvailable) {
        super(AllRecipeTypes.CRUSHING, new Params(ingredient, processingTime));
        this.resultTag = resultTag;
        this.syncedTagAvailable = syncedTagAvailable;
    }

    @Override
    public boolean matches(RecipeInput input, Level level) {
        return !input.isEmpty() && ingredients.getFirst().test(input.getItem(0));
    }

    @Override
    protected int getMaxOutputCount() {
        return 1;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipeTypes.TAG_CRUSHING.get();
    }

    public TagKey<Item> resultTag() {
        return resultTag;
    }

    public List<Holder<Item>> candidates(HolderLookup.Provider registries) {
        if (!syncedTagAvailable) {
            return List.of();
        }
        return registries.lookupOrThrow(Registries.ITEM).get(resultTag).stream()
                .flatMap(HolderSet::stream)
                // In 1.21.1 a removed tag may retain its old named set. Holder memberships are rebound on reload.
                .filter(holder -> holder.is(resultTag) && holder.value() != Items.AIR)
                .distinct()
                .toList();
    }

    public ItemStack chooseResult(List<Holder<Item>> candidates, RandomSource random) {
        return new ItemStack(candidates.get(random.nextInt(candidates.size())));
    }

    private static final class Params extends ProcessingRecipeParams {
        private Params(Ingredient ingredient, int processingTime) {
            ingredients.add(ingredient);
            processingDuration = processingTime;
        }
    }

    public static final class Serializer implements RecipeSerializer<TagCrushingRecipe> {
        private static final MapCodec<TagKey<Item>> RESULT_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                TagKey.codec(Registries.ITEM).fieldOf("tag").forGetter(tag -> tag),
                Codec.doubleRange(1, 1).optionalFieldOf("count", 1.0).forGetter(tag -> 1.0)
        ).apply(instance, (tag, count) -> tag));

        private static final MapCodec<TagCrushingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.listOf(1, 1).fieldOf("ingredients")
                        .forGetter(TagCrushingRecipe::getIngredients),
                ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("processing_time", 100)
                        .forGetter(TagCrushingRecipe::getProcessingDuration),
                RESULT_CODEC.codec().fieldOf("result").forGetter(TagCrushingRecipe::resultTag)
        ).apply(instance, (ingredients, processingTime, tag) ->
                new TagCrushingRecipe(ingredients.getFirst(), processingTime, tag)));

        private static final StreamCodec<RegistryFriendlyByteBuf, TagCrushingRecipe> STREAM_CODEC = StreamCodec.of(
                (buffer, recipe) -> {
                    Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, recipe.getIngredients().getFirst());
                    ByteBufCodecs.VAR_INT.encode(buffer, recipe.getProcessingDuration());
                    ResourceLocation.STREAM_CODEC.encode(buffer, recipe.resultTag().location());
                    // 1.21.1 may also sync the stale named set. Send whether the server has any valid members.
                    buffer.writeBoolean(!recipe.candidates(buffer.registryAccess()).isEmpty());
                },
                buffer -> new TagCrushingRecipe(
                        Ingredient.CONTENTS_STREAM_CODEC.decode(buffer),
                        ByteBufCodecs.VAR_INT.decode(buffer),
                        TagKey.create(Registries.ITEM, ResourceLocation.STREAM_CODEC.decode(buffer)),
                        buffer.readBoolean()));

        @Override
        public MapCodec<TagCrushingRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, TagCrushingRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
