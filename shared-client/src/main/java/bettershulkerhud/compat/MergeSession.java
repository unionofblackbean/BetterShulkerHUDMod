package bettershulkerhud.compat;

import bettershulkerhud.core.Consolidation;
import bettershulkerhud.materials.MaterialPlatform;
import bettershulkerhud.materials.MaterialTools;
import bettershulkerhud.util.ShulkerContentsHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.HashMap;
import java.util.Map;

import static bettershulkerhud.compat.QuickShulkerExtractionController.*;

/** An explicit, single-user merge. Only one click sequence can be in flight.
 * A normal predicted click is not evidence of a server-side inventory change. */
public final class MergeSession {
    private static MergeSession active;
    private enum Phase { OPEN, READ, COMMIT, CLOSE, WAIT_BOX }
    private final MergePlanner.Choice choice;
    private final Map<Integer, ItemStack> expected = new HashMap<>();
    private final int buffer;
    private final Inventory inventory;
    private Phase phase = Phase.OPEN;
    private int index, ticks, menuId = -1, fullMenu = -1, delay;
    private boolean deposit;
    private boolean cancel;
    private ItemStack after;
    private ItemStack expectedBuffer = ItemStack.EMPTY;

    private MergeSession(MergePlanner.Choice choice, Inventory inventory, int buffer) {
        this.choice = choice;
        this.inventory = inventory;
        this.buffer = buffer;
        choice.boxes().forEach((i, box) -> expected.put(i, box.copy()));
    }
    static void clear() { active = null; }
    public static boolean running() { return active != null; }

    public static String blockReason(MergePlanner.Choice choice) {
        var client = Minecraft.getInstance();
        if (client.player == null || client.gameMode == null || client.player.isFallFlying()
                || client.player.isSpectator() || client.player.isCreative() || !MaterialTools.safeInventory())
            return "busy";
        if (!quickAvailable()) return "quick_needed";
        if (choice.plan().moves().isEmpty() || !InventoryItemRules.organize().allows(choice.material()))
            return "changed";
        var inventory = client.player.getInventory();
        for (var pair : choice.boxes().entrySet()) {
            int i = pair.getKey();
            if (!ItemStack.matches(inventory.getItem(i), pair.getValue())
                    || !MergePlanner.eligibleBox(i, pair.getValue(), choice.options())) return "changed";
        }
        return buffer(inventory) < 0 ? "no_buffer" : "";
    }

    private static int buffer(Inventory inv) {
        for (int slot = 9; slot < 36; slot++) if (inv.getItem(slot).isEmpty()) return slot;
        return -1;
    }

    public static void start(MergePlanner.Choice choice) {
        var player = Minecraft.getInstance().player;
        String blocked = blockReason(choice);
        if (!blocked.isEmpty() || player == null || !(MaterialPlatform.screen() instanceof InventoryScreen)) {
            MaterialTools.message(blocked.isEmpty() ? "busy" : blocked);
            return;
        }
        var inv = player.getInventory();
        active = new MergeSession(choice, inv, buffer(inv));
        MaterialTools.message("started", active.buffer + 1);
    }

    public static void requestCancel() {
        if (active != null) active.cancel = true;
    }

    public static void content(int menuId) {
        if (active != null && active.phase == Phase.READ) active.fullMenu = menuId;
    }

    static boolean tick(Minecraft client) {
        if (active == null) return false;
        active.step(client);
        return true;
    }

    private Consolidation.Move move() { return choice.plan().moves().get(index); }
    private int boxSlot() { return deposit ? move().to() : move().from(); }
    private int cell() { return deposit ? move().target() : move().source(); }
    private int before() { return deposit ? move().previous() : move().before(); }
    private ItemStack stack(int amount) {
        return amount == 0 ? ItemStack.EMPTY : choice.material().copyWithCount(amount);
    }

