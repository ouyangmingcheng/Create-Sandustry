package com.minechai.create_sandustry.compat.kaleidoscope;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.github.ysbbbbbb.kaleidoscopecookery.init.ModParticles;
import com.github.ysbbbbbb.kaleidoscopecookery.item.KitchenShovelItem;
import com.github.ysbbbbbb.kaleidoscopecookery.item.quality.Quality;
import com.github.ysbbbbbb.kaleidoscopecookery.item.quality.QualityUtils;
import com.minechai.create_sandustry.CreateSandustry;
import com.minechai.create_sandustry.registry.ModDataComponents;
import com.minechai.create_sandustry.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

public final class CookeryKitchenShovels {
    private static final String COOKERY_ID = "kaleidoscope_cookery";
    private static final ResourceLocation ORDINARY_SHOVEL = ResourceLocation.fromNamespaceAndPath(COOKERY_ID, "kitchen_shovel");
    private static final String POT_COOK = "createsandustry:kitchen_shovel_cook";
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CreateSandustry.MODID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, CreateSandustry.MODID);
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> GOLDEN_WOK_SPARK =
            PARTICLES.register("golden_wok_spark", () -> new SimpleParticleType(false));
    public static final DeferredItem<Item> GOLDEN_KITCHEN_SHOVEL =
            ITEMS.register("golden_kitchen_shovel", () -> CookeryApi.createGoldenShovel());

    public static void register(IEventBus modEventBus) {
        var cookery = ModList.get().getModFileById(COOKERY_ID);
        if (cookery == null || cookery.getMods().getFirst().getVersion()
                .compareTo(new DefaultArtifactVersion("1.7.0-neoforge")) < 0) {
            return;
        }
        ITEMS.register(modEventBus);
        PARTICLES.register(modEventBus);
    }

    public static void recordStir(BlockEntity pot, LivingEntity user, ItemStack shovel) {
        if (!GOLDEN_KITCHEN_SHOVEL.isBound()) {
            return;
        }
        // Attribute the batch to the tool used for the last stir that advanced the recipe.
        CompoundTag cook = new CompoundTag();
        if (shovel.is(GOLDEN_KITCHEN_SHOVEL.get())) {
            cook.putBoolean("Golden", true);
            if (user instanceof ServerPlayer player && !(player instanceof FakePlayer)) {
                cook.putUUID("Player", player.getUUID());
            }
        } else if (user instanceof ServerPlayer player && !(player instanceof FakePlayer)
                && isOrdinaryShovel(shovel) && (shovel == player.getMainHandItem() || shovel == player.getOffhandItem())) {
            KitchenShovelProgress progress = shovel.get(ModDataComponents.KITCHEN_SHOVEL_PROGRESS.get());
            if (progress == null) {
                progress = new KitchenShovelProgress(UUID.randomUUID(), List.of());
                shovel.set(ModDataComponents.KITCHEN_SHOVEL_PROGRESS.get(), progress);
            }
            cook.putUUID("Player", player.getUUID());
            cook.putUUID("Shovel", progress.shovelId());
        }
        if (cook.isEmpty()) {
            clearStir(pot);
        } else {
            pot.getPersistentData().put(POT_COOK, cook);
            pot.setChanged();
        }
    }

    public static void finishCooking(BlockEntity pot, ServerLevel level, ItemStack result) {
        CompoundTag cook = pot.getPersistentData().getCompound(POT_COOK);
        clearStir(pot);
        if (!cook.isEmpty() && !result.isEmpty()) {
            CookeryApi.finishCooking(cook, level, pot.getBlockPos(), result);
        }
    }

    private static final class CookeryApi {
        private static Item createGoldenShovel() {
            return new KitchenShovelItem();
        }

        private static void finishCooking(CompoundTag cook, ServerLevel level, BlockPos pos, ItemStack result) {
            if (!QualityUtils.hasQuality(result)) {
                return;
            }

            Quality quality = QualityUtils.getQuality(result);
            if (cook.getBoolean("Golden")) {
                if (quality != Quality.SUPERB && level.getRandom().nextBoolean()) {
                    Quality improved = switch (quality) {
                        case POOR -> Quality.STANDARD;
                        case STANDARD -> Quality.EXCELLENT;
                        case EXCELLENT, SUPERB -> Quality.SUPERB;
                    };
                    QualityUtils.setQuality(result, improved);
                    onQualityRaised(level, pos, cook, result, improved);
                }
            } else if (quality == Quality.SUPERB && cook.hasUUID("Player") && cook.hasUUID("Shovel")) {
                ServerPlayer player = level.getServer().getPlayerList().getPlayer(cook.getUUID("Player"));
                if (player != null) {
                    awardDish(player, cook.getUUID("Shovel"), BuiltInRegistries.ITEM.getKey(result.getItem()));
                }
            }
        }

        private static void onQualityRaised(ServerLevel level, BlockPos pos, CompoundTag cook, ItemStack result, Quality quality) {
            Vec3 rim = Vec3.atBottomCenterOf(pos).add(0, 0.32, 0);
            level.sendParticles(ModParticles.COOKING.get(), rim.x, rim.y, rim.z, 5, 0.12, 0.02, 0.12, 0.012);
            scatterWokSparks(level, rim);
            level.playSound(null, rim.x, rim.y, rim.z, ModSounds.KITCHEN_SHOVEL_QUALITY_UP.get(), SoundSource.BLOCKS, 0.45F, 1.0F);

            if (quality == Quality.SUPERB && cook.hasUUID("Player")) {
                ServerPlayer player = level.getServer().getPlayerList().getPlayer(cook.getUUID("Player"));
                if (player != null) {
                    player.displayClientMessage(Component.translatable("message.createsandustry.golden_kitchen_shovel.superb",
                            result.getHoverName(), quality.getTooltip()), true);
                }
            }
        }
    }

    private static void scatterWokSparks(ServerLevel level, Vec3 rim) {
        RandomSource random = level.getRandom();
        int count = 7;
        double spacing = 2 * Math.PI / count;
        double phase = random.nextDouble() * 2 * Math.PI;
        for (int i = 0; i < count; i++) {
            double angle = phase + (i + 0.35 * random.nextDouble()) * spacing;
            double dx = Math.cos(angle);
            double dz = Math.sin(angle);
            double radius = 0.23 + random.nextDouble() * 0.15;
            double y = rim.y + 0.05 + random.nextDouble() * 0.12;
            // A zero count sends one particle with this exact outward and upward velocity.
            level.sendParticles(GOLDEN_WOK_SPARK.get(), rim.x + dx * radius, y, rim.z + dz * radius,
                    0, dx * 0.035, 0.035 + random.nextDouble() * 0.03, dz * 0.035, 1);
        }
    }

    public static void clearStir(BlockEntity pot) {
        CompoundTag data = pot.getPersistentData();
        if (!data.contains(POT_COOK)) {
            return;
        }
        data.remove(POT_COOK);
        pot.setChanged();
    }

    private static void awardDish(ServerPlayer player, UUID shovelId, ResourceLocation dish) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack shovel = inventory.getItem(slot);
            KitchenShovelProgress progress = shovel.get(ModDataComponents.KITCHEN_SHOVEL_PROGRESS.get());
            if (progress == null || !progress.shovelId().equals(shovelId) || !isOrdinaryShovel(shovel)) {
                continue;
            }
            if (progress.dishes().contains(dish)) {
                return;
            }
            List<ResourceLocation> dishes = new ArrayList<>(progress.dishes());
            dishes.add(dish);
            if (dishes.size() == KitchenShovelProgress.DISHES_REQUIRED) {
                evolveShovel(player, slot);
            } else {
                shovel.set(ModDataComponents.KITCHEN_SHOVEL_PROGRESS.get(), new KitchenShovelProgress(shovelId, dishes));
                inventory.setChanged();
            }
            return;
        }
    }

    public static boolean evolveHeldShovel(ServerPlayer player) {
        if (isOrdinaryShovel(player.getMainHandItem())) {
            evolveShovel(player, player.getInventory().selected);
        } else if (isOrdinaryShovel(player.getOffhandItem())) {
            evolveShovel(player, Inventory.SLOT_OFFHAND);
        } else {
            return false;
        }
        return true;
    }

    private static void evolveShovel(ServerPlayer player, int slot) {
        Inventory inventory = player.getInventory();
        ItemStack golden = inventory.getItem(slot).transmuteCopy(GOLDEN_KITCHEN_SHOVEL.get(), 1);
        golden.remove(ModDataComponents.KITCHEN_SHOVEL_PROGRESS.get());
        inventory.setItem(slot, golden);
        inventory.setChanged();
        playEvolutionSound(player, golden);
        player.displayClientMessage(Component.translatable("message.createsandustry.golden_kitchen_shovel.evolved")
                .withStyle(ChatFormatting.GOLD), true);
    }

    private static void playEvolutionSound(ServerPlayer player, ItemStack golden) {
        HumanoidArm arm = player.getMainArm();
        if (golden == player.getOffhandItem()) {
            arm = arm.getOpposite();
        }
        Vec3 forward = Vec3.directionFromRotation(0, player.getYRot());
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        Vec3 hand = player.getEyePosition().add(0, -0.44, 0)
                .add(forward.scale(0.43)).add(right.scale(arm == HumanoidArm.RIGHT ? 0.30 : -0.30));
        player.serverLevel().playSound(null, hand.x, hand.y, hand.z,
                ModSounds.KITCHEN_SHOVEL_EVOLVE.get(), SoundSource.PLAYERS, 0.7F, 1.0F);
    }

    public static boolean isOrdinaryShovel(ItemStack stack) {
        return !stack.isEmpty() && ORDINARY_SHOVEL.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    private CookeryKitchenShovels() {}
}
