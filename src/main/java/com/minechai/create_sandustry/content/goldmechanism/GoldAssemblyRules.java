package com.minechai.create_sandustry.content.goldmechanism;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Pure rules shared by world generation, runtime recipes and the exhaustive cost audit. */
public final class GoldAssemblyRules {
    public static final int MAX_PART = 9;
    private static final long SALT = 0x53414E44474F4C44L;

    public record Operation(boolean subtract, int left, int right) {
        public int stage() {
            return Math.max(left, right);
        }

        public int auxiliary() {
            return Math.min(left, right);
        }

        public int result() {
            return Math.floorMod(subtract ? left - right : left + right, 10);
        }
    }

    private static final List<List<Operation>> OPERATIONS = createOperations();

    private static List<List<Operation>> createOperations() {
        List<List<Operation>> stages = new ArrayList<>();
        stages.add(List.of());
        for (int stage = 1; stage <= MAX_PART; stage++) {
            List<Operation> operations = new ArrayList<>();
            for (int k = 0; k <= stage; k++) {
                operations.add(new Operation(false, stage, k));
                operations.add(new Operation(true, stage, k));
                if (k != stage) operations.add(new Operation(true, k, stage));
            }
            stages.add(operations.stream().filter(operation -> operation.result() != 0).toList());
        }
        return List.copyOf(stages);
    }

    public static List<Operation> paths(int stage, int required) {
        return OPERATIONS.get(stage).stream().filter(operation -> operation.result() == required).toList();
    }

    public static List<Integer> candidates(int stage, List<Integer> used) {
        return OPERATIONS.get(stage).stream().map(Operation::result).distinct().sorted()
                .filter(value -> !used.contains(value)).toList();
    }

    public static boolean isLegal(List<Integer> order) {
        if (order.size() != MAX_PART || order.stream().distinct().count() != MAX_PART) return false;
        for (int stage = 1; stage <= MAX_PART; stage++) {
            if (paths(stage, order.get(stage - 1)).isEmpty()) return false;
        }
        return true;
    }

    public static List<Integer> generate(long seed) {
        SplittableRandom random = new SplittableRandom(seed ^ SALT);
        List<Integer> order = new ArrayList<>(MAX_PART);
        for (int stage = 1; stage <= MAX_PART; stage++) {
            List<Integer> candidates = candidates(stage, order);
            order.add(candidates.get(random.nextInt(candidates.size())));
        }
        return List.copyOf(order);
    }

    private GoldAssemblyRules() {}
}
