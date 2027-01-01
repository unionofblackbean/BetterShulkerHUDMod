package bettershulkerhud.materials;

import bettershulkerhud.core.MaterialMath;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static bettershulkerhud.materials.MaterialTools.*;
import static bettershulkerhud.materials.MaterialsScreen.*;

final class ProjectPage implements MaterialsScreen.Page {
    private static int listStart;
    private final Project project;
    private int start;
    private boolean shortage;
    private boolean sorted;

    ProjectPage(Project project) { this.project = project; }

    static void list(MaterialsScreen s) {
        var projects = profile().projects;
        s.tabs(2);
        int w = s.w, startY = 44;
        boolean space = projects.size() < Project.MAX_PROJECTS;
        s.button(0, 21, w / 3 - 1, t("new"), () -> {
            Project project = new Project();
            s.go(new Settings(new ProjectPage(project), true));
        }).active = space;
        s.button(w / 3, 21, w / 3 - 1, t("import"), () -> {
            try {
                var project = Project.parse(Minecraft.getInstance().keyboardHandler.getClipboard());
                s.go(new Preview(project, null));
            } catch (RuntimeException | StackOverflowError error) {
                s.warn(t("import_failed"));
            }
        }).active = space;
        s.button(2 * w / 3, 21, w / 3, t("schematic"),
                () -> s.go(new SchematicImport(null, ProjectPage::list))).active = space && SchematicImport.installed();
        int rows = s.rows(startY);
        int page = Math.min(listStart, Math.max(0, projects.size() - 1)) / rows;
        listStart = page * rows;
        if (projects.isEmpty()) {
            s.label(0, 49, w, t("projects_hint"), GOLD);
            s.label(0, 71, w, t("import_hint"), MUTED);
            s.label(0, 93, w, t("quantity_hint"), MUTED);
        }
        for (int i = listStart; i < Math.min(projects.size(), listStart + rows); i++) {
            Project p = projects.get(i);
            int y = startY + 20 * (i - listStart);
            s.button(0, y, w - 138, p.name + " ×" + p.modules, () -> s.go(new ProjectPage(p)));
            s.label(w - 134, y, 70, t("lines", p.lines.size()), MUTED);
            s.button(w - 64, y, 64, t("edit"), () -> s.go(new Settings(new ProjectPage(p), false)));
        }
        s.label(0, s.foot, w - 104, t("project_count", projects.size(), Project.MAX_PROJECTS), MUTED);
        s.pager(page, Math.ceilDiv(projects.size(), rows), n -> { listStart = n * rows; s.refresh(); });
    }

