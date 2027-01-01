package bettershulkerhud.compat;

import bettershulkerhud.core.SourcePolicy.Role;
import bettershulkerhud.materials.MaterialTools;
import bettershulkerhud.util.ShulkerContentsHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.core.component.DataComponents;

import java.util.ArrayList;
import java.util.List;

/** Dry run over one simulated inventory, not one fresh copy per requested material. */
public final class ProjectBatch {
    public record Need(ItemStack item, long target) {}
    public record Line(ItemStack item, long need, int take, boolean safe) {}
    private final InventoryBatch plan;
    private final Inventory inventory;
    private final ItemStack[] initial = new ItemStack[36];
    private final List<Line> lines = new ArrayList<>();
    private boolean used;
    private boolean partial;

    public ProjectBatch(List<Need> needs, Inventory inv) {
        inventory = inv;
        plan = new InventoryBatch(inv);
        plan.project = true;
        for (int i = 0; i < initial.length; i++) initial[i] = inv.getItem(i).copy();
        var rules = InventoryItemRules.organize();
        for (var need : needs) {
            var item = need.item();
            long remaining = need.target();
            if (item.isEmpty() || remaining <= 0) continue;
            for (var current : initial)
                if (ItemStack.isSameItemSameComponents(item, current)) remaining -= current.getCount();
            if (remaining <= 0) continue;
            int before = plan.total;
            boolean allowed = !ShulkerContentsHelper.isShulker(item) && rules.allows(item);
            if (allowed) plan.plan(item, (int) Math.min(Integer.MAX_VALUE, remaining), -1, true, Role.PROJECT);
            int planned = plan.total - before;
            lines.add(new Line(item.copyWithCount(1), remaining, planned, allowed));
            if (remaining != planned) partial = true;
        }
    }

    public List<Line> lines() { return List.copyOf(lines); }
    public int total() { return plan.total; }
    public int steps() { return plan.moves.size(); }
    public boolean partial() { return partial; }

    public String blocked() {
        var player = Minecraft.getInstance().player;
        if (used || player == null || inventory != player.getInventory() || !MaterialTools.safeInventory()
                || player.isCreative() || player.isSpectator() || player.isFallFlying()) return "busy";
        if (plan.total == 0) return "nothing";
        if (!QuickShulkerExtractionController.projectBackend()) return "backend";
        for (int i = 0; i < initial.length; i++)
            if (!ItemStack.matches(initial[i], inventory.getItem(i))) return "changed";
        return "";
    }

    public void execute() {
        String reason = blocked();
        if (!reason.isEmpty()) {
            MaterialTools.message(reason);
            return;
        }
        used = true;
        QuickShulkerExtractionController.startProject(plan);
    }

    static ItemStack after(InventoryBatch.Move move, ItemStack box) {
        var contents = ShulkerContentsHelper.getStacks(box);
        if (contents.size() != 27 || !ItemStack.matches(contents.get(move.cell()), move.item())) return ItemStack.EMPTY;
        contents.set(move.cell(), move.item().getCount() == move.amount() ? ItemStack.EMPTY
                : move.item().copyWithCount(move.item().getCount() - move.amount()));
        var result = box.copy();
        result.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
        return result;
    }
}
