package bettershulkerhud.materials;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

public final class MaterialPlatform {
    private MaterialPlatform() {}
    public static Screen screen() { return Minecraft.getInstance().gui.screen(); }
    public static void show(Screen screen) { Minecraft.getInstance().gui.setScreen(screen); }
    static boolean hidden() { return Minecraft.getInstance().gui.hud.isHidden(); }
}