    @Override public void build(MaterialsScreen s) {
        int w = s.w, col = w / 4, first = 75;
        StockIndex stock = StockIndex.snapshot();
        var rows = project.rows(stock, shortage, sorted);
        s.header(project.name + " ×" + project.modules + "  +" + project.margin + "%", () -> s.go(ProjectPage::list));
        s.button(0, 19, col - 1, t("add_line"), () -> s.go(new Search(this)));
        s.button(col, 19, col - 1, t(shortage ? "show_all" : "missing"), () -> {
            shortage = !shortage; start = 0; s.refresh();
        });
        s.button(2 * col, 19, col - 1, t(sorted ? "original" : "sort_missing"), () -> {
            sorted = !sorted; start = 0; s.refresh();
        });
        s.button(3 * col, 19, col, t("actions"), () -> s.go(this::actions));
        s.label(0, 38, w, t("progress", project.capacity(stock), project.modules,
                project.rows(stock, true, false).size()), GOLD);
        int tail = w >= 375 ? 250 : 198;
        int cell = (tail - 42) / 3;
        s.label(1, 55, w - tail, t("item"), MUTED);
        s.label(w - tail, 55, cell, t("required"), MUTED);
        s.label(w - tail + cell, 55, cell, t("available"), MUTED);
        s.label(w - tail + 2 * cell, 55, cell, t("short"), MUTED);
        int size = s.rows(first);
        int page = Math.min(start, Math.max(0, rows.size() - 1)) / size;
        start = page * size;
        if (rows.isEmpty()) s.label(0, first, w, t(shortage ? "enough" : "empty"), TEXT);
        for (int i = start; i < Math.min(rows.size(), start + size); i++) {
            Project.Row r = rows.get(i);
            var line = r.line();
            int y = first + 20 * (i - start);
            s.icon(0, y, line.stack(), () -> WatchPage.breakdown(line) + "\n" + t("per", line.units,
                    r.complete(project.margin)) + " · " + t(line.exact ? "exact" : "type"));
            s.label(19, y, w - tail - 21, line.name(), TEXT);
            s.label(w - tail, y, cell - 2, Long.toString(r.goal()), TEXT);
            s.label(w - tail + cell, y, cell - 2, Integer.toString(r.loose() + r.boxes()), TEXT);
            s.label(w - tail + 2 * cell, y, cell - 2, Long.toString(r.missing()), r.missing() > 0 ? BAD : OK);
            s.button(w - 42, y, 42, t("edit"), () -> s.go(new EditLine(this, line, line.stack())));
        }
        s.button(0, s.foot, (w - 104) / 2 - 1, t("refresh"), s::refresh);
        s.button((w - 104) / 2, s.foot, (w - 104) / 2, t("pin_missing"), () -> {
            int added = 0;
            for (var r : project.rows(StockIndex.snapshot(), true, true)) {
                var line = r.line();
                if (find(line.stack()) == null && add(line.stack())) {
                    profile().pins.getLast().exact = line.exact;
                    added++;
                }
            }
            if (added > 0) save();
            s.warn(t("pins_added", added));
        });
        s.pager(page, Math.ceilDiv(rows.size(), size), n -> { start = n * size; s.refresh(); });
    }

    private void actions(MaterialsScreen s) {
        int w = s.w;
        s.header(project.name, () -> s.go(this));
        s.button(0, 21, w / 2 - 1, t("parameters"), () -> s.go(new Settings(this, false)));
        s.button(w / 2, 21, w / 2, t("copy_missing"), () -> copy(s, false));
        s.button(0, 42, w / 2 - 1, t("export"), () -> copy(s, true));
        s.button(w / 2, 42, w / 2, t("delete"), () -> s.go(this::delete));
        s.button(0, 63, w / 2 - 1, t("reimport"),
                () -> s.go(new SchematicImport(project, this))).active = SchematicImport.installed();
        s.button(w / 2, 63, w / 2, t("take_preview"), () -> s.go(new PreparePage(project, this)));
        s.label(0, 109, w, t("export_hint"), MUTED);
        if (!project.source.isBlank())
            s.label(0, 127, w, project.source + " · " + new java.util.Date(project.imported), MUTED);
    }

    private void copy(MaterialsScreen s, boolean json) {
        try {
            String data = json ? project.exportJson() : project.copyShortage(StockIndex.snapshot());
            if (data.isBlank() || project.lines.isEmpty()) { s.warn(t("empty_copy")); return; }
            Minecraft.getInstance().keyboardHandler.setClipboard(data);
            s.warn(t("copied"));
        } catch (RuntimeException error) { s.warn(t("copy_failed")); }
    }

    private void delete(MaterialsScreen s) {
        s.header(t("delete"), () -> s.go(this));
        s.label(0, 28, s.w, t("confirm_delete", project.name), BAD);
        s.button(0, 53, s.w, t("delete"), () -> {
            profile().projects.remove(project);
            save();
            s.go(ProjectPage::list);
        });
    }

    static final class Preview implements Page {
        final Project data;
        final Project replace;
        int page;
        Preview(Project data, Project replace) { this.data = data; this.replace = replace; }

