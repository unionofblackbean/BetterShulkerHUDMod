package bettershulkerhud.core;

import static bettershulkerhud.core.MaterialMath.*;
import static bettershulkerhud.core.MaterialMath.Scope.*;

public final class MaterialMathTest {
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    public static void main(String[] args) {
        Stock s = new Stock(16, 128, 64, 3, 0, false);
        check(s.count(AVAILABLE) == 144 && s.count(CARRIED) == 211);
        check(s.count(BOXES) == 128 && s.count(ALL_BOXES) == 192);
        check(s.count(ENDER) == -1 && s.count(TOTAL) == -1);
        check(new Stock(1, 2, 3, 4, 5, true).count(TOTAL) == 15);
        check(quantity("2s+16", 64) == 144 && quantity("1盒+2组+1", 16) == 465);
        check(quantity("1B", 1) == 27 && quantity("0", 64) == 0);
        for (String bad : new String[]{"", "+1", "1+", "-1", "1s++2", "3.1", "99999999b", "1 2", "5ss"})
            check(quantity(bad, 64) == -1);
        check(required(12, 16, 5) == 202 && required(8, 16, 5) == 135 && required(24, 16, 5) == 404);
        check(required(12, 16, 0) - 176 == 16 && required(24, 16, 0) - 320 == 64);
        check(completeModules(320, 24, 0) == 13 && completeModules(320, 24, 5) == 12);
        check(required(MAX_QUANTITY, MAX_MODULES, 100) == 1_999_799_980_002L);
        Alert a = new Alert();
        check(!a.update(40, 32) && !a.update(40, 32));
        check(!a.update(12, 32) && a.update(10, 32) && !a.update(8, 32));
        check(!a.update(-1, 32) && !a.update(0, 32) && a.update(0, 32));
        check(!a.update(50, 32) && !a.update(0, 32) && !a.update(0, 32));
        for (int i = 0; i < 4; i++) check(!a.update(64, 32));
        check(!a.update(0, 32) && a.update(0, 32));
    }
}
