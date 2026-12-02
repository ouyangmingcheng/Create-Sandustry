package com.minechai.create_sandustry.api.client.render;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.ToIntFunction;

import com.simibubi.create.foundation.model.BakedModelHelper;
import com.simibubi.create.foundation.model.BakedQuadHelper;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.event.ModelEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Client-only API for progressively replacing one generated item model with another.
 *
 * <p>The models must have axis-aligned faces within the unit cube, as standard
 * generated/handheld item models do. Replacement follows the specified model-space
 * direction, snapping to a 16-pixel grid. UP fills from bottom to top, EAST from
 * left to right, and their opposites reverse the fill.
 *
 * <p>Both models resolve their existing item overrides using the rendered stack.
 * Predicates needed by the target model must also be registered for the source item.
 * Partial stages retain the source model's transforms and lighting. Each wrapper
 * caches its stages and should be recreated on every model bake/resource reload.
 */
public final class ProgressiveItemModel extends BakedModelWrapper<BakedModel> {
    private static final int PIXEL_GRID = 16;
    private final Map<Stage, BakedModel> stages = new HashMap<>();
    private final ItemOverrides overrides;

    /**
     * Installs an inventory-model wrapper during {@link ModelEvent.ModifyBakingResult}.
     * The item IDs refer to existing, loaded models. Returns false if either is absent.
     * Register this call on the client mod event bus so resource reloads rebuild it.
     */
    public static boolean install(ModelEvent.ModifyBakingResult event, ResourceLocation sourceItem,
                                  ResourceLocation targetItem, int totalSteps, ToIntFunction<ItemStack> progress,
                                  Direction direction) {
        var sourceId = ModelResourceLocation.inventory(sourceItem);
        BakedModel source = event.getModels().get(sourceId);
        BakedModel target = event.getModels().get(ModelResourceLocation.inventory(targetItem));
        if (source == null || target == null) {
            return false;
        }
        event.getModels().put(sourceId, new ProgressiveItemModel(source, target, totalSteps, progress, direction));
        return true;
    }

    /**
     * Wraps already baked models. Progress is read for each rendered stack, clamped
     * to 0..totalSteps, and cached by visible slice and resolved model pair.
     * totalSteps must be positive.
     */
    public ProgressiveItemModel(BakedModel source, BakedModel target, int totalSteps,
                                ToIntFunction<ItemStack> progress, Direction direction) {
        super(Objects.requireNonNull(source, "source"));
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(progress, "progress");
        Objects.requireNonNull(direction, "direction");
        requirePositiveSteps(totalSteps);
        overrides = new ItemOverrides() {
            @Override
            public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level,
                                      @Nullable LivingEntity entity, int seed) {
                BakedModel base = Objects.requireNonNullElse(
                        source.getOverrides().resolve(source, stack, level, entity, seed), source);
                int pixels = visiblePixels(progress.applyAsInt(stack), totalSteps);
                if (pixels == 0) {
                    return base;
                }
                BakedModel goal = Objects.requireNonNullElse(
                        target.getOverrides().resolve(target, stack, level, entity, seed), target);
                Stage stage = new Stage(base, goal, pixels);
                return stages.computeIfAbsent(stage, key -> compose(key.source(), key.target(), key.pixels(), direction));
            }
        };
    }

    @Override
    public ItemOverrides getOverrides() {
        return overrides;
    }

    /**
     * Composes a single stage without a cache. Use the wrapper for per-frame rendering.
     * Zero and completed progress return the respective original model.
     */
    public static BakedModel blend(BakedModel source, BakedModel target, int completed, int totalSteps,
                                   Direction direction) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(direction, "direction");
        requirePositiveSteps(totalSteps);
        return compose(source, target, visiblePixels(completed, totalSteps), direction);
    }

    private static int visiblePixels(int completed, int totalSteps) {
        return (int) Math.round((double) PIXEL_GRID * Math.clamp(completed, 0, totalSteps) / totalSteps);
    }

    private static void requirePositiveSteps(int totalSteps) {
        if (totalSteps <= 0) {
            throw new IllegalArgumentException("totalSteps must be positive");
        }
    }

    private static BakedModel compose(BakedModel source, BakedModel target, int pixels, Direction direction) {
        if (pixels == 0) {
            return source;
        }
        if (pixels == PIXEL_GRID) {
            return target;
        }
        double amount = (double) pixels / PIXEL_GRID;
        double split = direction.getAxisDirection() == Direction.AxisDirection.POSITIVE ? amount : 1 - amount;
        AABB low = slice(direction.getAxis(), 0, split);
        AABB high = slice(direction.getAxis(), split, 1);
        var builder = new SimpleBakedModel.Builder(source.useAmbientOcclusion(), source.usesBlockLight(),
                source.isGui3d(), source.getTransforms(), ItemOverrides.EMPTY).particle(source.getParticleIcon());
        if (direction.getAxisDirection() == Direction.AxisDirection.POSITIVE) {
            addSlice(builder, source, high);
            addSlice(builder, target, low);
        } else {
            addSlice(builder, source, low);
            addSlice(builder, target, high);
        }
        return builder.build();
    }

    private static AABB slice(Direction.Axis axis, double min, double max) {
        return switch (axis) {
            case X -> new AABB(min, 0, 0, max, 1, 1);
            case Y -> new AABB(0, min, 0, 1, max, 1);
            case Z -> new AABB(0, 0, min, 1, 1, max);
        };
    }

    private static void addSlice(SimpleBakedModel.Builder builder, BakedModel model, AABB bounds) {
        RandomSource random = RandomSource.create(42);
        addQuads(builder, model, null, random, bounds);
        for (Direction side : Direction.values()) {
            random.setSeed(42);
            addQuads(builder, model, side, random, bounds);
        }
    }

    private static void addQuads(SimpleBakedModel.Builder builder, BakedModel model, @Nullable Direction side,
                                 RandomSource random, AABB bounds) {
        for (BakedQuad quad : model.getQuads(null, side, random)) {
            boolean outside = false;
            for (Direction.Axis axis : Direction.Axis.values()) {
                double min = Double.POSITIVE_INFINITY;
                double max = Double.NEGATIVE_INFINITY;
                for (int vertex = 0; vertex < 4; vertex++) {
                    double coordinate = BakedQuadHelper.getXYZ(quad.getVertices(), vertex).get(axis);
                    min = Math.min(min, coordinate);
                    max = Math.max(max, coordinate);
                }
                outside |= max < bounds.min(axis) || min > bounds.max(axis);
            }
            if (outside) {
                continue;
            }
            int[] vertices = BakedModelHelper.cropAndMove(quad.getVertices(), quad.getSprite(), bounds, Vec3.ZERO);
            Vec3 origin = BakedQuadHelper.getXYZ(vertices, 0);
            Vec3 edge = BakedQuadHelper.getXYZ(vertices, 1).subtract(origin);
            Vec3 diagonal = BakedQuadHelper.getXYZ(vertices, 2).subtract(origin);
            if (edge.cross(diagonal).lengthSqr() > 1e-12) {
                builder.addUnculledFace(BakedQuadHelper.cloneWithCustomGeometry(quad, vertices));
            }
        }
    }

    private record Stage(BakedModel source, BakedModel target, int pixels) {}
}