        @Override public void build(MaterialsScreen s) {
            int w = s.w;
            s.header(t("preview", data.name), () -> s.go(ProjectPage::list));
            s.label(0, 20, w, t("import_stats", data.lines.size(), data.modules, data.margin), GOLD);
            s.label(0, 38, w, replace == null ? t("new_only") : t("replace", replace.name), replace == null ? OK : BAD);
            int size = s.rows(59);
            page = Math.min(page, (data.lines.size() - 1) / size);
            for (int i = page * size; i < Math.min(data.lines.size(), (page + 1) * size); i++) {
                var entry = data.lines.get(i);
                int y = 59 + 20 * (i % size);
                s.icon(0, y, entry.stack(), () -> entry.name() + " · " + entry.id);
                s.label(20, y, w - 102, entry.name(), TEXT);
                s.label(w - 80, y, 80, "×" + entry.units, TEXT);
            }
            s.button(0, s.foot, w - 105, t("confirm_import"), () -> {
                var projects = profile().projects;
                if (replace == null && projects.size() < Project.MAX_PROJECTS) projects.add(data);
                else if (replace != null && projects.contains(replace)) projects.set(projects.indexOf(replace), data);
                else { s.warn(t("invalid")); return; }
                listStart = projects.indexOf(data);
                save();
                s.go(new ProjectPage(data));
            });
            s.pager(page, Math.ceilDiv(data.lines.size(), size), n -> { page = n; s.refresh(); });
        }
    }

    private static final class Settings implements Page {
        final ProjectPage owner;
        final boolean creating;
        String name, modules, margin;

        Settings(ProjectPage owner, boolean creating) {
            this.owner = owner;
            this.creating = creating;
            Project p = owner.project;
            name = p.name;
            modules = Integer.toString(p.modules);
            margin = Integer.toString(p.margin);
        }

        @Override public void build(MaterialsScreen s) {
            s.header(t("parameters"), () -> s.go(creating ? ProjectPage::list : owner));
            int w = s.w;
            s.field(0, 23, w, name, t("project_name"), 48).setResponder(v -> name = v);
            s.label(0, 46, w - 91, t("modules"), TEXT);
            s.field(w - 90, 46, 90, modules, "1", 4).setResponder(v -> modules = v);
            s.label(0, 68, w - 91, t("margin"), TEXT);
            s.field(w - 90, 68, 90, margin, "0", 3).setResponder(v -> margin = v);
            s.label(0, 92, w, t("margin_hint"), MUTED);
            s.button(0, s.foot, w, t("save"), () -> {
                try {
                    int m = Integer.parseInt(modules), percent = Integer.parseInt(margin);
                    MaterialMath.required(1, m, percent);
                    String cleaned = Project.clean(name);
                    if (cleaned.isBlank()) throw new IllegalArgumentException();
                    var project = owner.project;
                    project.name = cleaned;
                    project.modules = m;
                    project.margin = percent;
                    if (creating) {
                        if (profile().projects.size() >= Project.MAX_PROJECTS) throw new IllegalArgumentException();
                        profile().projects.add(project);
                        listStart = profile().projects.size() - 1;
                    }
                    save();
                    s.go(owner);
                } catch (IllegalArgumentException error) { s.warn(t("invalid")); }
            });
        }
    }

    private static final class Search implements Page {
        final ProjectPage owner;
        String query = "";
        int page;
        List<ItemStack> results = List.of();
        Search(ProjectPage owner) { this.owner = owner; }

