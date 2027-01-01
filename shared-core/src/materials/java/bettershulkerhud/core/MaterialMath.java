package bettershulkerhud.core;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Inventory-only maths, independent of game mappings and rendering. */
public final class MaterialMath {
    private MaterialMath() {}
    public static final int MAX_QUANTITY = 99_999_999;
    public static final int MAX_MODULES = 9_999;
    private static final Pattern TERM = Pattern.compile("([0-9]{1,8})([bs]?)");

    public enum Scope { AVAILABLE, LOOSE, BOXES, ALL_BOXES, CARRIED, BUNDLES, ENDER, TOTAL }
    public record Stock(int loose, int boxes, int protectedBoxes, int bundles, int ender, boolean enderKnown) {
        /** An unknown ender chest must not be mistaken for an empty ender chest. */
        public int count(Scope scope) {
            return switch (scope) {
                case AVAILABLE -> loose + boxes;
                case LOOSE -> loose;
                case BOXES -> boxes;
                case ALL_BOXES -> boxes + protectedBoxes;
                case CARRIED -> loose + boxes + protectedBoxes + bundles;
                case BUNDLES -> bundles;
                case ENDER -> enderKnown ? ender : -1;
                case TOTAL -> enderKnown ? count(Scope.CARRIED) + ender : -1;
            };
        }
    }

    public static int quantity(String input, int stackSize) {
        if (input == null || input.length() > 64 || stackSize <= 0) return -1;
        String expression = input.trim().toLowerCase(Locale.ROOT).replace("组", "s").replace("盒", "b");
        long sum = 0;
        for (String term : expression.split("\\+", -1)) {
            Matcher m = TERM.matcher(term.trim());
            if (!m.matches()) return -1;
            long factor = switch (m.group(2)) {
                case "s" -> stackSize;
                case "b" -> stackSize * 27L;
                default -> 1;
            };
            sum += Integer.parseInt(m.group(1)) * factor;
            if (sum > MAX_QUANTITY) return -1;
        }
        return (int) sum;
    }

    public static long required(int perModule, int modules, int marginPercent) {
        if (perModule <= 0 || perModule > MAX_QUANTITY || modules < 1 || modules > MAX_MODULES
                || marginPercent < 0 || marginPercent > 100) throw new IllegalArgumentException();
        // Round the total just once, not each module or stack.
        return ((long) perModule * modules * (100 + marginPercent) + 99) / 100;
    }

    public static int completeModules(int stock, int perModule, int marginPercent) {
        if (perModule <= 0 || marginPercent < 0 || marginPercent > 100) throw new IllegalArgumentException();
        return (int) (Math.max(stock, 0) * 100L / (perModule * (100L + marginPercent)));
    }

    /** Debounce short inventory transitions; rearm only after stable recovery. */
    public static final class Alert {
        private int lastBand = -1;
        private int candidate = -1;
        private int repeats;
        public boolean update(int count, int threshold) {
            if (count < 0 || threshold < 0) {
                candidate = -1;
                repeats = 0;
                return false;
            }
            int band = count == 0 ? 2 : count <= threshold ? 1 : 0;
            if (candidate != band) {
                candidate = band;
                repeats = 1;
            } else if (repeats < 4) repeats++;
            if (repeats < (band < lastBand ? 4 : 2)) return false;
            boolean warn = lastBand >= 0 && band > lastBand;
            lastBand = band;
            return warn;
        }
    }
}
