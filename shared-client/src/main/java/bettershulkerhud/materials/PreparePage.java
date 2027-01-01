package bettershulkerhud.materials;

import bettershulkerhud.compat.ProjectBatch;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

import static bettershulkerhud.materials.MaterialTools.*;
import static bettershulkerhud.materials.MaterialsScreen.*;

final class PreparePage implements Page {
    private final Project project;
    private final Page parent;
    private int modules;
    private int page;

    PreparePage(Project project, Page parent) {
        this.project = project;
        this.parent = parent;
        modules = project.modules;
    }

    @Override public void build(MaterialsScreen s) {
        s.header(t("prepare", project.name), () -> s.go(parent));
        var snapshot = StockIndex.snapshot();
        int w = s.w;
        var plan = new ProjectBatch(project.lines.stream().filter(l -> l.exact && !l.stack().isEmpty())
                .map(l -> new ProjectBatch.Need(l.stack(), project.row(l, snapshot, modules).goal())).toList(),
                Minecraft.getInstance().player.getInventory());
        int skipped = (int) project.lines.stream().filter(l -> !l.exact || l.stack().isEmpty()).count();
        s.button(0, 20, 22, "-", () -> { modules--; page = 0; s.refresh(); }).active = modules > 1;
        s.label(26, 20, w - 136, t("module_plan", modules, project.modules, project.margin), TEXT);
        s.button(w - 108, 20, 22, "+", () -> { modules++; page = 0; s.refresh(); }).active = modules < project.modules;
        s.button(w - 84, 20, 40, "1", () -> { modules = 1; page = 0; s.refresh(); });
        s.button(w - 42, 20, 42, t("all"), () -> { modules = project.modules; page = 0; s.refresh(); });
        boolean partial = plan.partial() || skipped > 0;
        s.label(0, 39, w, t("prepare_summary", plan.total(), plan.steps(), skipped), partial ? GOLD : OK);
        String reason = s.parent instanceof InventoryScreen ? plan.blocked() : "inventory_only";
        s.label(0, 57, w, reason.isEmpty() ? t("prepare_hint") : t(reason), reason.isEmpty() ? MUTED : BAD);
        int rows = s.rows(78);
        var lines = plan.lines();
        page = Math.min(page, Math.max(0, lines.size() - 1) / rows);
        for (int i = page * rows; i < Math.min(lines.size(), (page + 1) * rows); i++) {
            var row = lines.get(i);
            int y = 78 + 20 * (i % rows);
            s.icon(0, y, row.item(), () -> row.item().getHoverName().getString());
            s.label(20, y, w - 151, row.item().getHoverName().getString(), TEXT);
            s.label(w - 128, y, 128, row.safe() ? t("prepare_line", row.need(), row.take()) : t("skipped"),
                    row.take() == row.need() ? OK : GOLD);
        }
        s.button(0, s.foot, w - 104, t(partial ? "partial_take" : "take_plan"), () -> {
            String blocked = plan.blocked();
            if (!blocked.isEmpty()) { s.warn(t(blocked)); return; }
            s.exit();
            plan.execute();
        }).active = reason.isEmpty();
        s.pager(page, Math.ceilDiv(lines.size(), rows), n -> { page = n; s.refresh(); });
    }
}