        @Override public void build(MaterialsScreen s) {
            s.header(t("add_line"), () -> s.go(owner));
            int w = s.w, rows = s.rows(45);
            var field = s.field(0, 21, w - 67, query, t("search_hint"), 96);
            field.setResponder(value -> query = value);
            s.button(w - 66, 21, 66, t("search"), () -> {
                String q = query.strip().toLowerCase(Locale.ROOT);
                if (q.isEmpty()) { s.warn(t("search_hint")); return; }
                var found = new ArrayList<ItemStack>();
                for (var item : BuiltInRegistries.ITEM) {
                    var stack = item.getDefaultInstance();
                    if (stack.isEmpty()) continue;
                    String id = MaterialProfile.id(stack);
                    if (id.equals(q) || id.equals("minecraft:" + q)) found.addFirst(stack);
                    else if (id.contains(q) || stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(q))
                        found.add(stack);
                }
                page = 0;
                results = found;
                s.warn(found.isEmpty() ? t("no_results") : "");
                s.refresh();
            });
            page = Math.min(page, Math.max(0, results.size() - 1) / rows);
            for (int i = page * rows; i < Math.min(results.size(), page * rows + rows); i++) {
                var item = results.get(i);
                int y = 45 + 20 * (i % rows);
                s.icon(0, y, item, () -> MaterialProfile.id(item));
                s.button(20, y, w - 20, item.getHoverName().getString() + " · " + MaterialProfile.id(item),
                        () -> s.go(new EditLine(owner, null, item)));
            }
            s.button(0, s.foot, w - 104, t("use_hand"), () -> {
                var stack = Minecraft.getInstance().player.getMainHandItem();
                if (stack.isEmpty()) { s.warn(t("no_hand")); return; }
                s.go(new EditLine(owner, null, stack.copyWithCount(1)));
            });
            s.pager(page, Math.ceilDiv(results.size(), rows), n -> { page = n; s.refresh(); });
        }
    }

    private static final class EditLine implements Page {
        final ProjectPage owner;
        final Project.Line existing;
        final ItemStack stack;
        boolean exact;
        String units;

        EditLine(ProjectPage owner, Project.Line existing, ItemStack stack) {
            this.owner = owner;
            this.existing = existing;
            this.stack = stack;
            exact = existing == null || existing.exact;
            units = existing == null ? "1" : Integer.toString(existing.units);
        }

        @Override public void build(MaterialsScreen s) {
            int w = s.w;
            s.header(existing == null ? t("add_line") : existing.name(), () -> s.go(owner));
            s.icon(0, 21, stack, () -> MaterialProfile.id(stack));
            s.label(21, 21, w - 22, stack.getHoverName().getString() + " · " + MaterialProfile.id(stack), TEXT);
            s.label(0, 43, w - 128, t("units"), TEXT);
            s.field(w - 124, 43, 124, units, "2s+16", 32).setResponder(v -> units = v);
            s.label(0, 63, w, t("quantity_hint"), MUTED);
            s.button(0, 83, w - 71, t("match", t(exact ? "exact" : "type")), () -> {
                exact = !exact; s.refresh();
            });
            s.button(w - 69, 83, 69, t(find(stack) == null ? "pin" : "unpin"),
                    () -> { toggle(stack); s.refresh(); }).active = !stack.isEmpty();
            s.label(0, 104, w, t("match_hint"), MUTED);
            if (existing != null) {
                s.button(0, s.foot, w / 3, t("remove"), () -> {
                    owner.project.lines.remove(existing);
                    save();
                    s.go(owner);
                });
            }
            s.button(w * 2 / 3, s.foot, w / 3, t("save"), () -> {
                int n = MaterialMath.quantity(units, stack.getMaxStackSize());
                if (n < 1 || stack.isEmpty()) { s.warn(t("invalid")); return; }
                try {
                    if (existing == null) owner.project.addOrSum(stack, n, exact);
                    else {
                        for (var line : owner.project.lines) {
                            if (line != existing && line.id.equals(existing.id)
                                    && (!exact || line.matches(stack))) throw new IllegalArgumentException();
                        }
                        owner.project.lines.set(owner.project.lines.indexOf(existing), new Project.Line(stack, n, exact));
                    }
                    save();
                    s.go(owner);
                } catch (RuntimeException error) { s.warn(t("line_failed")); }
            });
        }
    }
}
