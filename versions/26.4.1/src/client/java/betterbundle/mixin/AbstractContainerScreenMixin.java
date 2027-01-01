package bettershulkerhud.mixin;

import bettershulkerhud.compat.QuickShulkerExtractionController;
import bettershulkerhud.config.Hotkeys;
import bettershulkerhud.event.InventoryDragStoreController;
import bettershulkerhud.gui.BundleCategory;
import bettershulkerhud.gui.BundlePanelInteraction;
import bettershulkerhud.gui.BundlePanelRenderer;
import bettershulkerhud.gui.HudTextInput;
import bettershulkerhud.gui.StorageView;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {
    @Shadow protected abstract SlotWidget getHoveredSlot();

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void onMouseClicked(
            MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (screen instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen) return;
        HudTextInput.blur();
        if (QuickShulkerExtractionController.isCursorTransferInProgress()) {
            cir.setReturnValue(true);
            return;
        }
        double mouseX = event.x();
        double mouseY = event.y();
        SlotWidget hovered = getHoveredSlot();
        Slot hoveredSlot = hovered == null ? null : hovered.slot();
        if (screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen
                && BundlePanelRenderer.isEffectivelyVisible()
                && event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_MIDDLE
                && (event.modifiers() & com.mojang.blaze3d.platform.InputConstants.MOD_ALT) != 0
                && screen.getMenu().getCarried().isEmpty() && hoveredSlot != null
                && hoveredSlot.container instanceof net.minecraft.world.entity.player.Inventory
                && hoveredSlot.getContainerSlot() >= 0 && hoveredSlot.getContainerSlot() < 36
                && bettershulkerhud.util.ShulkerContentsHelper.isShulker(hoveredSlot.getItem())
                && mouseX >= screen.leftPos + hoveredSlot.x && mouseX < screen.leftPos + hoveredSlot.x + 16
                && mouseY >= screen.topPos + hoveredSlot.y && mouseY < screen.topPos + hoveredSlot.y + 16) {
            QuickShulkerExtractionController.toggleBoxProtection(hoveredSlot.getItem());
            cir.setReturnValue(true);
            return;
        }

        if (BundlePanelRenderer.isSourcePickerOpen()
                && !BundlePanelRenderer.isSourcePickerInside(
                mouseX, mouseY, screen.leftPos, screen.topPos, screen.imageHeight)) {
            BundlePanelRenderer.closeSourcePicker();
        }

        if (BundlePanelRenderer.handleScrollBarClick(
                mouseX, mouseY, event.button(),
                screen.leftPos, screen.topPos, screen.imageHeight)) {
            cir.setReturnValue(true);
            return;
        }

        if (InventoryDragStoreController.capture(screen, hoveredSlot, event.button())) {
            cir.setReturnValue(true);
            return;
        }

        // Recipe-book screens receive these controls in their more specific mixin.
        if (!(((Object) this) instanceof AbstractRecipeBookScreen)) {
            if (BundlePanelRenderer.handleAdjustModeClick(
                    mouseX, mouseY, event.button(),
                    screen.leftPos, screen.topPos, screen.imageWidth)) {
                cir.setReturnValue(true);
                return;
            }
            if (BundlePanelRenderer.handleToggleButtonClick(
                    mouseX, mouseY, event.button(),
                    screen.leftPos, screen.topPos, screen.imageWidth)) {
                cir.setReturnValue(true);
                return;
            }

            StorageView storageView = BundlePanelRenderer.getStorageViewAt(
                    mouseX, mouseY, screen.leftPos, screen.topPos, screen.imageHeight);
            if (storageView != null) {
                if (BundlePanelRenderer.selectStorageView(storageView)) {
                    BundlePanelRenderer.playButtonClick();
                }
                cir.setReturnValue(true);
                return;
            }

            if (BundlePanelRenderer.isEffectivelyVisible()) {
                BundleCategory category = BundlePanelRenderer.getCategoryAt(
                        mouseX, mouseY, screen.leftPos, screen.topPos, screen.imageHeight);
                if (category != null) {
                    BundlePanelRenderer.closeSourcePicker();
                    BundlePanelRenderer.playButtonClick();
                    BundlePanelRenderer.currentCategory = category;
                    BundlePanelRenderer.searchQuery = "";
                    BundlePanelRenderer.scrollToTop();
                    cir.setReturnValue(true);
                    return;
                }
            }

            if (BundlePanelRenderer.isEffectivelyVisible()
                    && BundlePanelRenderer.isInsideSearchBar(
                    mouseX, mouseY, screen.leftPos, screen.topPos, screen.imageHeight)) {
                BundlePanelRenderer.closeSourcePicker();
                HudTextInput.focus(screen);
                cir.setReturnValue(true);
                return;
            }
        }

        if (!BundlePanelRenderer.isEffectivelyVisible()) return;
        if (BundlePanelInteraction.isInsidePanel(
                mouseX, mouseY, screen.leftPos, screen.topPos, screen.imageHeight)
                 && BundlePanelInteraction.handlePanelClick(
                mouseX, mouseY, event.button(), event.modifiers(),
                screen.leftPos, screen.topPos, screen.imageHeight)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void onMouseDragged(
            MouseButtonEvent event, double dragX, double dragY,
            CallbackInfoReturnable<Boolean> cir) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (BundlePanelRenderer.handleScrollBarDrag(
                event.y(), event.button(),
                screen.leftPos, screen.topPos, screen.imageHeight)) {
            cir.setReturnValue(true);
            return;
        }
        if (QuickShulkerExtractionController.isCursorTransferInProgress()) {
            cir.setReturnValue(true);
            return;
        }
        if (BundlePanelRenderer.handleToggleButtonDrag(
                event.x(), event.y(), event.button())) {
            cir.setReturnValue(true);
            return;
        }
        if (BundlePanelInteraction.handlePanelDrag(
                event.x(), event.y(), event.button(), event.modifiers(),
                screen.leftPos, screen.topPos, screen.imageHeight)) {
            cir.setReturnValue(true);
            return;
        }
        SlotWidget hovered = getHoveredSlot();
        if (InventoryDragStoreController.capture(screen, hovered == null ? null : hovered.slot(), event.button())) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void onMouseReleased(MouseButtonEvent event, CallbackInfoReturnable<Boolean> cir) {
        BundlePanelInteraction.resetDrag();
        if (BundlePanelRenderer.handleScrollBarRelease(event.button())) {
            cir.setReturnValue(true);
            return;
        }
        if (QuickShulkerExtractionController.isCursorTransferInProgress()) {
            cir.setReturnValue(true);
            return;
        }
        if (BundlePanelRenderer.handleToggleButtonRelease(
                event.x(), event.y(), event.button())) {
            cir.setReturnValue(true);
            return;
        }
        if (InventoryDragStoreController.finishGesture()) {
            cir.setReturnValue(true);
            return;
        }
        if (!BundlePanelRenderer.isEffectivelyVisible()) return;
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (!screen.getMenu().getCarried().isEmpty()
                && BundlePanelRenderer.isInsidePanelBounds(
                event.x(), event.y(), screen.leftPos, screen.topPos, screen.imageHeight)) {
            BundlePanelInteraction.handleStoreCarried(screen);
            cir.setReturnValue(true);
            return;
        }
        if (BundlePanelInteraction.isInsidePanel(
                event.x(), event.y(), screen.leftPos, screen.topPos, screen.imageHeight)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void onKeyPressed(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (bettershulkerhud.compat.QuickShulkerExtractionController.materialTransfer()) {
            if (event.isEscape()) bettershulkerhud.compat.QuickShulkerExtractionController.cancelMaterials();
            cir.setReturnValue(true);
            return;
        }
        if (bettershulkerhud.gui.BundlePanelInteraction.handleHudKey(event)) {
            cir.setReturnValue(true);
            return;
        }
        if (BundlePanelRenderer.onSourcePickerKeyPress(event.key())) {
            cir.setReturnValue(true);
            return;
        }
        if (QuickShulkerExtractionController.isCursorTransferInProgress()) {
            cir.setReturnValue(true);
            return;
        }
        // 26.3 uses SDL scan codes. Route the configured GUI hotkey through the
        // container screen too: synthetic input and some UI layers do not pass
        // it through MaLiLib's global key callback.
        if (Hotkeys.TAKE_TO_OFFHAND.getKeybind().matches(event.key())) {
            AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
            net.minecraft.client.Minecraft client = net.minecraft.client.Minecraft.getInstance();
            double mouseX = client.mouseHandler.getScaledXPos(client.getWindow());
            double mouseY = client.mouseHandler.getScaledYPos(client.getWindow());
            if (QuickShulkerExtractionController.hasActiveOperation()
                    ? BundlePanelRenderer.isInsidePanelBounds(mouseX, mouseY,
                            screen.leftPos, screen.topPos, screen.imageHeight)
                    : BundlePanelInteraction.handleTakeToOffhand(mouseX, mouseY,
                            screen.leftPos, screen.topPos, screen.imageHeight)) {
                cir.setReturnValue(true);
                return;
            }
        }
        if (BundlePanelRenderer.onSearchKeyPress(event.key(), event.modifiers())) {
            cir.setReturnValue(true);
        }
    }

}
