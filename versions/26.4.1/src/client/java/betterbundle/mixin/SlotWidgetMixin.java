package bettershulkerhud.mixin;

import bettershulkerhud.compat.QuickShulkerExtractionController;
import bettershulkerhud.gui.BundlePanelRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 26.4 draws each slot and schedules its tooltip from the slot widget. */
@Mixin(SlotWidget.class)
public abstract class SlotWidgetMixin {
    @Shadow public abstract Slot slot();

    @Unique
    private boolean betterShulkerHud$isStagingSlot() {
        int staging = QuickShulkerExtractionController.getCursorStagingInventorySlot();
        if (staging < 0) return false;
        Minecraft client = Minecraft.getInstance();
        return client.gui.screen() instanceof InventoryScreen && client.player != null
                && slot().container == client.player.getInventory() && slot().getContainerSlot() == staging;
    }

    @Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
    private void betterShulkerHud$hideStagingItem(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (betterShulkerHud$isStagingSlot()) ci.cancel();
    }

    @Inject(method = "extractTooltipForNextRenderPass", at = @At("HEAD"), cancellable = true)
    private void betterShulkerHud$hideCoveredTooltip(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (betterShulkerHud$isStagingSlot()
                || (BundlePanelRenderer.isSourcePickerOpen()
                && Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> screen
                && BundlePanelRenderer.isSourcePickerInside(graphics.mouseX(), graphics.mouseY(),
                screen.leftPos, screen.topPos, screen.imageHeight))) ci.cancel();
    }
}
