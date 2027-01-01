package bettershulkerhud.materials;

import bettershulkerhud.core.MaterialMath;
import net.minecraft.client.Minecraft;

import java.util.Collections;
import java.util.Locale;

import static bettershulkerhud.materials.MaterialTools.*;
import static bettershulkerhud.materials.MaterialsScreen.*;

final class WatchPage {
    private WatchPage() {}
    private static int start;

    static String enumName(Enum<?> option) { return t(option.name().toLowerCase(Locale.ROOT)); }
    static String on(boolean enabled) { return t(enabled ? "on" : "off"); }
    static <T extends Enum<T>> T next(T current) {
        T[] values = current.getDeclaringClass().getEnumConstants();
        return values[(current.ordinal() + 1) % values.length];
    }

    static void list(MaterialsScreen s) {
        var p = profile();
        s.tabs(0);
        int w = s.w, count = p.pins.size();
        s.button(0, 21, w / 3 - 2, t("visibility", on(p.enabled)), () -> {
            p.enabled = !p.enabled;
            s.saveAndRefresh();
        });
        s.button(w / 3, 21, w / 3 - 2, t("pin_hand"), () -> {
            var stack = Minecraft.getInstance().player.getMainHandItem();
            if (stack.isEmpty() || find(stack) != null || !add(stack)) { s.warn(t("pin_failed")); return; }
            start = p.pins.size() - 1;
            s.saveAndRefresh();
        });
        s.button(2 * w / 3, 21, w / 3, t("page", currentPage() + 1, pages(p)), () -> {
            nextPage();
            s.refresh();
        });
        int rows = s.rows(44);
        int index = Math.min(start, Math.max(0, count - 1)) / rows;
        start = index * rows;
        if (count == 0) {
            s.label(0, 55, w, t("watch_hint"), GOLD);
            s.label(0, 76, w, t("available_hint"), MUTED);
        }
        for (int i = start; i < Math.min(start + rows, count); i++) {
            var pin = p.pins.get(i);
            int at = i, y = 44 + 20 * (i - start);
            s.icon(0, y, pin.stack(), () -> breakdown(pin));
            s.label(19, y, w - 196, pin.name(), TEXT);
            s.dynamic(w - 176, y, 85, () -> enumName(pin.scope) + " " + count(
                    pin.stack().isEmpty() ? -1 : StockIndex.snapshot().stock(pin).count(pin.scope), 1, false),
                    () -> OK);
            s.button(w - 90, y, 19, "↑", () -> move(s, at, at - 1)).active = i > 0;
            s.button(w - 70, y, 19, "↓", () -> move(s, at, at + 1)).active = i + 1 < count;
            s.button(w - 50, y, 50, t("edit"), () -> s.go(new Detail(pin)));
        }
        s.label(0, s.foot, w - 104, t("pins", count, MaterialProfile.MAX_PINS), MUTED);
        s.pager(index, Math.ceilDiv(count, rows), pg -> { start = pg * rows; s.refresh(); });
    }

    private static void move(MaterialsScreen s, int a, int b) {
        Collections.swap(profile().pins, a, b);
        start = b;
        s.saveAndRefresh();
    }

    static String breakdown(MaterialProfile.Entry entry) {
        var n = StockIndex.snapshot().stock(entry);
        return entry.name() + "\n" + t("breakdown", n.loose(), n.boxes(), n.protectedBoxes(), n.bundles(),
                n.enderKnown() ? n.ender() : "—");
    }

    private static final class Detail implements Page {
        private final MaterialProfile.Pin pin;
        private MaterialMath.Scope scope;
        private boolean exact;
        private String threshold;

        Detail(MaterialProfile.Pin pin) {
            this.pin = pin;
            scope = pin.scope;
            exact = pin.exact;
            threshold = pin.threshold < 0 ? "" : Integer.toString(pin.threshold);
        }

        @Override public void build(MaterialsScreen s) {
            int w = s.w;
            s.header(pin.name(), () -> s.go(WatchPage::list));
            s.button(0, 22, w / 2 - 1, t("scope", enumName(scope)), () -> {
                scope = next(scope);
                s.refresh();
            });
            s.button(w / 2, 22, w / 2, t("match", t(exact ? "exact" : "type")), () -> {
                exact = !exact;
                s.refresh();
            });
            s.label(0, 46, w - 93, t("threshold"), TEXT);
            var input = s.field(w - 92, 46, 92, threshold, t("off"), 32);
            input.setResponder(text -> threshold = text);
            s.label(0, 68, w, t("quantity_hint"), MUTED);
            s.label(0, 90, w, t("available_hint"), MUTED);
            s.label(0, 112, w, t("ender_hint"), MUTED);
            s.button(0, s.foot, w / 3, t("remove"), () -> {
                profile().pins.remove(pin);
                save();
                s.go(WatchPage::list);
            });
            s.button(w * 2 / 3, s.foot, w / 3, t("save"), () -> {
                int n = MaterialMath.quantity(threshold, pin.stack().getMaxStackSize());
                if (n < 0 && !threshold.isBlank()) { s.warn(t("invalid")); return; }
                for (var other : profile().pins) {
                    if (other != pin && other.id.equals(pin.id) && (!exact || other.matches(pin.stack()))) {
                        s.warn(t("duplicate"));
                        return;
                    }
                }
                pin.exact = exact;
                pin.scope = scope;
                pin.threshold = n;
                pin.alert = new MaterialMath.Alert();
                save();
                s.go(WatchPage::list);
            });
        }
    }

    static void settings(MaterialsScreen s) {
        s.tabs(1);
        var p = profile();
        int w = s.w / 2;
        String style = switch (p.format) {
            case COUNT -> t("count");
            case STACKS -> t("stacks_format");
            case SPLIT -> t("split_format");
        };
        s.button(0, 25, w - 1, t("style", style), () -> {
            p.format = next(p.format);
            s.saveAndRefresh();
        });
        s.button(w, 25, w, t("direction", t(p.horizontal ? "horizontal" : "vertical")), () -> {
            p.horizontal = !p.horizontal;
            s.saveAndRefresh();
        });
        s.button(0, 47, w - 1, t("scale", p.scale), () -> {
            p.scale = p.scale >= 175 ? 50 : p.scale + 25;
            s.saveAndRefresh();
        });
        s.button(w, 47, w, t("opacity", p.opacity), () -> {
            p.opacity = (p.opacity + 20) % 120;
            s.saveAndRefresh();
        });
        s.button(0, 69, w - 1, t("rows", p.rows), () -> {
            p.rows = p.rows % 12 + 1;
            s.saveAndRefresh();
        });
        s.button(w, 69, w, t("sound", on(p.sound)), () -> {
            p.sound = !p.sound;
            s.saveAndRefresh();
        });
        s.button(0, 91, w - 1, t("gesture", on(p.gesture)), () -> {
            p.gesture = !p.gesture;
            s.saveAndRefresh();
        });
        s.button(w, 91, w, t("position"), s::position);
        s.label(0, 115, s.w, t("layout_hint"), MUTED);
        s.button(0, s.foot, s.w, t("done"), s::exit);
    }
}
