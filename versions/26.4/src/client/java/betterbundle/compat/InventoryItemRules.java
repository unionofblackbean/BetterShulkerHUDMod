package bettershulkerhud.compat;

import bettershulkerhud.config.Configs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Snapshot one operation's rules. Re-read them before an asynchronous move commits. */
final class InventoryItemRules {
    private final Set<String> entries = new HashSet<>();
    private final boolean allowList;
    private final boolean gliding;

    private InventoryItemRules(List<String> values, boolean allowList, boolean gliding) {
        this.allowList = allowList;
        this.gliding = gliding;
        for (String value : values) {
            if (value == null || value.isBlank()) continue;
            for (String part : value.split("[\\r\\n,;，；、]+")) {
                String name = normalize(part);
                if (name.isEmpty()) continue;
                entries.add(name);
                if (name.contains(" ") || name.contains("\t")) {
                    String[] words = name.split("\\s+");
                    if (isSpaceSeparatedList(name, words)) entries.addAll(List.of(words));
                }
            }
        }
    }

    private static boolean isSpaceSeparatedList(String name, String[] words) {
        // Preserve a full translated name even when every word is also an ID (e.g. Stone Bricks).
        var compound = Identifier.tryParse(String.join("_", words));
        if (compound != null && BuiltInRegistries.ITEM.containsKey(compound)
                && normalize(new ItemStack(BuiltInRegistries.ITEM.getValue(compound))
                        .getItemName().getString()).equals(name)) return false;
        for (String word : words) {
            if (word.chars().anyMatch(ch -> ch >= 128)) continue;
            var id = Identifier.tryParse(word);
            if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return false;
        }
        return true;
    }

    static InventoryItemRules clearance(Inventory inventory) {
        return clearance(inventory.player != null && inventory.player.isFallFlying());
    }

    static InventoryItemRules clearance(boolean gliding) {
        var white = Configs.General.CLEAR_SLOT_WHITELIST.getStrings();
        var black = Configs.General.CLEAR_SLOT_BLACKLIST.getStrings();
        boolean allowList = Configs.General.CLEAR_SLOT_LIST_MODE.getOptionListValue()
                == Configs.ClearanceListMode.WHITELIST;
        if (allowList && white.stream().allMatch(String::isBlank)
                && black.stream().allMatch(String::isBlank)) allowList = false;
        return new InventoryItemRules(allowList ? white : black, allowList, gliding);
    }

    static InventoryItemRules organize() {
        return new InventoryItemRules(Configs.General.ORGANIZE_BLACKLIST.getStrings(), false, false);
    }

    boolean allows(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem().canFitInsideContainerItems()
                && !flightItem(gliding, stack) && (matches(stack) == allowList);
    }

    static boolean flightItem(boolean gliding, ItemStack stack) {
        return gliding && (stack.is(Items.FIREWORK_ROCKET) || stack.has(DataComponents.GLIDER));
    }

    private boolean matches(ItemStack stack) {
        if (entries.isEmpty()) return false;
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (entries.contains(id.toString())
                || ("minecraft".equals(id.getNamespace()) && entries.contains(id.getPath()))) return true;
        // A custom name must not defeat protection of the underlying item.
        return matchesName(stack.getItemName().getString())
                || matchesName(stack.getHoverName().getString())
                || matchesName(new ItemStack(stack.getItem()).getItemName().getString());
    }

    private boolean matchesName(String value) {
        String name = normalize(value);
        // A namespaced entry is an item ID, never an anvil label.
        return entries.contains(name) && !(name.contains(":") && Identifier.tryParse(name) != null);
    }

    private static String normalize(String value) {
        return ChatFormatting.stripFormatting(value).strip().replace('：', ':').toLowerCase(Locale.ROOT);
    }
}
