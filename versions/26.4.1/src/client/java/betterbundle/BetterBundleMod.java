package bettershulkerhud;

import bettershulkerhud.compat.StorageClientNetwork;
import bettershulkerhud.compat.QuickShulkerExtractionController;
import bettershulkerhud.gui.BundlePanelInteraction;
import bettershulkerhud.gui.BundlePanelRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class BetterBundleMod implements ClientModInitializer {
    public static final String MOD_ID = Reference.MOD_ID;
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        if (!HudClientSupport.enableOrNotify()) return;
        StorageClientNetwork.initialize();
        // 26.4 inherits mouseScrolled from ContainerEventHandler. Intercept only the HUD's scroll region.
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof AbstractContainerScreen<?> menu)) return;
            ScreenMouseEvents.allowMouseScroll(screen).register((current, x, y, dx, dy) -> {
                if (current != client.gui.screen() || !BundlePanelRenderer.isEffectivelyVisible()) return true;
                if (QuickShulkerExtractionController.isCursorTransferInProgress()) return false;
                return !BundlePanelInteraction.handleScroll(x, y, dy, menu.leftPos, menu.topPos, menu.imageHeight);
            });
        });
        bettershulkerhud.materials.MaterialTools.register();
        BetterShulkerInitHandler.register();
    }
}
