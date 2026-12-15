package bettershulkerhud.mixin;

import bettershulkerhud.gui.BundlePanelRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
public abstract class InventoryScreenMixin {

    @Inject(method = "extractContents", at = @At("TAIL"))
    private void onExtractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        AbstractContainerScreen<?> self = (AbstractContainerScreen<?>) (Object) this;
        if (self instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen) return;
        BundlePanelRenderer.render(graphics,
                self.leftPos,
                self.topPos,
                self.imageHeight,
                mouseX, mouseY);

        var player = net.minecraft.client.Minecraft.getInstance().player;
        if (player != null && BundlePanelRenderer.isEffectivelyVisible()) {
            for (Slot slot : self.getMenu().slots) {
                if (slot.container != player.getInventory() || !slot.isActive()
                        || !bettershulkerhud.util.ShulkerContentsHelper.isShulker(slot.getItem())) continue;
                int x = self.leftPos + slot.x;
                int y = self.topPos + slot.y;
                if (BundlePanelRenderer.isHighlighted(slot.getContainerSlot())) {
                    int color = 0xFF65EADA;
                    graphics.fill(x-1, y-1, x+17, y, color);
                    graphics.fill(x-1, y+16, x+17, y+17, color);
                    graphics.fill(x-1, y, x, y+16, color);
                    graphics.fill(x+16, y, x+17, y+16, color);
                }
                if (bettershulkerhud.compat.QuickShulkerExtractionController.isProtectedBox(slot.getItem())) {
                    graphics.fill(x, y, x+7, y+8, 0xCC302514);
                    graphics.fill(x+2, y+1, x+5, y+5, 0xFFFFCB55);
                    graphics.fill(x+3, y+2, x+4, y+4, 0xFF302514);
                    graphics.fill(x+1, y+4, x+6, y+7, 0xFFFFCB55);
                }
            }
        }

        BundlePanelRenderer.renderToggleButton(
                graphics,
                BundlePanelRenderer.toggleX(self.leftPos, self.imageWidth),
                BundlePanelRenderer.toggleY(self.topPos),
                mouseX,
                mouseY);

        if (self instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen) {
            BundlePanelRenderer.renderAdjustControls(graphics, mouseX, mouseY);
        }
    }

    @Inject(method = "extractSlot", at = @At("HEAD"), cancellable = true)
    private void betterShulkerHud$hideCursorStagingSlot(
            GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY,
            CallbackInfo ci) {
        AbstractContainerScreen<?> self = (AbstractContainerScreen<?>) (Object) this;
        if (self instanceof InventoryScreen
                && betterShulkerHud$isCursorStagingSlot(slot)) {
            ci.cancel();
        }
    }

    @Inject(method = "extractTooltip", at = @At("HEAD"), cancellable = true)
    private void betterShulkerHud$hideCursorStagingTooltip(
            GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
        AbstractContainerScreen<?> self = (AbstractContainerScreen<?>) (Object) this;
        if (BundlePanelRenderer.isSourcePickerOpen()
                && BundlePanelRenderer.isSourcePickerInside(
                mouseX, mouseY, self.leftPos, self.topPos, self.imageHeight)) {
            ci.cancel();
            return;
        }
        if (self instanceof InventoryScreen
                && betterShulkerHud$isCursorStagingSlot(self.hoveredSlot)) {
            ci.cancel();
        }
    }

    @Inject(method = "extractCarriedItem", at = @At("TAIL"))
    private void betterShulkerHud$renderCursorTransferPreview(
            GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if ((Object) this instanceof InventoryScreen) {
            BundlePanelRenderer.renderCursorTransferPreview(graphics, mouseX, mouseY);
        }
    }

    @Unique
    private static boolean betterShulkerHud$isCursorStagingSlot(Slot slot) {
        int stagingInventorySlot = bettershulkerhud.compat
                .QuickShulkerExtractionController.getCursorStagingInventorySlot();
        if (slot == null || stagingInventorySlot < 0
                || net.minecraft.client.Minecraft.getInstance().player == null) return false;
        var inventory = net.minecraft.client.Minecraft.getInstance().player.getInventory();
        return slot.container == inventory
                && slot.getContainerSlot() == stagingInventorySlot;
    }
}
