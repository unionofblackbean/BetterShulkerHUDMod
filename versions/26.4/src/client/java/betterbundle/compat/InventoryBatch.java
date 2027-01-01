package bettershulkerhud.compat;

import bettershulkerhud.util.ShulkerContentsHelper;
import bettershulkerhud.core.SourcePolicy.Role;
import bettershulkerhud.materials.MaterialSources;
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
    boolean project, cancelled;
    int waitingSlot = -1, waitTicks;
    Move lastMove;
    ItemStack waitingFor;
    private final ItemStack[] projected = new ItemStack[36];
    private final InventoryItemRules clearance;
    private final ItemStack[] slots = new ItemStack[36];
    private final ItemStack[] boxes = new ItemStack[36];
    private final List<List<ItemStack>> contents = new java.util.ArrayList<>();

    InventoryBatch(Inventory inventory) {
        clearance = InventoryItemRules.clearance(inventory);
        for (int i = 0; i < 36; i++) {
            slots[i] = inventory.getItem(i).copy();
            boxes[i] = slots[i];
            projected[i] = slots[i];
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
        plan(wanted, count, target, automatic, automatic ? Role.TOP_UP : Role.QUANTITY);
    }

    void plan(ItemStack wanted, int count, int target, boolean automatic, Role role) {
        if (wanted.isEmpty() || count <= 0 || ShulkerContentsHelper.isShulker(wanted)) return;
        if (target >= 0 && ShulkerContentsHelper.isShulker(slots[target])) return;
        for (var cell : MaterialSources.ranked(wanted, role, b -> boxes[b], contents::get, b -> true)) {
            if (count <= 0) return;
            int b = cell.box();
            int i = cell.slot();
            ItemStack source = contents.get(b).get(i);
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
                Move move = new Move(b, i, project ? projected[b] : boxes[b], source.copy(), n, dest, before.copy());
                if (project) {
                    projected[b] = ProjectBatch.after(move, projected[b]);
                    if (projected[b].isEmpty()) return;
                }
                moves.add(move);
                slots[dest] = source.copyWithCount(n + (swap ? 0 : before.getCount()));
                source.shrink(n);
                count -= n;
                total += n;
                if (swap) return;
            }
        }
    }

    private int destination(ItemStack item) {
        int empty = -1;
        for (int i = project ? 9 : 0; i < slots.length; i++) {
            ItemStack slot = slots[i];
            if (slot.isEmpty()) {
                if (empty < 0) empty = i;
            } else if (ItemStack.isSameItemSameComponents(slot, item)
                    && slot.getCount() < slot.getMaxStackSize()) return i;
        }
        return empty;
    }
}
