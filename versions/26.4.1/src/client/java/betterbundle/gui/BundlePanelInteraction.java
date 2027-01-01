package bettershulkerhud.gui;

import bettershulkerhud.compat.QuickShulkerExtractionController;
import bettershulkerhud.compat.StorageClientNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;

import java.util.List;

public final class BundlePanelInteraction {
    private static int lastExtractDragCell = -1;
    private static int lastExtractDragButton = -1;
    private static boolean suppressExtractDragUntilRelease;

    private BundlePanelInteraction() {}

    private static int gridX(int leftPos) {
        return BundlePanelRenderer.gridX(leftPos);
    }

    private static int gridY(int topPos, int imageHeight) {
        return BundlePanelRenderer.gridY(topPos, imageHeight);
    }

    private static int getGridCell(
            double mouseX, double mouseY,
            int leftPos, int topPos, int imageHeight) {
        int relX = (int) mouseX - gridX(leftPos);
        int relY = (int) mouseY - gridY(topPos, imageHeight);
        if (relX < 0 || relY < 0) return -1;

        int stride = BundlePanelRenderer.SLOT_SIZE + BundlePanelRenderer.SLOT_SPACING;
        int columns = BundlePanelRenderer.columnCount(leftPos);
        int rows = BundlePanelRenderer.visibleRowCount(topPos, imageHeight);
        int col = relX / stride;
        int row = relY / stride;
        if (col >= columns || row >= rows) return -1;
        if (relX % stride >= BundlePanelRenderer.SLOT_SIZE
                || relY % stride >= BundlePanelRenderer.SLOT_SIZE) return -1;
        return row * columns + col;
    }

    private static BundlePanelRenderer.FlatItem getClickedItem(
            double mouseX, double mouseY,
            int leftPos, int topPos, int imageHeight) {
        List<BundlePanelRenderer.FlatItem> items = BundlePanelRenderer.getVisibleItems();
        if (items.isEmpty()) return null;
        int cell = getGridCell(mouseX, mouseY, leftPos, topPos, imageHeight);
        if (cell < 0) return null;
        int columns = BundlePanelRenderer.columnCount(leftPos);
        int row = cell / columns;
        int col = cell % columns;
        int index = (BundlePanelRenderer.getScrollOffset() + row) * columns + col;
        return index < items.size() ? items.get(index) : null;
    }

    private static BundlePanelRenderer.FlatItem quantityItem;
    private static String digits = "";

    static void clearQuantity() {
        quantityItem = null;
        digits = "";
    }

    public static boolean editingQuantity() {
        return quantityItem != null;
    }

    public static String quantityText() { return "× " + digits; }

