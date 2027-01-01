package bettershulkerhud.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

/** Pure cross-box compaction; never moves unrelated cells or emits a move without a net gain. */
public final class Consolidation {
    private Consolidation() {}
    public static final int LIMIT = 54;

    /** Negative cells contain another item. A zero cell is free. */
    public record Box(int slot, List<Integer> amounts, boolean mayUseEmpty) {
        public Box { amounts = List.copyOf(amounts); }
    }
    public record Move(int from, int source, int before, int to, int target, int previous, int amount) {}
    public record Plan(List<Move> moves, int freedBoxes, int freedSlots, int items, boolean capped) {
        public Plan { moves = List.copyOf(moves); }
    }

    private static final class Mutable {
        final Box box;
        final int[] cells;
        int count;
        boolean mixed;
        Mutable(Box source, int limit) {
            box = source;
            cells = source.amounts().stream().mapToInt(Integer::intValue).toArray();
            if (cells.length != 27 || box.slot < 0 || box.slot >= 36) throw new IllegalArgumentException();
            for (int n : cells) {
                if (n > limit || n < -1) throw new IllegalArgumentException();
                if (n < 0) mixed = true;
                else count += n;
            }
        }
        int occupied() {
            int used = 0;
            for (int n : cells) if (n > 0) used++;
            return used;
        }
        int partial(int limit) {
            int best = -1;
            for (int i = 0; i < cells.length; i++) {
                int n = cells[i];
                if (n > 0 && n < limit && (best < 0 || n > cells[best])) best = i;
            }
            return best;
        }
        int empty() {
            if (box.mayUseEmpty) for (int i = 0; i < cells.length; i++) if (cells[i] == 0) return i;
            return -1;
        }
        int smallest() {
            int best = -1;
            for (int i = 0; i < cells.length; i++)
                if (cells[i] > 0 && (best < 0 || cells[i] < cells[best])) best = i;
            return best;
        }
    }

    public static Plan plan(List<Box> source, int limit) {
        if (limit < 2 || limit > 99 || source.size() > 36) throw new IllegalArgumentException();
        var ids = new HashSet<Integer>();
        List<Mutable> boxes = new ArrayList<>();
        int originalSlots = 0;
        for (var b : source) {
            if (!ids.add(b.slot)) throw new IllegalArgumentException();
            var box = new Mutable(b, limit);
            if (box.count == 0) continue;
            originalSlots += box.occupied();
            boxes.add(box);
        }
        // Fixed direction: later boxes feed earlier ones. Never let a receiver become a donor.
        boxes.sort(Comparator.comparingInt((Mutable b) -> b.count).reversed().thenComparingInt(b -> b.box.slot));
        var moves = new ArrayList<Move>();
        int receiver = 0;
        int donor = boxes.size() - 1;
        int moved = 0;
        int savedBoxes = 0;
        boolean capped = false;
        int committed = 0, freedSlots = 0, freedBoxes = 0, itemCount = 0;
        while (donor > receiver) {
            var src = boxes.get(donor);
            int srcCell = src.smallest();
            if (srcCell < 0) { donor--; continue; }
            int target = -1;
            int index = 0;
            for (; index < donor; index++) {
                target = boxes.get(index).partial(limit);
                if (target >= 0) break;
            }
            if (target < 0) {
                // In mixed-box mode only fill existing stacks, never spill into empty slots.
                if (src.mixed) { donor--; continue; }
                for (index = 0; index < donor; index++) {
                    target = boxes.get(index).empty();
                    if (target >= 0) break;
                }
            }
            if (target < 0) break;
            if (moves.size() >= LIMIT) { capped = true; break; }
            receiver = Math.max(receiver, index);
            var dst = boxes.get(index);
            int n = Math.min(src.cells[srcCell], limit - dst.cells[target]);
            moves.add(new Move(src.box.slot, srcCell, src.cells[srcCell],
                    dst.box.slot, target, dst.cells[target], n));
            src.cells[srcCell] -= n;
            dst.cells[target] += n;
            src.count -= n;
            dst.count += n;
            moved += n;
            if (src.count == 0 && !src.mixed) savedBoxes++;
            int used = 0;
            for (var box : boxes) used += box.occupied();
            int saved = originalSlots - used;
            // Drop an unproductive suffix, e.g. moving a full stack without freeing a box.
            if (savedBoxes > freedBoxes || saved > freedSlots) {
                committed = moves.size();
                freedBoxes = savedBoxes;
                freedSlots = saved;
                itemCount = moved;
            }
        }
        return new Plan(moves.subList(0, committed), freedBoxes, freedSlots, itemCount, capped);
    }
}
