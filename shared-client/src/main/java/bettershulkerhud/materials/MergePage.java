package bettershulkerhud.materials;

import bettershulkerhud.compat.MergePlanner;
import bettershulkerhud.compat.MergeSession;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import bettershulkerhud.gui.BundlePanelRenderer;

import java.util.HashSet;
import java.util.Set;

import static bettershulkerhud.materials.MaterialTools.*;
import static bettershulkerhud.materials.MaterialsScreen.*;
import static bettershulkerhud.materials.WatchPage.on;

/** Session-local options reset to conservative values each time this tab is opened. */
final class MergePage implements Page {
    private final Set<Integer> excluded = new HashSet<>();
    private boolean colors, mixed, named;
    private int start;

    @Override public void build(MaterialsScreen s) {
        s.tabs(4);
        int w = s.w, col = w / 3;
        s.button(0, 21, col - 1, t("mixed", on(mixed)), () -> { mixed = !mixed; reset(s); });
        s.button(col, 21, col - 1, t("colors", on(colors)), () -> { colors = !colors; reset(s); });
        s.button(col * 2, 21, col, t("named", on(named)), () -> { named = !named; reset(s); });
        s.label(0, 41, w, t("merge_hint"), MUTED);
        var choices = MergePlanner.list(options(), excluded);
        int rows = s.rows(61);
        int page = Math.min(start, Math.max(0, choices.size() - 1)) / rows;
        start = page * rows;
        if (choices.isEmpty()) {
            s.label(0, 63, w, t("no_merge"), GOLD);
            s.label(0, 85, w, t("skip"), MUTED);
            s.label(0, 107, w, t("mixed_hint"), MUTED);
        }
        for (int i = start; i < Math.min(choices.size(), start + rows); i++) {
            var c = choices.get(i);
            int y = 61 + (i - start) * 20;
            s.icon(0, y, c.material(), () -> c.material().getHoverName().getString());
            s.icon(19, y, c.sample(), () -> c.sample().getHoverName().getString());
            s.label(38, y, w - 205, c.material().getHoverName().getString(), TEXT);
            s.label(w - 165, y, 106, t("gain", c.plan().freedBoxes(), c.plan().freedSlots()), OK);
            s.button(w - 56, y, 56, t("review"), () -> s.go(new Review(c)));
        }
        s.button(0, s.foot, w - 104, t("boxes_select", excluded.size()), () -> s.go(screen -> boxes(screen, 0)));
        s.pager(page, Math.ceilDiv(choices.size(), rows), pg -> { start = pg * rows; s.refresh(); });
    }

    private MergePlanner.Options options() { return new MergePlanner.Options(mixed, colors, named); }

    private void reset(MaterialsScreen s) { start = 0; s.refresh(); }

    private void boxes(MaterialsScreen s, int index) {
        s.header(t("boxes_select", excluded.size()), () -> s.go(this));
        s.label(0, 20, s.w, t("skip"), MUTED);
        var entries = BundlePanelRenderer.getAllShulkers();
        int size = s.rows(41);
        int page = Math.min(index, Math.max(0, entries.size() - 1) / size);
        for (int i = page * size; i < Math.min(entries.size(), (page + 1) * size); i++) {
            var box = entries.get(i);
            int slot = box.inventorySlot();
            int y = 41 + 20 * (i % size);
            var stack = box.shulkerStack();
            boolean safe = MergePlanner.eligibleBox(slot, stack, options());
            s.icon(0, y, stack, () -> stack.getHoverName().getString());
            s.label(20, y, s.w - 104, t("slot", slot + 1, stack.getHoverName()), TEXT);
            s.button(s.w - 82, y, 82, t(!safe ? "skipped" : excluded.contains(slot) ? "excluded" : "included"), () -> {
                if (!excluded.add(slot)) excluded.remove(slot);
                s.refresh();
            }).active = safe;
        }
        s.button(0, s.foot, s.w - 104, t("reset"), () -> { excluded.clear(); reset(s); });
        s.pager(page, Math.ceilDiv(entries.size(), size), pg -> s.go(screen -> boxes(screen, pg)));
    }

    private final class Review implements Page {
        private final MergePlanner.Choice choice;
        private int page;
        Review(MergePlanner.Choice choice) { this.choice = choice; }

        @Override public void build(MaterialsScreen s) {
            var plan = choice.plan();
            s.header(t("merge_review", choice.material().getHoverName()), () -> s.go(MergePage.this));
            s.label(0, 20, s.w, t("benefit", plan.items(), plan.moves().size(), plan.freedBoxes(), plan.freedSlots()), OK);
            s.label(0, 38, s.w, t(plan.capped() ? "capped" : "merge_safety"), GOLD);
            String reason = s.parent instanceof InventoryScreen ? MergeSession.blockReason(choice) : "inventory_only";
            s.label(0, 56, s.w, t(reason.isEmpty() ? "merge_confirm" : reason), reason.isEmpty() ? TEXT : BAD);
            s.button(0, s.foot, s.w - 105, t("execute_merge"), () -> {
                String blocked = MergeSession.blockReason(choice);
                if (!blocked.isEmpty()) { s.warn(t(blocked)); return; }
                s.exit();
                MergeSession.start(choice);
            }).active = reason.isEmpty();
            int rows = s.rows(77);
            page = Math.min(page, (plan.moves().size() - 1) / rows);
            for (int i = page * rows; i < Math.min(plan.moves().size(), (page + 1) * rows); i++) {
                var step = plan.moves().get(i);
                int y = 77 + 20 * (i % rows);
                var from = choice.boxes().get(step.from());
                var to = choice.boxes().get(step.to());
                s.icon(0, y, from, () -> from.getHoverName().getString());
                s.icon(20, y, to, () -> to.getHoverName().getString());
                s.label(41, y, s.w - 42, t("move", step.from() + 1, step.source() + 1,
                        step.to() + 1, step.target() + 1, step.amount()), TEXT);
            }
            s.pager(page, Math.ceilDiv(plan.moves().size(), rows), n -> { page = n; s.refresh(); });
        }
    }
}
