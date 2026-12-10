package com.minechai.create_sandustry.content.goldmechanism;

import com.minechai.create_sandustry.content.goldmechanism.GoldAssemblyRules.Operation;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

/** Compile alongside GoldAssemblyRules with javac, then pass the output CSV path. */
public final class GoldAssemblyAudit {
    private static final List<Integer> FIXED = List.of(9, 4, 7, 1, 6, 3, 8, 2, 5);
    private static final int[] FIXED_K = {0, 0, 2, 0, 3, 1, 3, 1, 0, 4};
    private static final int[] FIXED_COST = {1, 2, 5, 15, 31, 77, 156, 327, 656, 1313, 2657};

    private final List<Integer> minimumCosts = new ArrayList<>();
    private int allPermutations;
    private Profile cheapest;
    private Profile highestMinimum;
    private Profile mostExpensive;

    public static void main(String[] args) throws IOException {
        verifyOperations();
        var audit = new GoldAssemblyAudit();
        try (var output = Files.newBufferedWriter(Path.of(args[0]))) {
            output.write("installation_order,minimum_precision_mechanisms,maximum_precision_mechanisms\n");
            audit.enumerate(new ArrayList<>(), output);
        }
        audit.report();
    }

    private static void verifyOperations() {
        for (int stage = 1; stage <= 9; stage++) {
            for (int value = 0; value <= 9; value++) {
                var expected = new HashSet<Operation>();
                for (int a = 0; a <= stage; a++) {
                    for (int b = 0; b <= stage; b++) {
                        if (Math.max(a, b) != stage || value == 0) continue;
                        if (a >= b && (a + b) % 10 == value) expected.add(new Operation(false, a, b));
                        if ((10 + a - b) % 10 == value) expected.add(new Operation(true, a, b));
                    }
                }
                var actual = GoldAssemblyRules.paths(stage, value);
                check(actual.size() == expected.size() && expected.equals(new HashSet<>(actual)), "Operation set");
            }
        }
        check(GoldAssemblyRules.paths(8, 6).equals(List.of(
                new Operation(true, 8, 2), new Operation(true, 4, 8), new Operation(false, 8, 8))), "Three ways to install 6 at stage 8");
        for (long seed = -1024; seed < 1024; seed++) {
            var generated = GoldAssemblyRules.generate(seed);
            check(GoldAssemblyRules.isLegal(generated) && generated.equals(GoldAssemblyRules.generate(seed)), "Generated plan");
        }
    }

    private void enumerate(List<Integer> path, BufferedWriter output) throws IOException {
        if (path.size() == 9) {
            allPermutations++;
            boolean expected = List.of(1, 2, 9).contains(path.get(0)) && List.of(1, 2, 3, 4, 8, 9).contains(path.get(1));
            check(GoldAssemblyRules.isLegal(path) == expected, "Reachability");
            if (!expected) return;

            Profile min = optimize(path, false);
            Profile max = optimize(path, true);
            minimumCosts.add(min.cost());
            if (cheapest == null || min.cost() < cheapest.cost()) cheapest = min;
            if (highestMinimum == null || min.cost() > highestMinimum.cost()) highestMinimum = min;
            if (mostExpensive == null || max.cost() > mostExpensive.cost()) mostExpensive = max;
            String order = path.stream().map(String::valueOf).reduce("0", String::concat);
            output.write(order + "," + min.cost() + "," + max.cost() + "\n");
            return;
        }
        for (int next = 1; next <= 9; next++) {
            if (path.contains(next)) continue;
            path.add(next);
            enumerate(path, output);
            path.removeLast();
        }
    }

    private static Profile optimize(List<Integer> path, boolean max) {
        int[] auxiliary = new int[10];
        int[] costs = {1, 2, 0, 0, 0, 0, 0, 0, 0, 0, 0};
        for (int stage = 1; stage <= 9; stage++) {
            int best = max ? 0 : Integer.MAX_VALUE;
            for (Operation operation : GoldAssemblyRules.paths(stage, path.get(stage - 1))) {
                int k = operation.auxiliary();
                if (max ? costs[k] > best : costs[k] < best) {
                    best = costs[k];
                    auxiliary[stage] = k;
                }
            }
            costs[stage + 1] = 2 * costs[stage] + best;
        }
        return new Profile(List.copyOf(path), costs, auxiliary);
    }

    private void report() {
        check(allPermutations == 362880 && minimumCosts.size() == 75600, "Permutation counts");
        minimumCosts.sort(Integer::compareTo);
        double median = (minimumCosts.get(37799) + minimumCosts.get(37800)) / 2.0;
        System.out.printf("permutations=%d legal=%d min=%d median=%.1f max_of_min=%d max_any_path=%d%n",
                allPermutations, minimumCosts.size(), cheapest.cost(), median, highestMinimum.cost(), mostExpensive.cost());
        for (int stage = 1; stage <= 9; stage++) {
            int k = FIXED_K[stage];
            check(GoldAssemblyRules.paths(stage, FIXED.get(stage - 1)).stream().anyMatch(operation -> operation.auxiliary() == k),
                    "Fixed example uses a legal path");
            check(FIXED_COST[stage + 1] == 2 * FIXED_COST[stage] + FIXED_COST[k], "Fixed cost");
        }
        print("fixed", new Profile(FIXED, FIXED_COST, FIXED_K));
        print("fixed_optimized", optimize(FIXED, false));
        print("cheapest", cheapest);
        print("highest_minimum", highestMinimum);
        print("most_expensive", mostExpensive);
    }

    private static void print(String label, Profile profile) {
        int[] counts = new int[11];
        counts[10] = 1;
        for (int stage = 9; stage >= 1; stage--) {
            int count = counts[stage + 1];
            counts[stage] += 2 * count;
            counts[profile.auxiliary[stage]] += count;
        }
        counts[0] += 2 * counts[1];
        check(counts[0] == profile.cost(), "Forward cost and purchase quantities agree");
        int[] installs = Arrays.copyOfRange(counts, 1, 11);
        int[] crafts = Arrays.copyOfRange(counts, 2, 11);
        System.out.printf("%s order=%s raw=%d cumulative=%s produced_P0_to_P10=%s installs_1_to_10=%s crafts_at_P1_to_P9=%s%n",
                label, profile.order, profile.cost(), Arrays.toString(profile.costs), Arrays.toString(counts),
                Arrays.toString(installs), Arrays.toString(crafts));
    }

    private static void check(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }

    private record Profile(List<Integer> order, int[] costs, int[] auxiliary) {
        int cost() {
            return costs[10];
        }
    }
}