    private void step(Minecraft client) {
        var p = client.player;
        if (p == null || p.getInventory() != inventory || !p.isAlive() || client.gameMode == null) {
            clear();
            return;
        }
        var screen = MaterialPlatform.screen();
        if (!(screen instanceof InventoryScreen) && !(screen instanceof ShulkerBoxScreen)) {
            finish(client, "stopped");
            return;
        }
        if (p.isFallFlying() || p.isSpectator() || p.isCreative() || !quickAvailable()
                || !InventoryItemRules.organize().allows(choice.material())) cancel = true;
        if (p.containerMenu != p.inventoryMenu && !(p.containerMenu instanceof ShulkerBoxMenu)) {
            finish(client, "stopped");
            return;
        }
        if (++ticks > 100 || !p.containerMenu.getCarried().isEmpty()) {
            finish(client, "stopped");
            return;
        }
        // Only cancel between clicks. While awaiting the initial open, own and close
        // the real container if it arrives. No new click after a cancel request.
        if (cancel && phase == Phase.OPEN) { finish(client, "stopped"); return; }
        if (delay > 0) { delay--; return; }
        int slot = boxSlot();
        var original = expected.get(slot);
        switch (phase) {
            case OPEN -> {
                if (!(screen instanceof InventoryScreen) || p.containerMenu != p.inventoryMenu
                        || !unchanged() || !ItemStack.matches(inventory.getItem(buffer), expectedBuffer)) {
                    finish(client, "changed");
                    return;
                }
                int menuSlot = findPlayerInventoryMenuSlot(p.inventoryMenu, inventory, slot);
                if (menuSlot < 0) { finish(client, "changed"); return; }
                fullMenu = -1;
                menuId = -1;
                phase = Phase.READ;
                ticks = 0;
                QuickShulkerCompat.open(menuSlot);
            }
            case READ -> {
                if (!(p.containerMenu instanceof ShulkerBoxMenu menu)) return;
                if (menuId == -1) menuId = menu.containerId;
                if (menu.containerId != menuId || cancel) { finish(client, "stopped"); return; }
                if (fullMenu != menuId) return;
                if (!unchanged() || !matchesMenu(menu, original)
                        || !ItemStack.matches(inventory.getItem(buffer), expectedBuffer)) {
                    finish(client, "changed");
                    return;
                }
                phase = Phase.COMMIT;
                ticks = 0;
            }
            case COMMIT -> {
                if (cancel || !(p.containerMenu instanceof ShulkerBoxMenu menu) || menu.containerId != menuId
                        || !unchanged() || !matchesMenu(menu, original) || !transfer(client, menu, original)) {
                    finish(client, cancel ? "stopped" : "changed");
                    return;
                }
                phase = Phase.CLOSE;
                ticks = 0;
            }
            case CLOSE -> {
                if (!(p.containerMenu instanceof ShulkerBoxMenu menu) || menu.containerId != menuId
                        || !matchesMenu(menu, after) || !ItemStack.matches(inventory.getItem(buffer), expectedBuffer)) {
                    finish(client, "stopped");
                    return;
                }
                if (ticks < 3) return;
                closeContainerAndSetScreen(client, new InventoryScreen(p), true);
                phase = Phase.WAIT_BOX;
                ticks = 0;
                menuId = -1;
            }
            case WAIT_BOX -> {
                if (p.containerMenu != p.inventoryMenu || !ItemStack.matches(inventory.getItem(buffer), expectedBuffer)) {
                    finish(client, "stopped");
                    return;
                }
                // The backing box ItemStack is not changed by our client. Await the real
                // updated stack (including every slot and component), not just the open menu.
                var updated = inventory.getItem(slot);
                if (!ItemStack.matches(updated, after)) {
                    if (!ItemStack.matches(updated, original)) finish(client, "changed");
                    return;
                }
                expected.put(slot, after);
                if (deposit) index++;
                deposit = !deposit;
                if (index >= choice.plan().moves().size()) { finish(client, "merged"); return; }
                if (cancel) { finish(client, "stopped"); return; }
                phase = Phase.OPEN;
                ticks = 0;
                delay = 2;
                if (!deposit && index % 4 == 0)
                    MaterialTools.message("merging", index, choice.plan().moves().size());
            }
        }
    }

    private boolean unchanged() {
        for (var pair : expected.entrySet()) {
            int i = pair.getKey();
            if (!ItemStack.matches(inventory.getItem(i), pair.getValue())
                    || !MergePlanner.eligibleBox(i, pair.getValue(), choice.options())) return false;
        }
        return true;
    }
    private boolean matchesMenu(ShulkerBoxMenu menu, ItemStack box) {
        var contents = ShulkerContentsHelper.getStacks(box);
        if (contents.size() != ShulkerContentsHelper.SHULKER_SIZE) return false;
        for (int i = 0; i < contents.size(); i++)
            if (!ItemStack.matches(contents.get(i), menu.getSlot(i).getItem())) return false;
        return menu.getCarried().isEmpty();
    }

    private boolean transfer(Minecraft client, ShulkerBoxMenu menu, ItemStack original) {
        int carry = findPlayerInventoryMenuSlot(menu, inventory, buffer);
        if (carry < 27 || !ItemStack.matches(menu.getSlot(carry).getItem(), expectedBuffer)
                || !ItemStack.matches(menu.getSlot(cell()).getItem(), stack(before()))) return false;
        int from = deposit ? carry : cell(), to = deposit ? cell() : carry;
        var origin = menu.getSlot(from);
        var dest = menu.getSlot(to);
        int amount = move().amount();
        if (amount <= 0 || amount > origin.getItem().getCount() || !origin.mayPickup(client.player)
                || !dest.mayPlace(choice.material())
                || dest.getItem().getCount() + amount > dest.getMaxStackSize(choice.material())) return false;
        var data = ShulkerContentsHelper.getStacks(original);
        data.set(cell(), stack(before() + (deposit ? amount : -amount)));
        after = original.copy();
        after.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(data));
        expectedBuffer = deposit ? ItemStack.EMPTY : stack(amount);
        moveExactAmount(client, menu, from, to, amount);
        return menu.getCarried().isEmpty();
    }

    private void finish(Minecraft client, String reason) {
        var player = client.player;
        if (player != null && player.containerMenu instanceof ShulkerBoxMenu menu && menu.containerId == menuId) {
            var screen = MaterialPlatform.screen();
            if (screen instanceof InventoryScreen || screen instanceof ShulkerBoxScreen) {
                if (menu.getCarried().isEmpty()) closeContainerAndSetScreen(client, new InventoryScreen(player), true);
                else if (screen instanceof InventoryScreen)
                    MaterialPlatform.show(new ShulkerBoxScreen(menu, inventory, Component.translatable("container.shulkerBox")));
            }
        }
        clear();
        if ("merged".equals(reason)) MaterialTools.message("merged", index, choice.plan().items());
        else MaterialTools.message("merge_end", index, choice.plan().moves().size(), buffer + 1);
    }
}
