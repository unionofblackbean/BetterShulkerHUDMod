package bettershulkerhud.gui;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Read only: one unit per requirement. Augmenting paths allow overlapping ingredient tags. */
public final class RecipeStock {
    private RecipeStock() {}

    public static void append(List<Component> lines, List<Ingredient> required,
                              AbstractCraftingMenu menu, Player player) {
        if (required.isEmpty() || required.size() > 9) return;
        var needs = required.stream().filter(i -> i != null && !i.isEmpty()).toList();
        if (needs.isEmpty()) return;
        var units = new ArrayList<ItemStack>();
        for (int i = 0; i < 36; i++) add(units, player.getInventory().getItem(i), needs);
        for (var slot : menu.getInputGridSlots()) add(units, slot.getItem(), needs);
        int loose = units.size();
        for (var box : BundlePanelRenderer.getShulkers())
            for (var stack : box.contents()) add(units, stack, needs);
        int[] owner = new int[units.size()];
        Arrays.fill(owner, -1);
        boolean[] met = new boolean[needs.size()];
        int inHand = 0, inBoxes = 0;
        for (int limit : new int[]{loose, units.size()}) {
            for (int i = 0; i < needs.size(); i++) {
                if (met[i] || !assign(i, needs, units, owner, new boolean[limit])) continue;
                met[i] = true;
                if (limit == loose) inHand++;
                else inBoxes++;
            }
        }
        lines.add(Component.translatable("message.better-shulker-hud.recipe_stock",
                needs.size(), inHand, inBoxes, needs.size() - inHand - inBoxes));
        var missing = new java.util.LinkedHashMap<String,Integer>();
        for (int i = 0; i < needs.size(); i++) {
            if (met[i]) continue;
            var choices = needs.get(i).items().limit(2).toList();
            if (choices.isEmpty()) continue;
            String name = new ItemStack(choices.getFirst()).getHoverName().getString();
            missing.merge(name + (choices.size() > 1 ? " …" : ""), 1, Integer::sum);
        }
        missing.forEach((name, n) -> lines.add(Component.literal("§c− " + name + " × " + n)));
    }

    private static void add(List<ItemStack> units, ItemStack stack, List<Ingredient> needs) {
        if (stack.isEmpty() || !Inventory.isUsableForCrafting(stack)
                || needs.stream().noneMatch(i -> i.test(stack))) return;
        for (int i = 0; i < Math.min(stack.getCount(), needs.size()); i++) units.add(stack);
    }

    private static boolean assign(int i, List<Ingredient> needs, List<ItemStack> units,
                                  int[] owner, boolean[] seen) {
        for (int j = 0; j < seen.length; j++) {
            if (seen[j] || !needs.get(i).test(units.get(j))) continue;
            seen[j] = true;
            if (owner[j] < 0 || assign(owner[j], needs, units, owner, seen)) {
                owner[j] = i;
                return true;
            }
        }
        return false;
    }
}
