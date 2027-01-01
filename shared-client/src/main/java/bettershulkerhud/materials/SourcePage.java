package bettershulkerhud.materials;

import bettershulkerhud.compat.QuickShulkerExtractionController;
import bettershulkerhud.core.SourcePolicy.Mode;
import bettershulkerhud.core.SourcePolicy.Role;
import bettershulkerhud.gui.BundlePanelRenderer;

import static bettershulkerhud.materials.MaterialTools.*;
import static bettershulkerhud.materials.MaterialsScreen.*;
import static bettershulkerhud.materials.WatchPage.enumName;
import static bettershulkerhud.materials.WatchPage.next;

final class SourcePage {
    private SourcePage() {}

    static void list(MaterialsScreen s) {
        s.tabs(3);
        var p = profile().sources;
        int col = s.w / 2;
        s.button(0, 21, col - 1, t("default_mode", enumName(p.general)), () -> {
            p.general = next(p.general);
            if (p.general == Mode.INHERIT) p.general = Mode.ORIGINAL;
            s.saveAndRefresh();
        });
        s.button(col, 21, col, t("group", p.label()), () -> s.go(page -> select(page, 0)));
        for (Role role : Role.values()) {
            int x = role.ordinal() % 2 * col;
            int y = 43 + role.ordinal() / 2 * 20;
            Mode mode = p.overrides.getOrDefault(role, Mode.INHERIT);
            s.button(x, y, col - 1, enumName(role) + " · " + enumName(mode), () -> {
                p.overrides.put(role, next(mode));
                s.saveAndRefresh();
            });
        }
        if (s.foot >= 168) s.label(0, 144, s.w, t("policy_hint"), MUTED);
        s.button(0, s.foot, col - 1, t("reset"), () -> {
            profile().sources = new MaterialSources.Settings();
            s.saveAndRefresh();
        });
        s.button(col, s.foot, col, t("done"), s::exit);
    }

    private static void select(MaterialsScreen s, int index) {
        s.header(t("group", profile().sources.label()), () -> s.go(SourcePage::list));
        s.label(0, 20, s.w, t("group_hint"), GOLD);
        s.label(0, 38, s.w, t("strict_hint"), MUTED);
        var boxes = BundlePanelRenderer.getAllShulkers();
        int size = s.rows(59);
        int page = Math.min(index, Math.max(0, boxes.size() - 1) / size);
        for (int i = page * size; i < Math.min(boxes.size(), (page + 1) * size); i++) {
            var box = boxes.get(i);
            int y = 59 + 20 * (i % size);
            var stack = box.shulkerStack();
            boolean blocked = QuickShulkerExtractionController.isProtectedBox(stack);
            s.icon(0, y, stack, () -> stack.getHoverName().getString());
            s.button(20, y, s.w - 20, t("slot", box.inventorySlot() + 1, stack.getHoverName())
                    + (blocked ? " · " + t("locked") : ""), () -> {
                profile().sources.set(stack);
                save();
                s.go(SourcePage::list);
            }).active = !blocked;
        }
        s.button(0, s.foot, s.w - 104, t("unset"), () -> {
            profile().sources.color = null;
            profile().sources.name = null;
            save();
            s.go(SourcePage::list);
        });
        s.pager(page, Math.ceilDiv(boxes.size(), size), pg -> s.go(view -> select(view, pg)));
    }
}
