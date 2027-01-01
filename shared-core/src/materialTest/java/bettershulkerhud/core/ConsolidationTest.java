package bettershulkerhud.core;

import java.util.*;
import static bettershulkerhud.core.Consolidation.*;

public final class ConsolidationTest {
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    private static Box box(int id, int... contents) {
        List<Integer> list = new ArrayList<>();
        for (int n : contents) list.add(n);
        while (list.size() < 27) list.add(0);
        return new Box(id, list, true);
    }

    public static void main(String[] args) {
        var basic = plan(List.of(box(9, 40), box(3, 12, 12)), 64);
        check(basic.moves().size() == 2 && basic.items() == 24);
        check(basic.freedSlots() == 2 && basic.freedBoxes() == 1);
        check(plan(List.of(box(0, 4), box(2, 4, -1)), 16).freedBoxes() == 0);
        check(plan(List.of(box(1, 64), box(4, 64)), 64).freedBoxes() == 1);
        check(plan(List.of(box(1, 16)), 16).moves().isEmpty());
        var rng = new Random(44332);
        for (int test = 0; test < 2000; test++) {
            int max = test % 2 == 0 ? 64 : 16;
            int n = 2 + rng.nextInt(11);
            List<Box> input = new ArrayList<>();
            int[][] state = new int[n][27];
            int occupied = 0, boxes = 0;
            for (int i = 0; i < n; i++) {
                boolean mixed = rng.nextBoolean();
                int size = 1 + rng.nextInt(26);
                for (int slot = 0; slot < size; slot++) state[i][slot] = 1 + rng.nextInt(max);
                if (mixed) state[i][26] = -1;
                occupied += size;
                boxes++;
                input.add(new Box(i, Arrays.stream(state[i]).boxed().toList(), !mixed));
            }

            var p = plan(input, max);
            int sum = 0;
            Set<Integer> receivers = new HashSet<>();
            for (var move : p.moves()) {
                check(move.from() != move.to() && !receivers.contains(move.from()));
                receivers.add(move.to());
                int current = state[move.from()][move.source()], prior = state[move.to()][move.target()];
                int amount = move.amount();
                check(current == move.before() && prior == move.previous());
                check(amount > 0 && amount <= current && prior >= 0 && prior + amount <= max);
                check(prior != 0 || input.get(move.to()).mayUseEmpty());
                state[move.from()][move.source()] -= amount;
                state[move.to()][move.target()] += amount;
                sum += amount;
            }
            for (int[] cells : state) {
                if (Arrays.stream(cells).anyMatch(x -> x != 0)) boxes--;
                occupied -= (int) Arrays.stream(cells).filter(x -> x > 0).count();
            }
            check(p.items() == sum && p.freedSlots() == occupied && p.freedBoxes() == boxes);
            check(p.moves().size() <= LIMIT);
            check(p.moves().isEmpty() || occupied > 0 || boxes > 0);
        }
    }
}