    public static boolean handleHudKey(net.minecraft.client.input.KeyEvent event) {
        if (editingQuantity()) {
            int key = event.key();
            if (key == InputConstants.KEY_ESCAPE) HudTextInput.blur();
            else if (key == InputConstants.KEY_BACKSPACE && !digits.isEmpty())
                digits = digits.substring(0, digits.length() - 1);
            else if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
                var item = quantityItem;
                int count = digits.isEmpty() ? 0 : Integer.parseInt(digits);
                HudTextInput.blur();
                if (count > 0) QuickShulkerExtractionController.requestBatch(item.stack(), count, -1, false);
            }
            return true;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen screen)
                || HudTextInput.active() || BundlePanelRenderer.isSourcePickerOpen()
                || (event.modifiers() & (InputConstants.MOD_SHIFT | InputConstants.MOD_CONTROL
                        | InputConstants.MOD_ALT | InputConstants.MOD_SUPER)) != 0
                || !screen.getMenu().getCarried().isEmpty()
                || !BundlePanelRenderer.hasRenderablePanel()) return false;
        for (int i = 0; i < 9; i++) {
            if (!mc.options.keyHotbarSlots[i].matches(event)) continue;
            var item = getClickedItem(mc.mouseHandler.getScaledXPos(mc.getWindow()),
                    mc.mouseHandler.getScaledYPos(mc.getWindow()), screen.leftPos, screen.topPos, screen.imageHeight);
            if (item == null || item.storageView() != StorageView.SHULKERS) return false;
            QuickShulkerExtractionController.requestBatch(item.stack(), item.stack().getMaxStackSize(), i, false);
            return true;
        }
        return false;
    }

    public static boolean quantityChar(int codepoint) {
        if (!editingQuantity()) return false;
        if (codepoint >= '0' && codepoint <= '9' && digits.length() < 6) digits += (char) codepoint;
        return true;
    }

    public static boolean handlePanelClick(
            double mouseX, double mouseY, int button, int modifiers,
            int leftPos, int topPos, int imageHeight) {
        if (button != InputConstants.MOUSE_BUTTON_LEFT
                && button != InputConstants.MOUSE_BUTTON_RIGHT
                && button != InputConstants.MOUSE_BUTTON_MIDDLE) return false;

        resetDrag();
        HudTextInput.blur();
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return true;
        if (!client.player.containerMenu.getCarried().isEmpty()) {
            if (BundlePanelRenderer.isSourcePickerOpen()) {
                suppressExtractDragUntilRelease =
                        button == InputConstants.MOUSE_BUTTON_LEFT;
                BundlePanelRenderer.closeSourcePicker();
            }
            return true;
        }

        if (BundlePanelRenderer.isSourcePickerOpen()) {
            if (button == InputConstants.MOUSE_BUTTON_LEFT) {
                suppressExtractDragUntilRelease = true;
            }
            if (BundlePanelRenderer.isSourcePickerCloseHovered(
                    mouseX, mouseY, leftPos, topPos, imageHeight)
                    || button == InputConstants.MOUSE_BUTTON_MIDDLE) {
                BundlePanelRenderer.closeSourcePicker();
                BundlePanelRenderer.playButtonClick();
                return true;
            }
            if (BundlePanelRenderer.isSourcePickerPreviousHovered(
                    mouseX, mouseY, leftPos, topPos, imageHeight)) {
                BundlePanelRenderer.changeSourcePickerPage(
                        -1, leftPos, topPos, imageHeight);
                BundlePanelRenderer.playButtonClick();
                return true;
            }
            if (BundlePanelRenderer.isSourcePickerNextHovered(
                    mouseX, mouseY, leftPos, topPos, imageHeight)) {
                BundlePanelRenderer.changeSourcePickerPage(
                        1, leftPos, topPos, imageHeight);
                BundlePanelRenderer.playButtonClick();
                return true;
            }
            int sourceIndex = BundlePanelRenderer.sourcePickerRowAt(
                    mouseX, mouseY, leftPos, topPos, imageHeight);
            if (sourceIndex >= 0
                    && (button == InputConstants.MOUSE_BUTTON_LEFT
                    || button == InputConstants.MOUSE_BUTTON_RIGHT)) {
                BundlePanelRenderer.FlatItem item = BundlePanelRenderer.getSourcePickerItem();
                BundlePanelRenderer.ItemSource source =
                        BundlePanelRenderer.getSourcePickerSources().get(sourceIndex);
                boolean shift = (modifiers & InputConstants.MOD_SHIFT) != 0;
                BundlePanelRenderer.closeSourcePicker();
                return extractFromSource(item, source, !shift,
                        button == InputConstants.MOUSE_BUTTON_RIGHT);
            }
            if (BundlePanelRenderer.isSourcePickerInside(
                    mouseX, mouseY, leftPos, topPos, imageHeight)) {
                BundlePanelRenderer.closeSourcePicker();
                return true;
            }
            BundlePanelRenderer.closeSourcePicker();
            return true;
        }

        if (BundlePanelRenderer.isMaterialButtonHovered(mouseX, mouseY, leftPos, topPos, imageHeight)) {
            if (button == InputConstants.MOUSE_BUTTON_LEFT) bettershulkerhud.materials.MaterialTools.open();
            return true;
        }

        if (BundlePanelRenderer.isReturnButtonHovered(
                mouseX, mouseY, leftPos, topPos, imageHeight)) {
            if (button == InputConstants.MOUSE_BUTTON_MIDDLE
                    && client.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen) {
                bettershulkerhud.materials.MaterialTools.open();
                return true;
            }
            if (button == InputConstants.MOUSE_BUTTON_RIGHT
                    && BundlePanelRenderer.getStorageView() == StorageView.SHULKERS) {
                QuickShulkerExtractionController.requestBatch(ItemStack.EMPTY, 0, -1, true);
                return true;
            }
            if (button == InputConstants.MOUSE_BUTTON_LEFT
                    && BundlePanelRenderer.getStorageView() == StorageView.SHULKERS) {
                BundlePanelRenderer.playButtonClick();
                QuickShulkerExtractionController.requestReturnAll();
            }
            return true;
        }

        int cell = getGridCell(mouseX, mouseY, leftPos, topPos, imageHeight);
        if (cell < 0) return false;
        BundlePanelRenderer.FlatItem clicked = getClickedItem(
                mouseX, mouseY, leftPos, topPos, imageHeight);
        if (clicked == null) return true;
        if (button == InputConstants.MOUSE_BUTTON_MIDDLE && (modifiers & InputConstants.MOD_CONTROL) != 0) {
            BundlePanelRenderer.toggleFavorite(clicked.stack());
            return true;
        }
        if (button == InputConstants.MOUSE_BUTTON_MIDDLE && (modifiers & InputConstants.MOD_SHIFT) != 0
                && bettershulkerhud.materials.MaterialTools.pinGesture(clicked.stack())) return true;
        if (clicked.storageView() == StorageView.SHULKERS && button == InputConstants.MOUSE_BUTTON_LEFT
                && (modifiers & InputConstants.MOD_ALT) != 0
                && client.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen inventory) {
            HudTextInput.focus(inventory);
            quantityItem = clicked;
            suppressExtractDragUntilRelease = true;
            return true;
        }

        if (button == InputConstants.MOUSE_BUTTON_MIDDLE) {
            BundlePanelRenderer.openSourcePicker(clicked);
            return true;
        }

        boolean shift = (modifiers & 0x3) != 0; // SDL_KMOD_SHIFT
        boolean handled = extract(
                clicked, !shift, button == InputConstants.MOUSE_BUTTON_RIGHT, false);
        if (handled && button == InputConstants.MOUSE_BUTTON_LEFT) {
            lastExtractDragCell = cell;
            lastExtractDragButton = button;
        }
        return true;
    }

    public static boolean handlePanelDrag(
            double mouseX, double mouseY, int button, int modifiers,
            int leftPos, int topPos, int imageHeight) {
        if (!BundlePanelRenderer.isEffectivelyVisible()
                || button != InputConstants.MOUSE_BUTTON_LEFT
                || !isInsideGrid(mouseX, mouseY, leftPos, topPos, imageHeight)) {
            return false;
        }
        if (suppressExtractDragUntilRelease) return true;
        // Only a press on a real item starts a sweep. A drag from search, blank
        // panel space or an inventory slot must never turn into an extraction.
        if (lastExtractDragButton != button || lastExtractDragCell < 0) return false;
        if (BundlePanelRenderer.isSourcePickerOpen()) return true;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || !client.player.containerMenu.getCarried().isEmpty()) {
            return true;
        }
        int cell = getGridCell(mouseX, mouseY, leftPos, topPos, imageHeight);
        if (cell < 0) return true;
        if (cell == lastExtractDragCell && button == lastExtractDragButton) return true;

        lastExtractDragCell = cell;
        lastExtractDragButton = button;
        BundlePanelRenderer.FlatItem item = getClickedItem(
                mouseX, mouseY, leftPos, topPos, imageHeight);
        if (item != null) {
            boolean shift = (modifiers & 0x3) != 0; // SDL_KMOD_SHIFT
            extract(item, !shift, false, false);
        }
        return true;
    }

    public static void resetDrag() {
        lastExtractDragCell = -1;
        lastExtractDragButton = -1;
        suppressExtractDragUntilRelease = false;
    }

    private static boolean extract(
            BundlePanelRenderer.FlatItem item, boolean oneItem,
            boolean toCursor, boolean silentIfMissing) {
        if (item == null || item.sources().isEmpty()) return false;
        if (!oneItem && !toCursor && !silentIfMissing && item.storageView() == StorageView.SHULKERS
                && item.sources().size() > 1 && Minecraft.getInstance().gui.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen
                && !QuickShulkerExtractionController.shouldPreserveHudOrderOnScreenTransition()) {
            int available = item.sources().stream()
                    .filter(s -> !QuickShulkerExtractionController.isProtectedBox(s.containerStack()))
                    .mapToInt(s -> s.stack().getCount()).sum();
            QuickShulkerExtractionController.requestBatch(item.stack(),
                    Math.min(available, item.stack().getMaxStackSize()), -1, false,
                    bettershulkerhud.core.SourcePolicy.Role.STACK);
            return true;
        }
        return extractFromSource(item, item.sources().getFirst(),
                oneItem, toCursor, silentIfMissing, false);
    }

    private static boolean extractFromSource(
            BundlePanelRenderer.FlatItem item,
            BundlePanelRenderer.ItemSource source,
            boolean oneItem, boolean toCursor) {
        return extractFromSource(item, source, oneItem, toCursor, false, true);
    }

    private static boolean extractFromSource(
            BundlePanelRenderer.FlatItem item,
            BundlePanelRenderer.ItemSource source,
            boolean oneItem, boolean toCursor, boolean silentIfMissing, boolean exactSource) {
        if (item == null || source == null) return false;
        BundlePanelRenderer.FlatItem selectedSource = exactSource
                ? BundlePanelRenderer.FlatItem.fromPicker(source)
                : new BundlePanelRenderer.FlatItem(source.stack().copy(), List.of(source));
        return switch (item.storageView()) {
            case SHULKERS -> {
                if (toCursor) {
                    QuickShulkerExtractionController.requestToCursor(selectedSource);
                } else if (silentIfMissing) {
                    QuickShulkerExtractionController.requestFromItemScroller(
                            selectedSource, !oneItem);
                } else {
                    QuickShulkerExtractionController.request(selectedSource, oneItem);
                }
                yield true;
            }
            case ENDER_CHEST -> {
                boolean sent = toCursor
                        ? StorageClientNetwork.extractEnderToCursor(
                                source.shulkerSlot(), source.stack())
                        : StorageClientNetwork.extractEnder(
                                source.shulkerSlot(), oneItem, source.stack());
                if (!sent && !silentIfMissing) StorageClientNetwork.showServerRequired();
                yield true;
            }
            case BUNDLES -> {
                boolean sent = toCursor
                        ? StorageClientNetwork.extractBundleToCursor(
                                source.inventorySlot(), source.shulkerSlot(), source.stack())
                        : StorageClientNetwork.extractBundle(
                                source.inventorySlot(), source.shulkerSlot(),
                                oneItem, source.stack());
                if (!sent && !silentIfMissing) StorageClientNetwork.showServerRequired();
                yield true;
            }
        };
    }

    public static boolean handleStoreCarried(AbstractContainerScreen<?> screen) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || screen.getMenu().getCarried().isEmpty()) return false;
        return switch (BundlePanelRenderer.getStorageView()) {
            case SHULKERS -> {
                QuickShulkerExtractionController.requestStoreCarried(screen);
                yield true;
            }
            case ENDER_CHEST -> {
                if (!StorageClientNetwork.insertEnderCarried(
                        screen.getMenu().getCarried())) {
                    StorageClientNetwork.showServerRequired();
                }
                yield true;
            }
            case BUNDLES -> {
                int target = findBundleInsertionTarget(screen.getMenu().getCarried());
                if (target >= 0) {
                    if (!StorageClientNetwork.insertBundleCarried(
                            target, screen.getMenu().getCarried())) {
                        StorageClientNetwork.showServerRequired();
                    }
                }
                yield true;
            }
        };
    }

    private static int findBundleInsertionTarget(ItemStack carried) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || carried.isEmpty()
                || !BundleContents.canItemBeInBundle(carried)) return -1;
        Inventory inventory = client.player.getInventory();
        for (int slot = 0; slot < 36; slot++) {
            ItemStack bundle = inventory.getItem(slot);
            if (!(bundle.getItem() instanceof BundleItem)) continue;
            BundleContents.Mutable mutable = bundle.getOrDefault(
                    DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY).asMutable();
            if (mutable.tryInsert(carried.copy()) > 0) return slot;
        }
        return -1;
    }

    public static boolean handleScroll(
            double mouseX, double mouseY, double scrollDelta,
            int leftPos, int topPos, int imageHeight) {
        if (scrollDelta == 0.0
                || !BundlePanelRenderer.isMouseOverScrollBar(
                mouseX, mouseY, leftPos, topPos, imageHeight)) return false;
        if (BundlePanelRenderer.isSourcePickerOpen()) {
            BundlePanelRenderer.changeSourcePickerPage(
                    scrollDelta > 0 ? -1 : 1, leftPos, topPos, imageHeight);
            return true;
        }
        BundlePanelRenderer.scrollBy(scrollDelta > 0 ? -1 : 1);
        return true;
    }

    public static boolean handleItemScrollerWheel(
            double mouseX, double mouseY, boolean moveStack,
            int leftPos, int topPos, int imageHeight) {
        if (!BundlePanelRenderer.isEffectivelyVisible()
                || !isInsideGrid(mouseX, mouseY, leftPos, topPos, imageHeight)) return false;
        if (BundlePanelRenderer.isSourcePickerOpen()) return true;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || !client.player.containerMenu.getCarried().isEmpty()) {
            return true;
        }
        BundlePanelRenderer.FlatItem hovered = getClickedItem(
                mouseX, mouseY, leftPos, topPos, imageHeight);
        if (hovered == null) return false;
        extract(hovered, !moveStack, false, true);
        return true;
    }

    public static boolean handleTakeToOffhand(
            double mouseX, double mouseY,
            int leftPos, int topPos, int imageHeight) {
        if (HudTextInput.active() || !BundlePanelRenderer.hasRenderablePanel()) return false;
        if (BundlePanelRenderer.isSourcePickerOpen()) return true;
        if (!BundlePanelRenderer.isEffectivelyVisible()) return false;
        BundlePanelRenderer.FlatItem hovered = getClickedItem(
                mouseX, mouseY, leftPos, topPos, imageHeight);
        if (hovered == null) return false;
        if (hovered.storageView() != StorageView.SHULKERS) return true;
        QuickShulkerExtractionController.requestToOffhand(hovered);
        return true;
    }

    private static boolean isInsideGrid(
            double mouseX, double mouseY,
            int leftPos, int topPos, int imageHeight) {
        if (BundlePanelRenderer.isSourcePickerInside(
                mouseX, mouseY, leftPos, topPos, imageHeight)) return true;
        if (!BundlePanelRenderer.hasRenderablePanel()) return false;
        int panelX = BundlePanelRenderer.panelX(leftPos);
        int gx = gridX(leftPos);
        if (mouseX < gx || mouseX > panelX
                + BundlePanelRenderer.panelWidth(leftPos) - BundlePanelRenderer.PADDING) {
            return false;
        }
        int gridTop = gridY(topPos, imageHeight);
        int rows = BundlePanelRenderer.visibleRowCount(topPos, imageHeight);
        int gridHeight = rows * BundlePanelRenderer.SLOT_SIZE
                + (rows - 1) * BundlePanelRenderer.SLOT_SPACING;
        return mouseY >= gridTop && mouseY <= gridTop + gridHeight;
    }

    public static boolean isInsidePanel(
            double mouseX, double mouseY,
            int leftPos, int topPos, int imageHeight) {
        return BundlePanelRenderer.isMaterialButtonHovered(mouseX, mouseY, leftPos, topPos, imageHeight)
                || BundlePanelRenderer.isReturnButtonHovered(
                mouseX, mouseY, leftPos, topPos, imageHeight)
                || isInsideGrid(mouseX, mouseY, leftPos, topPos, imageHeight);
    }
}
