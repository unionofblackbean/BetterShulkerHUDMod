package bettershulkerhud.compat;

import bettershulkerhud.util.ShulkerContentsHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayDeque;
import java.util.List;

/** A bounded list of transfers; never replaces a missing source with a different box. */
final class InventoryBatch {
    record Move(int box, int cell, ItemStack container, ItemStack item, int amount,
                int destination, ItemStack before) {}
    final ArrayDeque<Move> moves = new ArrayDeque<>();
    int total, completed;
    boolean blockedByRules;
    private final InventoryItemRules clearance;
    private final ItemStack[] slots = new ItemStack[36];
    private final ItemStack[] boxes = new ItemStack[36];
    private final List<List<ItemStack>> contents = new java.util.ArrayList<>();

    InventoryBatch(Inventory inventory) {
        clearance = InventoryItemRules.clearance(inventory);
        for (int i = 0; i < 36; i++) {
            slots[i] = inventory.getItem(i).copy();
            boxes[i] = slots[i];
            contents.add(ShulkerContentsHelper.isShulker(slots[i])
                    ? ShulkerContentsHelper.getStacks(slots[i]).stream().map(ItemStack::copy).toList()
                    : List.of());
        }
    }

    void topUp() {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = slots[i];
            if (!stack.isEmpty() && stack.isStackable() && stack.getCount() < stack.getMaxStackSize())
                plan(stack, stack.getMaxStackSize() - stack.getCount(), i, true);
        }
    }

    void plan(ItemStack wanted, int count, int target, boolean automatic) {
        if (wanted.isEmpty() || count <= 0 || ShulkerContentsHelper.isShulker(wanted)) return;
        if (target >= 0 && ShulkerContentsHelper.isShulker(slots[target])) return;
        for (int b = 0; b < 36 && count > 0; b++) {
            if (contents.get(b).isEmpty() || QuickShulkerExtractionController.isProtectedBox(boxes[b])) continue;
            var cells = contents.get(b);
            for (int i = 0; i < cells.size() && count > 0; i++) {
                ItemStack source = cells.get(i);
                if (!ItemStack.isSameItemSameComponents(source, wanted)) continue;
                while (!source.isEmpty() && count > 0) {
                    int dest = target >= 0 ? target : destination(source);
                    if (dest < 0) return;
                    ItemStack before = slots[dest];
                    boolean swap = !before.isEmpty() && !ItemStack.isSameItemSameComponents(before, source);
                    if (swap && (automatic || source.getCount() > count)) return;
                    if (swap && !clearance.allows(before)) {
                        blockedByRules = true;
                        return;
                    }
                    int capacity = source.getMaxStackSize() - (swap ? 0 : before.getCount());
                    int n = Math.min(count, Math.min(capacity, source.getCount()));
                    if (n <= 0 || moves.size() >= 256) return;
                    moves.add(new Move(b, i, boxes[b], source.copy(), n, dest, before.copy()));
                    slots[dest] = source.copyWithCount(n + (swap ? 0 : before.getCount()));
                    source.shrink(n);
                    count -= n;
                    total += n;
                    if (swap) return;
                }
            }
        }
    }

    private int destination(ItemStack item) {
        int empty = -1;
        for (int i = 0; i < slots.length; i++) {
            ItemStack slot = slots[i];
            if (slot.isEmpty()) {
                if (empty < 0) empty = i;
            } else if (ItemStack.isSameItemSameComponents(slot, item)
                    && slot.getCount() < slot.getMaxStackSize()) return i;
        }
        return empty;
    }
}
