package bettershulkerhud.core;

import java.util.List;
import static bettershulkerhud.core.SourcePolicy.*;
import static bettershulkerhud.core.SourcePolicy.Mode.*;

public final class SourcePolicyTest {
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        var mixed = new Cell(0, 0, 1, 1, 32, false);
        var full = new Cell(5, 0, 64, 84, 84, false);
        var partial = new Cell(5, 3, 20, 84, 84, false);
        var low = new Cell(9, 0, 16, 16, 16, false);
        var preferred = new Cell(15, 1, 32, 32, 34, true);
        var all = List.of(mixed, full, partial, low, preferred);
        check(rank(all, ORIGINAL).equals(all));
        check(rank(all, PARTIAL).equals(List.of(mixed, low, partial, preferred, full)));
        check(rank(all, EMPTY_BOX).getFirst().equals(low));
        check(rank(all, FEWEST).subList(0, 2).equals(List.of(full, partial)));
        check(rank(all, PREFERRED).getFirst().equals(preferred));
        check(rank(all, STRICT).equals(List.of(preferred)));
        check(rank(List.of(mixed, full), STRICT).isEmpty());
        check(rank(List.of(mixed, full), PREFERRED).getFirst().equals(mixed));
        check(rank(List.of(new Cell(0, 0, 0, 0, 0, true)), STRICT).isEmpty());
    }
}
