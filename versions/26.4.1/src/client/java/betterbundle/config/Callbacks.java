package bettershulkerhud.config;

import bettershulkerhud.gui.BundlePanelInteraction;
import bettershulkerhud.gui.GuiConfigs;
import fi.dy.masa.malilib.gui.GuiBase;
import fi.dy.masa.malilib.hotkeys.KeyCallbackToggleBoolean;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

public final class Callbacks {
    private Callbacks() {}

    public static void init() {
        Hotkeys.OPEN_CONFIG_GUI.getKeybind().setCallback((action, keybind) -> {
            GuiBase.openGui(new GuiConfigs());
            return true;
        });

        Hotkeys.TAKE_TO_OFFHAND.getKeybind().setCallback((action, keybind) -> {
            Minecraft client = Minecraft.getInstance();
            if (!(client.gui.screen() instanceof AbstractContainerScreen<?> screen)) return false;
            double mouseX = client.mouseHandler.getScaledXPos(client.getWindow());
            double mouseY = client.mouseHandler.getScaledYPos(client.getWindow());
            return BundlePanelInteraction.handleTakeToOffhand(
                    mouseX, mouseY, screen.leftPos, screen.topPos, screen.imageHeight);
        });

        Hotkeys.MATERIAL_TOOLS.getKeybind().setCallback(
                (action, keybind) -> bettershulkerhud.materials.MaterialTools.open());
        Hotkeys.MATERIAL_TOGGLE.getKeybind().setCallback(
                (action, keybind) -> bettershulkerhud.materials.MaterialTools.toggleVisible());
        Hotkeys.MATERIAL_NEXT.getKeybind().setCallback(
                (action, keybind) -> bettershulkerhud.materials.MaterialTools.nextPage());

        for (var feature : Configs.Features.OPTIONS) {
            feature.getKeybind().setCallback(new KeyCallbackToggleBoolean(feature));
        }
    }
}
