package bettershulkerhud.materials;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import static bettershulkerhud.materials.MaterialTools.*;

/** One vanilla screen; each page reuses the same responsive grid, widgets and keyboard focus. */
final class MaterialsScreen extends MaterialScreenBridge {
    interface Page { void build(MaterialsScreen s); }
    private interface Draw { void draw(GuiGraphicsExtractor g, int mouseX, int mouseY); }
    final Screen parent;
    private final List<Draw> drawings = new ArrayList<>();
    private Page page = WatchPage::list;
    private Runnable back;
    private String notice = "";
    private boolean positioning;
    private int dragLeft, dragTop;
    private int offX, offY;
    private boolean dragging;
    private int x, y, h;
    int w, foot;
    static final int TEXT = 0xffeff3fc;
    static final int MUTED = 0xffb4c6d9;
    static final int GOLD = 0xffffd075;
    static final int OK = 0xff8de3b2;
    static final int BAD = 0xffff958f;

    MaterialsScreen(Screen parent) {
        super(tr("title"));
        this.parent = parent;
    }

    void go(Page target) {
        page = target;
        notice = "";
        positioning = false;
        refresh();
    }
    void refresh() { rebuildWidgets(); }
    void warn(String text) { notice = text; }
    void saveAndRefresh() { save(); refresh(); }
    @Override public boolean isPauseScreen() { return false; }

    @Override protected void init() {
        drawings.clear();
        dragging = false;
        w = Math.max(90, Math.min(448, width - 20));
        h = Math.min(308, height - 12);
        x = (width - w) / 2;
        y = (height - h) / 2 + 4;
        foot = h - 26;
        back = this::exit;
        if (positioning) layoutDrag();
        else page.build(this);
    }

    @Override public void onClose() {
        if (positioning) go(page); else back.run();
    }

    void exit() {
        if (MaterialPlatform.screen() != this) return;
        var player = minecraft.player;
        MaterialPlatform.show(player != null && player.containerMenu == player.inventoryMenu ? parent : null);
    }

    @Override public void tick() {
        super.tick();
        var player = minecraft.player;
        if (player == null || !player.isAlive() || player.containerMenu != player.inventoryMenu) exit();
    }

    void header(String text, Runnable previous) {
        back = previous;
        label(0, 1, w - 62, text, GOLD);
        button(w - 57, -2, 57, t("back"), previous);
    }

    void tabs(int current) {
        String[] tabs = {"watch", "layout", "projects", "strategy", "merge"};
        Page[] pages = {WatchPage::list, WatchPage::settings, ProjectPage::list, SourcePage::list, new MergePage()};
        int col = w / tabs.length;
        for (int i = 0; i < tabs.length; i++) {
            Page next = pages[i];
            button(i * col, 0, col - 2, t(tabs[i]), () -> go(next)).active = i != current;
        }
    }

    Button button(int dx, int dy, int span, String label, Runnable action) {
        String shown = fit(label, span - 6);
        var button = addRenderableWidget(Button.builder(Component.literal(shown), b -> action.run())
                .bounds(x + dx, y + dy, Math.max(1, span), 18).build());
        if (!shown.equals(label)) button.setTooltip(Tooltip.create(Component.literal(label)));
        return button;
    }

    EditBox field(int dx, int dy, int span, String value, String hint, int max) {
        EditBox input = new EditBox(font, x + dx + 1, y + dy + 1, span - 2, 16, Component.literal(hint));
        input.setMaxLength(max);
        input.setHint(Component.literal(hint));
        input.setValue(value);
        return addRenderableWidget(input);
    }

    void label(int dx, int dy, int span, String label, int color) {
        dynamic(dx, dy, span, () -> label, () -> color);
    }

    void dynamic(int dx, int dy, int span, Supplier<String> title, Supplier<Integer> color) {
        drawings.add((g, a, b) -> {
            int sx = x + dx, sy = y + dy + 4;
            String value = title.get();
            String visible = fit(value, span);
            g.text(font, visible, sx, sy, color.get());
            if (!visible.equals(value) && a >= sx && a < sx + span && b >= sy - 2 && b < sy + 11)
                g.setTooltipForNextFrame(Component.literal(value), a, b);
        });
    }

    void icon(int dx, int dy, ItemStack item, Supplier<String> tip) {
        drawings.add((g, a, b) -> {
            int sx = x + dx, sy = y + dy + 1;
            g.item(item, sx, sy);
            if (a >= sx && a < sx + 16 && b >= sy && b < sy + 16)
                g.setTooltipForNextFrame(Component.literal(tip.get()), a, b);
        });
    }

    int rows(int start) { return Math.max(1, (foot - start - 14) / 20); }

    void pager(int index, int total, IntConsumer select) {
        button(w - 100, foot, 20, "<", () -> select.accept(index - 1)).active = index > 0;
        label(w - 77, foot, 55, (index + 1) + "/" + Math.max(1, total), TEXT);
        button(w - 20, foot, 20, ">", () -> select.accept(index + 1)).active = index + 1 < total;
    }

    void position() {
        positioning = true;
        dragLeft = profile().left;
        dragTop = profile().top;
        refresh();
    }
    private void layoutDrag() {
        button(0, foot, w / 3 - 1, t("cancel"), () -> go(page));
        button(w / 3, foot, w / 3 - 1, t("reset"), () -> { dragLeft = 10; dragTop = 320; });
        button(2 * w / 3, foot, w / 3 - 1, t("save"), () -> {
            profile().left = dragLeft;
            profile().top = dragTop;
            save();
            go(page);
        });
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (super.mouseClicked(event, twice)) return true;
        if (!positioning || event.button() != 0) return false;
        var area = bounds(width, height, profile(), dragLeft, dragTop);
        if (!area.contains(event.x(), event.y())) return false;
        offX = (int) event.x() - area.x();
        offY = (int) event.y() - area.y();
        dragging = true;
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!positioning || !dragging || event.button() != 0) return super.mouseDragged(event, dx, dy);
        var area = bounds(width, height, profile(), dragLeft, dragTop);
        dragLeft = Math.clamp((int) ((event.x() - offX) * 1000 / Math.max(1, width - area.width())), 0, 1000);
        dragTop = Math.clamp((int) ((event.y() - offY) * 1000 / Math.max(1, height - area.height())), 0, 1000);
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging && event.button() == 0) { dragging = false; return true; }
        return super.mouseReleased(event);
    }

    @Override void drawMaterials(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        if (positioning) {
            MaterialTools.draw(g, StockIndex.snapshot(), bounds(width, height, profile(), dragLeft, dragTop));
            g.text(font, fit(t("drag_hint"), w), x, y, GOLD);
        } else {
            g.fill(x - 6, y - 6, x + w + 6, y + h, 0xf1111722);
            g.fill(x - 6, y - 6, x + w + 6, y - 5, 0xffa48ad7);
            for (Draw element : drawings) element.draw(g, mouseX, mouseY);
            String status = !notice.isEmpty() ? notice : temporary() ? t("temporary") : "";
            if (!status.isEmpty()) g.text(font, fit(status, w), x, y + foot - 11, BAD);
        }
    }
}
