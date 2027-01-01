package bettershulkerhud.compat;

import bettershulkerhud.BetterBundleMod;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.lang.reflect.Method;

public final class LitematicaEasyPlaceCompat {
    private static final String LITEMATICA_MOD_ID = "litematica";

    private static boolean initialized;
    private static boolean available;
    private static Method isHandling;

    private LitematicaEasyPlaceCompat() {}

    public static boolean shouldPreserveEmptyBucketSelection(
            ItemStack required, ItemStack held) {
        if (required == null || held == null
                || required.getItem() != Items.WATER_BUCKET
                || held.getItem() != Items.BUCKET) return false;
        initialize();
        if (!available) return false;

        try {
            return shouldPreserveEmptyBucketSelection(
                    (boolean) isHandling.invoke(null), true, true);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            available = false;
            BetterBundleMod.LOGGER.warn(
                    "Disabling Litematica empty-bucket selection guard after a compatibility error",
                    exception);
            return false;
        }
    }

    static boolean shouldPreserveEmptyBucketSelection(
            boolean easyPlaceHandling, boolean waterBucketRequired, boolean emptyBucketHeld) {
        return easyPlaceHandling && waterBucketRequired && emptyBucketHeld;
    }

    private static synchronized void initialize() {
        if (initialized) return;
        initialized = true;
        if (!FabricLoader.getInstance().isModLoaded(LITEMATICA_MOD_ID)) return;

        try {
            Class<?> easyPlaceUtils = Class.forName(
                    "fi.dy.masa.litematica.util.EasyPlaceUtils");
            isHandling = easyPlaceUtils.getMethod("isHandling");
            available = true;
        } catch (ReflectiveOperationException | LinkageError exception) {
            BetterBundleMod.LOGGER.warn(
                    "Litematica easy-place compatibility is unavailable", exception);
        }
    }
}
