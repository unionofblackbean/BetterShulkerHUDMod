package bettershulkerhud;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModDependency;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;

/** The universal JAR must not force a client library onto a dedicated server. */
public final class HudClientSupport {
    private static boolean notified;

    private HudClientSupport() {}

    // This check also runs while mixins are being selected. No MaLiLib references here.
    private static final ModDependency MALILIB = FabricLoader.getInstance()
            .getModContainer("better-shulker-hud").orElseThrow().getMetadata().getDependencies()
            .stream().filter(d -> d.getKind() == ModDependency.Kind.RECOMMENDS
                    && d.getModId().equals("malilib")).findFirst().orElseThrow();

    public static boolean enabled() {
        return FabricLoader.getInstance().getModContainer("malilib")
                .map(m -> MALILIB.matches(m.getMetadata().getVersion())).orElse(false);
    }

    static boolean enableOrNotify() {
        if (enabled()) return true;
        String range = MALILIB.getVersionRequirements().iterator().next().toString();
        BetterBundleMod.LOGGER.warn("Better Shulker HUD disabled: install MaLiLib {} on the client.", range);
        // CLIENT_STARTED is too early: SystemToast freezes translated lines at construction.
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (notified || !client.isGameLoadFinished()) return;
            notified = true;
            SystemToast.add(client.gui.toastManager(), new SystemToast.SystemToastId(12000L),
                    Component.literal("Better Shulker HUD"),
                    Component.translatable("message.better-shulker-hud.missing_malilib", range));
        });
        return false;
    }
}
