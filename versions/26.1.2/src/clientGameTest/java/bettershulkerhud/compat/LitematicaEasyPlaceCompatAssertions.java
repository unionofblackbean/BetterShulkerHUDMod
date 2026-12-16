package bettershulkerhud.compat;

public final class LitematicaEasyPlaceCompatAssertions {
    private LitematicaEasyPlaceCompatAssertions() {}

    public static void verifyPolicy() {
        assertFalse(LitematicaEasyPlaceCompat.shouldPreserveEmptyBucketSelection(
                        false, true, true),
                "inactive easy place must not affect bucket selection");
        assertFalse(LitematicaEasyPlaceCompat.shouldPreserveEmptyBucketSelection(
                        true, false, true),
                "non-water projection items must retain normal selection");
        assertFalse(LitematicaEasyPlaceCompat.shouldPreserveEmptyBucketSelection(
                        true, true, false),
                "non-bucket tools must retain normal selection");
        assertTrue(LitematicaEasyPlaceCompat.shouldPreserveEmptyBucketSelection(
                        true, true, true),
                "easy place must not replace a deliberately held empty bucket with water");
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void assertFalse(boolean condition, String message) {
        if (condition) throw new AssertionError(message);
    }
}
