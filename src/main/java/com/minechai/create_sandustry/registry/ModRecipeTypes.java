package com.minechai.create_sandustry.registry;

import com.minechai.create_sandustry.content.goldmechanism.GoldArithmeticRecipe;
import com.minechai.create_sandustry.content.goldmechanism.GoldAssemblyRecipe;
import com.minechai.create_sandustry.content.sifting.SiftingRecipe;
import com.minechai.create_sandustry.content.kineticpress.KineticPressRecipe;
import com.minechai.create_sandustry.content.kineticpress.KineticPressRecipeSerializer;
import com.minechai.create_sandustry.content.kineticpress.KineticPressRecipeType;
import com.minechai.create_sandustry.content.sandsword.SandSwordRepairRecipeSerializer;
import com.minechai.create_sandustry.content.sandsword.SandSwordDeployingRecipe;
import com.minechai.create_sandustry.content.goldenflora.RandomSaplingMixingRecipe;
import com.minechai.create_sandustry.content.sand.CauldronConversionRecipeSerializer;
import com.minechai.create_sandustry.content.sand.CauldronConversionRecipe;
import com.minechai.create_sandustry.CreateSandustry;
import com.minechai.create_sandustry.content.gravity.BounceActivationRecipe;
import com.minechai.create_sandustry.content.crushing.TagCrushingRecipe;
import com.simibubi.create.content.kinetics.deployer.ItemApplicationRecipe;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import com.simibubi.create.foundation.recipe.IRecipeTypeInfo;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRecipeTypes {
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, CreateSandustry.MODID);
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, CreateSandustry.MODID);

    public static final DeferredHolder<RecipeSerializer<?>, GoldArithmeticRecipe.Serializer> GOLD_ARITHMETIC =
            RECIPE_SERIALIZERS.register("gold_arithmetic", GoldArithmeticRecipe.Serializer::new);
    public static final DeferredHolder<RecipeSerializer<?>, GoldAssemblyRecipe.Serializer> GOLD_ASSEMBLY =
            RECIPE_SERIALIZERS.register("gold_assembly", GoldAssemblyRecipe.Serializer::new);
    public static final DeferredHolder<RecipeSerializer<?>, TagCrushingRecipe.Serializer> TAG_CRUSHING =
            RECIPE_SERIALIZERS.register("tag_crushing", TagCrushingRecipe.Serializer::new);
    public static final ResourceLocation CAULDRON_CONVERSION_ID =
            ResourceLocation.fromNamespaceAndPath(CreateSandustry.MODID, "cauldron_conversion");
    public static final ResourceLocation RANDOM_SAPLING_MIXING_ID =
            ResourceLocation.fromNamespaceAndPath(CreateSandustry.MODID, "random_sapling_mixing");
    public static final ResourceLocation SIFTING_ID =
            ResourceLocation.fromNamespaceAndPath(CreateSandustry.MODID, "sifting");
    public static final ResourceLocation BOUNCE_ACTIVATION_ID =
            ResourceLocation.fromNamespaceAndPath(CreateSandustry.MODID, "bounce_activation");

    public static final DeferredHolder<RecipeType<?>, RecipeType<BounceActivationRecipe>> BOUNCE_ACTIVATION =
            RECIPE_TYPES.register("bounce_activation", () -> RecipeType.simple(BOUNCE_ACTIVATION_ID));
    public static final DeferredHolder<RecipeSerializer<?>, StandardProcessingRecipe.Serializer<BounceActivationRecipe>>
            BOUNCE_ACTIVATION_SERIALIZER = RECIPE_SERIALIZERS.register("bounce_activation",
                    () -> new StandardProcessingRecipe.Serializer<>(BounceActivationRecipe::new));

    public static final IRecipeTypeInfo BOUNCE_ACTIVATION_INFO = new IRecipeTypeInfo() {
        @Override
        public ResourceLocation getId() {
            return BOUNCE_ACTIVATION_ID;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T extends RecipeSerializer<?>> T getSerializer() {
            return (T) BOUNCE_ACTIVATION_SERIALIZER.get();
        }

        @Override
        @SuppressWarnings("unchecked")
        public <I extends RecipeInput, R extends Recipe<I>> RecipeType<R> getType() {
            return (RecipeType<R>) BOUNCE_ACTIVATION.get();
        }
    };

    public static final DeferredHolder<RecipeType<?>, RecipeType<CauldronConversionRecipe>> CAULDRON_CONVERSION =
            RECIPE_TYPES.register("cauldron_conversion",
                    () -> RecipeType.<CauldronConversionRecipe>simple(CAULDRON_CONVERSION_ID));

    public static final DeferredHolder<RecipeSerializer<?>, CauldronConversionRecipeSerializer> CAULDRON_CONVERSION_SERIALIZER =
            RECIPE_SERIALIZERS.register("cauldron_conversion", CauldronConversionRecipeSerializer::new);

    /** 沙金剑 + 沙团的无序修复配方。使用原版合成配方类型，仅序列化器由本模组提供。 */
    public static final DeferredHolder<RecipeSerializer<?>, SandSwordRepairRecipeSerializer>
            SAND_SWORD_REPAIR_SERIALIZER = RECIPE_SERIALIZERS.register("sand_sword_repair",
                    SandSwordRepairRecipeSerializer::new);

    /** 机械手沙金剑装配配方。类型仍为 create:deploying。 */
    public static final DeferredHolder<RecipeSerializer<?>, ItemApplicationRecipe.Serializer<SandSwordDeployingRecipe>>
            SAND_SWORD_DEPLOYING_SERIALIZER = RECIPE_SERIALIZERS.register("sand_sword_deploying",
                    () -> new ItemApplicationRecipe.Serializer<>(SandSwordDeployingRecipe::new));
    public static final DeferredHolder<RecipeType<?>, RecipeType<RandomSaplingMixingRecipe>> RANDOM_SAPLING_MIXING =
            RECIPE_TYPES.register("random_sapling_mixing",
                    () -> RecipeType.simple(RANDOM_SAPLING_MIXING_ID));

    public static final DeferredHolder<RecipeSerializer<?>, StandardProcessingRecipe.Serializer<RandomSaplingMixingRecipe>>
            RANDOM_SAPLING_MIXING_SERIALIZER = RECIPE_SERIALIZERS.register("random_sapling_mixing",
                    () -> new StandardProcessingRecipe.Serializer<>(RandomSaplingMixingRecipe::new));

    public static final DeferredHolder<RecipeType<?>, RecipeType<SiftingRecipe>> SIFTING =
            RECIPE_TYPES.register("sifting",
                    () -> RecipeType.<SiftingRecipe>simple(SIFTING_ID));

    public static final DeferredHolder<RecipeSerializer<?>, StandardProcessingRecipe.Serializer<SiftingRecipe>>
            SIFTING_SERIALIZER = RECIPE_SERIALIZERS.register("sifting",
                    () -> new StandardProcessingRecipe.Serializer<>(SiftingRecipe::new));

    public static final DeferredHolder<RecipeType<?>, RecipeType<KineticPressRecipe>> KINETIC_PRESSING =
            RECIPE_TYPES.register("pressing",
                    () -> RecipeType.<KineticPressRecipe>simple(KineticPressRecipeType.ID));

    public static final DeferredHolder<RecipeSerializer<?>, KineticPressRecipeSerializer>
            KINETIC_PRESSING_SERIALIZER = RECIPE_SERIALIZERS.register("pressing",
                    KineticPressRecipeSerializer::new);

    public static final IRecipeTypeInfo KINETIC_PRESSING_INFO = new IRecipeTypeInfo() {
        @Override
        public ResourceLocation getId() {
            return KineticPressRecipeType.ID;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T extends RecipeSerializer<?>> T getSerializer() {
            return (T) KINETIC_PRESSING_SERIALIZER.get();
        }

        @Override
        @SuppressWarnings("unchecked")
        public <I extends RecipeInput, R extends Recipe<I>> RecipeType<R> getType() {
            return (RecipeType<R>) KINETIC_PRESSING.get();
        }
    };

    public static final IRecipeTypeInfo RANDOM_SAPLING_MIXING_INFO = new IRecipeTypeInfo() {
        @Override
        public ResourceLocation getId() {
            return RANDOM_SAPLING_MIXING_ID;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T extends RecipeSerializer<?>> T getSerializer() {
            return (T) RANDOM_SAPLING_MIXING_SERIALIZER.get();
        }

        @Override
        @SuppressWarnings("unchecked")
        public <I extends RecipeInput, R extends Recipe<I>> RecipeType<R> getType() {
            return (RecipeType<R>) RANDOM_SAPLING_MIXING.get();
        }
    };

    public static final IRecipeTypeInfo SIFTING_INFO = new IRecipeTypeInfo() {
        @Override
        public ResourceLocation getId() {
            return SIFTING_ID;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T extends RecipeSerializer<?>> T getSerializer() {
            return (T) SIFTING_SERIALIZER.get();
        }

        @Override
        @SuppressWarnings("unchecked")
        public <I extends RecipeInput, R extends Recipe<I>> RecipeType<R> getType() {
            return (RecipeType<R>) SIFTING.get();
        }
    };

    public static void register(IEventBus eventBus) {
        RECIPE_TYPES.register(eventBus);
        RECIPE_SERIALIZERS.register(eventBus);
    }

    private ModRecipeTypes() {
    }
}
