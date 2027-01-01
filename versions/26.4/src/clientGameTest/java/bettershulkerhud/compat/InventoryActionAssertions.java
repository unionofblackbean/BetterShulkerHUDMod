package bettershulkerhud.compat;

import bettershulkerhud.config.Configs;
import bettershulkerhud.gui.BundlePanelRenderer.FlatItem;
import bettershulkerhud.gui.BundlePanelRenderer.ItemSource;
import bettershulkerhud.gui.StorageView;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.List;

/** Uses real item components without opening a container or requiring a shulker backend. */
public final class InventoryActionAssertions {
    private InventoryActionAssertions() {}

    public static void verify() {
        var mode = Configs.General.CLEAR_SLOT_LIST_MODE;
        var black = Configs.General.CLEAR_SLOT_BLACKLIST;
        var white = Configs.General.CLEAR_SLOT_WHITELIST;
        var organize = Configs.General.ORGANIZE_BLACKLIST;
        var originalMode = mode.getOptionListValue();
        var originalBlack = List.copyOf(black.getStrings());
        var originalWhite = List.copyOf(white.getStrings());
        var originalOrganize = List.copyOf(organize.getStrings());
        try {
            ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
            ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
            ItemStack rockets = new ItemStack(Items.FIREWORK_ROCKET, 16);
            ItemStack stone = new ItemStack(Items.STONE, 32);
            ItemStack box = new ItemStack(Items.DYED_SHULKER_BOX.pick(net.minecraft.world.item.DyeColor.BLUE));
            box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(stone)));
            mode.setOptionListValue(Configs.ClearanceListMode.BLACKLIST);
            white.setStrings(List.of());
            black.setStrings(List.of(sword.getItemName().getString() + "，minecraft:diamond_pickaxe"));
            organize.setStrings(List.of("minecraft:firework_rocket"));
            sword.set(DataComponents.CUSTOM_NAME, Component.literal("Sky Sword"));
            var rules = InventoryItemRules.clearance(false);
            require(!rules.allows(sword) && !rules.allows(pick), "localized and ID protection");
            require(rules.allows(rockets) && !InventoryItemRules.organize().allows(rockets),
                    "organize and clearance lists are independent");
            require(!rules.allows(box), "never nest a box");
            Inventory inventory = new Inventory(null, new EntityEquipment());
            inventory.setItem(0, sword);
            inventory.setItem(1, box);
            InventoryBatch denied = new InventoryBatch(inventory);
            denied.plan(stone, 64, 0, false);
            require(denied.blockedByRules && denied.moves.isEmpty(), "no hotbar swap of protected tool");
            InventoryBatch free = new InventoryBatch(inventory);
            free.plan(stone, 64, 2, false);
            require(free.total == 32, "empty hotbar destination");
            black.setStrings(List.of("minecraft:stone"));
            inventory.setItem(2, stone.copyWithCount(48));
            InventoryBatch merge = new InventoryBatch(inventory);
            merge.plan(stone, 64, 2, false);
            require(merge.total == 16 && !merge.blockedByRules, "top up without swapping");
            mode.setOptionListValue(Configs.ClearanceListMode.WHITELIST);
            black.setStrings(List.of());
            white.setStrings(List.of("minecraft:no_such_item"));
            require(!InventoryItemRules.clearance(false).allows(sword), "unmatched whitelist is not empty");
            ItemStack renamed = pick.copy();
            renamed.set(DataComponents.CUSTOM_NAME, Component.literal("minecraft:bread"));
            white.setStrings(List.of("minecraft:bread"));
            require(!InventoryItemRules.clearance(false).allows(renamed), "an anvil label is not an ID");
            white.setStrings(List.of("stone bread"));
            var legacy = InventoryItemRules.clearance(false);
            require(legacy.allows(stone) && legacy.allows(new ItemStack(Items.BREAD)),
                    "space-separated short IDs remain valid");
            white.setStrings(List.of("stone"));
            require(InventoryItemRules.clearance(false).allows(stone)
                    && !InventoryItemRules.clearance(false).allows(pick), "allow only listed entries");
            white.setStrings(List.of());
            require(InventoryItemRules.clearance(false).allows(pick), "empty lists restore defaults");

            var flight = InventoryItemRules.clearance(true);
            var wings = new ItemStack(Items.ELYTRA);
            require(!flight.allows(rockets) && !flight.allows(wings) && flight.allows(stone),
                    "gliding protects rockets and spare gliders, not ordinary items");
            require(InventoryItemRules.clearance(false).allows(rockets)
                    && InventoryItemRules.clearance(false).allows(wings), "landing restores normal rules");
            var hand = new QuickShulkerExtractionController.SupplyHand(0, sword);
            require(hand.stillSelected(inventory, false, stone), "unchanged hand may receive supplies");
            inventory.setItem(0, rockets);
            require(!hand.stillSelected(inventory, true, stone), "do not take over rockets in flight");
            inventory.setItem(0, sword);
            inventory.setSelectedSlot(2);
            require(!hand.stillSelected(inventory, false, stone), "respect a new hotbar selection");
            inventory.setSelectedSlot(0);
            inventory.setItem(0, stone);
            require(hand.stillSelected(inventory, false, stone), "completed swap may finish normally");

            var source = new ItemSource(StorageView.SHULKERS, 1, 0, stone, box.copy());
            var picked = FlatItem.fromPicker(source);
            require(picked.exactSource() && !new FlatItem(stone, List.of(source)).exactSource(),
                    "only picker rows restrict the source");
            require(QuickShulkerExtractionController.matchesPickedBox(source, box), "unchanged box");
            require(!QuickShulkerExtractionController.matchesPickedBox(source, new ItemStack(Items.DYED_SHULKER_BOX.pick(net.minecraft.world.item.DyeColor.RED))),
                    "a different color is not a substitute");
            box.set(DataComponents.CUSTOM_NAME, Component.literal("Another box"));
            require(!QuickShulkerExtractionController.matchesPickedBox(source, box), "different box name");
        } finally {
            black.setStrings(originalBlack);
            white.setStrings(originalWhite);
            organize.setStrings(originalOrganize);
            mode.setOptionListValue(originalMode);
        }
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
