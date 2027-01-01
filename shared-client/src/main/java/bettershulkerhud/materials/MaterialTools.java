package bettershulkerhud.materials;

import bettershulkerhud.Reference;
import bettershulkerhud.compat.QuickShulkerExtractionController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public final class MaterialTools {
    private MaterialTools() {}
    private static MaterialProfile profile;
    private static int page;
    private static int lastWarning;
    private static StockIndex stock;
    private static boolean saveError;
    private static final String PREFIX = "materials.better-shulker-hud.";

    static Component tr(String key, Object... args) { return Component.translatable(PREFIX + key, args); }
    static String t(String key, Object... args) { return tr(key, args).getString(); }
    public static void message(String key, Object... args) {
        var player = Minecraft.getInstance().player;
        if (player != null) player.sendOverlayMessage(tr(key, args));
    }

    public static void register() {
        MaterialScreenBridge.registerWatch(Identifier.fromNamespaceAndPath(Reference.MOD_ID, "material_watch"));
    }

    public static void clear() {
        profile = null;
        stock = null;
        lastWarning = -100;
        saveError = false;
        page = 0;
        StockIndex.clear();
    }

    static MaterialProfile profile() {
        if (profile == null) profile = MaterialProfile.load(Minecraft.getInstance());
        return profile;
    }

    static void save() {
        saveError = !profile().save();
        if (saveError) message("temporary");
        stock = null;
    }
    static boolean temporary() { return saveError || profile().temporary(); }

    public static boolean safeInventory() {
        var p = Minecraft.getInstance().player;
        if (p == null || p.containerMenu != p.inventoryMenu || !p.inventoryMenu.getCarried().isEmpty()
                || QuickShulkerExtractionController.shouldPreserveHudOrderOnScreenTransition()) return false;
        for (int i = 1; i <= 4; i++) if (p.inventoryMenu.getSlot(i).hasItem()) return false;
        return true;
    }

    public static boolean inventoryTransition(net.minecraft.client.gui.screens.Screen from,
                                              net.minecraft.client.gui.screens.Screen next) {
        return from instanceof InventoryScreen && next instanceof MaterialsScreen
                || from instanceof MaterialsScreen && next instanceof InventoryScreen;
    }

    public static boolean open() {
        var parent = MaterialPlatform.screen();
        if (parent != null && !(parent instanceof InventoryScreen)) return false;
        if (!safeInventory()) {
            message("busy");
            return true;
        }
        MaterialPlatform.show(new MaterialsScreen(parent));
        return true;
    }

    public static boolean gestureEnabled() { return profile().gesture; }

    public static boolean pinGesture(ItemStack stack) {
        if (!profile().gesture) return false;
        toggle(stack);
        return true;
    }

    static MaterialProfile.Pin find(ItemStack stack) {
        for (var p : profile().pins) if (p.matches(stack)) return p;
        return null;
    }

    static boolean add(ItemStack stack) {
        if (stack.isEmpty() || profile().pins.size() >= MaterialProfile.MAX_PINS) return false;
        try {
            profile.pins.add(new MaterialProfile.Pin(stack));
            profile.enabled = true;
            page = (profile.pins.size() - 1) / profile.rows;
            return true;
        } catch (RuntimeException invalid) {
            return false;
        }
    }

    static void toggle(ItemStack stack) {
        var old = find(stack);
        if (old != null) profile.pins.remove(old);
        else if (!add(stack)) {
            message("pin_failed");
            return;
        }
        message(old == null ? "pinned" : "unpinned", stack.getHoverName());
        save();
    }

    public static boolean toggleVisible() {
        if (Minecraft.getInstance().player == null) return false;
        if (profile().pins.isEmpty()) return open();
        profile.enabled = !profile.enabled;
        save();
        return true;
    }

    public static boolean nextPage() {
        if (Minecraft.getInstance().player == null || profile().pins.isEmpty()) return false;
        page = (page + 1) % pages(profile);
        message("page", page + 1, pages(profile));
        return true;
    }

    static int pages(MaterialProfile p) { return Math.max(1, Math.ceilDiv(p.pins.size(), p.rows)); }
    static int currentPage() { return page = Math.min(page, pages(profile()) - 1); }

    public static void tick(Minecraft client) {
        var player = client.player;
        if (player == null || client.level == null) return;
        var p = profile();
        if (player.tickCount % 5 != 0 || !p.enabled || p.pins.isEmpty()
                || MaterialPlatform.screen() != null || QuickShulkerExtractionController.shouldPreserveHudOrderOnScreenTransition())
            return;
        stock = StockIndex.snapshot();
        String first = null;
        int warnings = 0;
        for (var pin : p.pins) {
            if (pin.threshold < 0 || pin.stack().isEmpty()) continue;
            int n = stock.stock(pin).count(pin.scope);
            if (pin.alert.update(n, pin.threshold)) {
                if (first == null) first = t("low", pin.name(), n);
                warnings++;
            }
        }
        if (first != null && player.tickCount - lastWarning >= 40 && !MaterialPlatform.hidden()) {
            lastWarning = player.tickCount;
            player.sendOverlayMessage(Component.literal(warnings == 1 ? first : first + "  +" + (warnings - 1)));
            if (p.sound) MaterialScreenBridge.playWarning(client);
        }
    }

    record Rect(int x, int y, int width, int height, float scale) {
        boolean contains(double a, double b) { return a >= x && b >= y && a < x + width && b < y + height; }
    }

    static Rect bounds(int width, int height, MaterialProfile p, int left, int top) {
        int count = Math.max(1, Math.min(p.rows, p.pins.size()));
        int w = p.format == MaterialProfile.Format.SPLIT ? 156 : 96;
        if (p.horizontal) w = 58 * count;
        int h = p.horizontal ? 32 : 20 * count;
        float scale = Math.min(p.scale * 0.01f, Math.min(width / (float) w, height / (float) h));
        int bw = Math.min(width, (int) Math.ceil(w * scale)), bh = Math.min(height, (int) Math.ceil(h * scale));
        return new Rect((width - bw) * left / 1000, (height - bh) * top / 1000, bw, bh, scale);
    }

    static void render(GuiGraphicsExtractor graphics) {
        if (profile == null || !profile.enabled || stock == null || profile.pins.isEmpty()
                || Minecraft.getInstance().player == null || MaterialPlatform.hidden() || MaterialPlatform.screen() != null)
            return;
        draw(graphics, stock, bounds(graphics.guiWidth(), graphics.guiHeight(), profile, profile.left, profile.top));
    }

    static String fit(String value, int width) {
        var font = Minecraft.getInstance().font;
        if (font.width(value) <= width) return value;
        return font.plainSubstrByWidth(value, Math.max(0, width - font.width("…"))) + "…";
    }

    static String count(int count, int max, boolean stacks) {
        if (count < 0) return "—";
        if (stacks && max > 1 && count >= max)
            return t("stacks", count / max) + (count % max == 0 ? "" : "+" + (count % max));
        return Integer.toString(count);
    }

    static void draw(GuiGraphicsExtractor g, StockIndex snapshot, Rect area) {
        var p = profile();
        var font = Minecraft.getInstance().font;
        int from = currentPage() * p.rows;
        int width = p.horizontal ? 58 : p.format == MaterialProfile.Format.SPLIT ? 156 : 96;
        var pose = g.pose();
        pose.pushMatrix();
        try {
            pose.translate((float) area.x, (float) area.y);
            pose.scale(area.scale, area.scale);
            for (int i = from; i < Math.min(p.pins.size(), from + p.rows); i++) {
                var pin = p.pins.get(i);
                var stack = pin.stack();
                int x = p.horizontal ? (i - from) * width : 0;
                int y = p.horizontal ? 0 : (i - from) * 20;
                var stats = snapshot.stock(pin);
                int n = stack.isEmpty() ? -1 : stats.count(pin.scope);
                int color = n < 0 ? 0xffb7b7b7 : n == 0 ? 0xffff7878 :
                        n <= pin.threshold ? 0xffffce55 : 0xffedffef;
                if (p.opacity != 0) g.fill(x, y, x + width - 1, y + (p.horizontal ? 31 : 19),
                        ((p.opacity * 255 / 100) << 24) | 0x10121c);
                String label = count(n, stack.getMaxStackSize(), p.format == MaterialProfile.Format.STACKS);
                if (p.horizontal) {
                    g.item(stack, x + 21, y + 1);
                    String text = fit(label, width - 3);
                    g.text(font, text, x + (width - font.width(text)) / 2, y + 19, color);
                } else {
                    if (p.format == MaterialProfile.Format.SPLIT)
                        label = t("split", stats.loose(), stats.boxes(), label);
                    g.item(stack, x + 2, y + 2);
                    label = fit(label, width - 24);
                    int right = x + width - 4 - font.width(label);
                    int space = right - x - 23;
                    if (space >= 9) g.text(font, fit(pin.name(), space), x + 20, y + 5, 0xffeeeeee);
                    g.text(font, label, right, y + 5, color);
                }
            }
            if (p.pins.isEmpty()) g.text(font, fit(t("watch"), width - 6), 3, 4, 0xfffdcf60);
        } finally {
            pose.popMatrix();
        }
    }
}
