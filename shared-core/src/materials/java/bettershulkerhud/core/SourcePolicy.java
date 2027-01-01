package bettershulkerhud.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Pure selection: stable tiebreakers and no fallback out of an explicit restriction. */
public final class SourcePolicy {
    private SourcePolicy() {}
    public enum Role { SINGLE, STACK, CURSOR, QUANTITY, MAIN_HAND, OFFHAND, PROJECTION, TOP_UP, PROJECT }
    public enum Mode { INHERIT, ORIGINAL, EMPTY_BOX, PARTIAL, FEWEST, PREFERRED, STRICT }

    public record Cell(int box, int slot, int amount, int matchingInBox, int allInBox, boolean preferred) {}

    public static List<Cell> rank(List<Cell> candidates, Mode mode) {
        List<Cell> result = new ArrayList<>(candidates);
        result.removeIf(c -> c.amount <= 0 || mode == Mode.STRICT && !c.preferred);
        Comparator<Cell> order = switch (mode) {
            case PARTIAL -> Comparator.comparingInt(Cell::amount);
            case EMPTY_BOX -> Comparator.comparingInt((Cell c) -> c.allInBox - c.matchingInBox)
                    .thenComparingInt(Cell::matchingInBox).thenComparingInt(Cell::box)
                    .thenComparingInt(Cell::amount);
            case FEWEST -> Comparator.comparingInt(Cell::matchingInBox).reversed()
                    .thenComparingInt(Cell::box).thenComparing(Comparator.comparingInt(Cell::amount).reversed());
            case PREFERRED -> Comparator.comparing(Cell::preferred).reversed();
            default -> null;
        };
        if (order != null) result.sort(order.thenComparingInt(Cell::box).thenComparingInt(Cell::slot));
        return List.copyOf(result);
    }
}
