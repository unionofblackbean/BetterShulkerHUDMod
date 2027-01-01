package bettershulkerhud.materials;

import bettershulkerhud.compat.QuickShulkerExtractionController;
import bettershulkerhud.core.SourcePolicy;
import bettershulkerhud.core.SourcePolicy.Cell;
import bettershulkerhud.core.SourcePolicy.Mode;
import bettershulkerhud.core.SourcePolicy.Role;
import bettershulkerhud.util.ShulkerContentsHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Objects;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;

import static bettershulkerhud.materials.MaterialTools.profile;

public final class MaterialSources {
    private MaterialSources() {}

    static final class Settings {
        Mode general = Mode.ORIGINAL;
        EnumMap<Role, Mode> overrides = new EnumMap<>(Role.class);
        String color;
        String name;

        boolean matches(ItemStack stack) {
            if (color == null || !color.equals(MaterialProfile.id(stack))) return false;
            var label = stack.get(DataComponents.CUSTOM_NAME);
            return Objects.equals(label == null ? null : label.getString(), name);
        }
        void set(ItemStack stack) {
            var label = stack.get(DataComponents.CUSTOM_NAME);
            color = MaterialProfile.id(stack);
            name = label == null ? null : label.getString();
        }
        String label() {
            return color == null ? MaterialTools.t("not_set")
                    : MaterialProfile.fromId(color).getHoverName().getString() + (name == null ? "" : " · " + name);
        }
    }

    public static Mode mode(Role role) {
        // Profile absence is normal during bootstrap or outside a world.
        if (Minecraft.getInstance() == null || Minecraft.getInstance().player == null) return Mode.ORIGINAL;
        var settings = profile().sources;
        Mode mode = settings.overrides.getOrDefault(role, Mode.INHERIT);
        return mode == Mode.INHERIT ? settings.general : mode;
    }

    public static List<Cell> ranked(Inventory inv, ItemStack target, Role role, IntPredicate allowed) {
        return ranked(target, role, inv::getItem, i -> ShulkerContentsHelper.getStacks(inv.getItem(i)), allowed);
    }

    /** Reused with the simulated inventory for multi-item previews and with live stacks for extraction. */
    public static List<Cell> ranked(ItemStack wanted, Role role, IntFunction<ItemStack> boxes,
                                    IntFunction<List<ItemStack>> contents, IntPredicate allowed) {
        var mode = mode(role);
        var cells = new ArrayList<Cell>();
        for (int b = 0; b < 36; b++) {
            var box = boxes.apply(b);
            if (!ShulkerContentsHelper.isShulker(box) || !allowed.test(b)
                    || QuickShulkerExtractionController.isProtectedBox(box)) continue;
            boolean preferred = (mode == Mode.PREFERRED || mode == Mode.STRICT) && profile().sources.matches(box);
            if (mode == Mode.STRICT && !preferred) continue;
            var items = contents.apply(b);
            int total = 0, matching = 0;
            for (var stack : items) {
                if (stack.isEmpty()) continue;
                total += stack.getCount();
                if (ItemStack.isSameItemSameComponents(stack, wanted)) matching += stack.getCount();
            }
            if (matching == 0) continue;
            for (int i = 0; i < items.size(); i++) {
                var stack = items.get(i);
                if (!stack.isEmpty() && ItemStack.isSameItemSameComponents(stack, wanted))
                    cells.add(new Cell(b, i, stack.getCount(), matching, total, preferred));
            }
        }
        return SourcePolicy.rank(cells, mode);
    }
}
