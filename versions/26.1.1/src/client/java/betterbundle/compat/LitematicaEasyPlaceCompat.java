package bettershulkerhud.compat;

import bettershulkerhud.BetterBundleMod;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public final class LitematicaEasyPlaceCompat {
    private static final String LITEMATICA_MOD_ID = "litematica";

    private static boolean initialized;
    private static boolean available;
    private static Object easyPlaceMode;
    private static Method getBooleanValue;
    private static Method isHandling;
    /** Null on Litematica builds that predate the EASY_PLACE_POST_REWRITE option. */
    private static Object easyPlacePostRewrite;
    private static boolean replayInitialized;
    private static boolean replayAvailable;
    private static Method handleEasyPlaceWithMessage;
    private static Method getSchematicWorld;

    private LitematicaEasyPlaceCompat() {}

    public static boolean shouldBlockFallbackPlacement(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof BlockItem)) {
            return false;
        }
        initialize();
        if (!available) return false;

        try {
            boolean enabled = (boolean) getBooleanValue.invoke(easyPlaceMode);
            boolean postRewrite = isPostRewriteEnabled();
            boolean handling = (boolean) isHandling.invoke(null);
            return shouldBlockFallback(enabled, handling, postRewrite, true);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            available = false;
            BetterBundleMod.LOGGER.warn(
                    "Disabling Litematica easy-place fallback guard after a compatibility error",
                    exception);
            return false;
        }
    }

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

    static boolean shouldBlockFallback(
            boolean easyPlaceEnabled, boolean easyPlaceHandling, boolean blockItem) {
        return shouldBlockFallback(easyPlaceEnabled, easyPlaceHandling, true, blockItem);
    }

    /**
     * Litematica only intercepts right-clicks through EasyPlaceUtils while
     * EASY_PLACE_POST_REWRITE is enabled; without that option {@code isHandling} stays
     * permanently false. Cancelling the vanilla placement in that state does not stop the
     * server (ServerboundUseItemOnPacket is always sent) - it only removes the client-side
     * BlockItem.place call, which is what plays the placement sound and runs the local
     * prediction. So the guard must mirror Litematica's own gate.
     */
    static boolean shouldBlockFallback(
            boolean easyPlaceEnabled, boolean easyPlaceHandling, boolean postRewrite,
            boolean blockItem) {
        return easyPlaceEnabled && postRewrite && !easyPlaceHandling && blockItem;
    }

    private static boolean isPostRewriteEnabled() throws ReflectiveOperationException {
        return easyPlacePostRewrite == null || (boolean) getBooleanValue.invoke(easyPlacePostRewrite);
    }

    static boolean shouldPreserveEmptyBucketSelection(
            boolean easyPlaceHandling, boolean waterBucketRequired, boolean emptyBucketHeld) {
        return easyPlaceHandling && waterBucketRequired && emptyBucketHeld;
    }

    public static boolean isHandlingEasyPlace() {
        initialize();
        if (!available) return false;
        try {
            return (boolean) getBooleanValue.invoke(easyPlaceMode)
                    && (boolean) isHandling.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            disableAfterError(exception);
            return false;
        }
    }

    public static BlockState schematicStateAt(BlockPos pos) {
        if (pos == null || !initializeReplay()) return null;
        try {
            Object world = getSchematicWorld.invoke(null);
            return world instanceof Level level ? level.getBlockState(pos) : null;
        } catch (ReflectiveOperationException | RuntimeException exception) {
            disableReplayAfterError(exception);
            return null;
        }
    }

    public static void replayEasyPlace() {
        if (!initializeReplay()) return;
        try {
            if ((boolean) getBooleanValue.invoke(easyPlaceMode)
                    && !(boolean) isHandling.invoke(null)) {
                // Litematica performs its own ray trace, projection checks and placement.
                handleEasyPlaceWithMessage.invoke(null);
            }
        } catch (ReflectiveOperationException | RuntimeException exception) {
            disableReplayAfterError(exception);
        }
    }

    private static void disableAfterError(Exception exception) {
        available = false;
        BetterBundleMod.LOGGER.warn("Disabling Litematica easy-place guard after a compatibility error", exception);
    }

    private static void disableReplayAfterError(Exception exception) {
        replayAvailable = false;
        BetterBundleMod.LOGGER.warn("Disabling Litematica one-click replay after a compatibility error", exception);
    }

    private static synchronized boolean initializeReplay() {
        initialize();
        if (!available) return false;
        if (!replayInitialized) {
            replayInitialized = true;
            try {
                handleEasyPlaceWithMessage = Class.forName(
                        "fi.dy.masa.litematica.util.EasyPlaceUtils")
                        .getMethod("handleEasyPlaceWithMessage");
                getSchematicWorld = Class.forName(
                        "fi.dy.masa.litematica.world.SchematicWorldHandler")
                        .getMethod("getSchematicWorld");
                replayAvailable = true;
            } catch (ReflectiveOperationException | LinkageError exception) {
                BetterBundleMod.LOGGER.warn("Litematica one-click replay is unavailable", exception);
            }
        }
        return replayAvailable;
    }

    private static synchronized void initialize() {
        if (initialized) return;
        initialized = true;
        if (!FabricLoader.getInstance().isModLoaded(LITEMATICA_MOD_ID)) return;

        try {
            Class<?> genericConfigs = Class.forName(
                    "fi.dy.masa.litematica.config.Configs$Generic");
            Field easyPlaceModeField = genericConfigs.getField("EASY_PLACE_MODE");
            easyPlaceMode = easyPlaceModeField.get(null);
            getBooleanValue = easyPlaceMode.getClass().getMethod("getBooleanValue");
            try {
                easyPlacePostRewrite = genericConfigs.getField("EASY_PLACE_POST_REWRITE").get(null);
            } catch (NoSuchFieldException ignored) {
                easyPlacePostRewrite = null;
                BetterBundleMod.LOGGER.warn(
                        "Litematica EASY_PLACE_POST_REWRITE is unavailable; the easy-place "
                                + "fallback guard stays conservative");
            }

            Class<?> easyPlaceUtils = Class.forName(
                    "fi.dy.masa.litematica.util.EasyPlaceUtils");
            isHandling = easyPlaceUtils.getMethod("isHandling");
            available = true;
        } catch (ReflectiveOperationException | LinkageError exception) {
            BetterBundleMod.LOGGER.warn(
                    "Litematica easy-place fallback guard is unavailable", exception);
        }
    }
}
