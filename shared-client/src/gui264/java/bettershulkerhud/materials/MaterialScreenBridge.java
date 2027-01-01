package bettershulkerhud.materials;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

/** Render hooks for 26.4 / 26.4.1. Keep all material decisions and drawing in the shared client. */
abstract class MaterialScreenBridge extends Screen {
    MaterialScreenBridge(Component title) { super(title); }

    static void registerWatch(Identifier id) {
        HudElementRegistry.addLast(id, MaterialTools::render);
    }

    static void playWarning(Minecraft client) {
        client.getSoundManager().play(SimpleSoundInstance.forUI(
                Holder.direct(SoundEvents.EXPERIENCE_ORB_PICKUP), 1.4f, 0.25f));
    }

    abstract void drawMaterials(GuiGraphicsExtractor graphics, int mouseX, int mouseY);

    @Override
    public final void extractRenderState(GuiGraphicsExtractor graphics) {
        drawMaterials(graphics, graphics.mouseX(), graphics.mouseY());
        super.extractRenderState(graphics);
    }
}
