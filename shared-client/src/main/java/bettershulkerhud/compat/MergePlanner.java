package bettershulkerhud.compat;

import bettershulkerhud.core.Consolidation;
import bettershulkerhud.gui.BundlePanelRenderer;
import bettershulkerhud.util.ShulkerContentsHelper;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

import java.util.*;

/** Read-only plan. Every input (including excluded slots) is frozen at preview time. */
public final class MergePlanner {
    private MergePlanner() {}
    public record Options(boolean mixed, boolean colors, boolean named) {}
    public record Choice(ItemStack material, ItemStack sample, Map<Integer, ItemStack> boxes,
                         Consolidation.Plan plan, Options options) {}

    private record Group(ItemStack item, Object color, Object name) {
        @Override public boolean equals(Object obj) {
            return obj instanceof Group other && color == other.color && Objects.equals(name, other.name)
                    && ItemStack.isSameItemSameComponents(item, other.item);
        }
        @Override public int hashCode() { return Objects.hash(ItemStack.hashItemAndComponents(item), color, name); }
    }

    private static final class Candidate {
        final ItemStack sample;
        final Map<Integer, ItemStack> boxes = new LinkedHashMap<>();
        final List<Consolidation.Box> counts = new ArrayList<>();
        Candidate(ItemStack box) { sample = box.copy(); }
    }

    public static boolean eligibleBox(int index, ItemStack box, Options options) {
        return ShulkerContentsHelper.isShulker(box) && box.getCount() == 1
                && !QuickShulkerExtractionController.isProtectedBox(box)
                && !QuickShulkerExtractionController.reservedForReturn(index, box)
                && !box.has(DataComponents.CUSTOM_DATA)
                && (options.named || !box.has(DataComponents.CUSTOM_NAME));
    }

    public static List<Choice> list(Options options, Set<Integer> excluded) {
        var rules = InventoryItemRules.organize();
        var groups = new LinkedHashMap<Group, Candidate>();
        for (var entry : BundlePanelRenderer.getAllShulkers()) {
            int slot = entry.inventorySlot();
            var box = entry.shulkerStack();
            if (excluded.contains(slot) || !eligibleBox(slot, box, options)) continue;
            var kinds = new LinkedHashSet<Group>();
            for (var stack : entry.contents()) {
                if (stack.isEmpty()) continue;
                if (!stack.isStackable() || stack.getMaxStackSize() > 99 || stack.getCount() > stack.getMaxStackSize()
                        || stack.has(DataComponents.CUSTOM_NAME) || stack.has(DataComponents.CUSTOM_DATA)
                        || stack.has(DataComponents.BUNDLE_CONTENTS) || !rules.allows(stack)) continue;
                kinds.add(new Group(stack.copyWithCount(1), options.colors ? null : box.getItem(),
                        box.get(DataComponents.CUSTOM_NAME)));
            }
            for (var key : kinds) {
                var cells = new ArrayList<Integer>(27);
                boolean mixed = false;
                for (var stack : entry.contents()) {
                    if (stack.isEmpty()) cells.add(0);
                    else if (ItemStack.isSameItemSameComponents(stack, key.item)) cells.add(stack.getCount());
                    else { mixed = true; cells.add(-1); }
                }
                if (cells.size() != 27 || mixed && !options.mixed) continue;
                var candidate = groups.computeIfAbsent(key, ignored -> new Candidate(box));
                candidate.boxes.put(slot, box.copy());
                candidate.counts.add(new Consolidation.Box(slot, cells, !mixed));
            }
        }
        var result = new ArrayList<Choice>();
        groups.forEach((key, candidate) -> {
            if (candidate.boxes.size() < 2) return;
            var plan = Consolidation.plan(candidate.counts, key.item.getMaxStackSize());
            if (!plan.moves().isEmpty())
                result.add(new Choice(key.item, candidate.sample, Map.copyOf(candidate.boxes), plan, options));
        });
        result.sort(Comparator.comparingInt((Choice c) -> c.plan.freedBoxes()).reversed()
                .thenComparing(Comparator.comparingInt((Choice c) -> c.plan.freedSlots()).reversed()));
        return List.copyOf(result);
    }
}
