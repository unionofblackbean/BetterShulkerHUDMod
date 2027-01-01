package bettershulkerhud.materials;

import bettershulkerhud.compat.QuickShulkerExtractionController;
import bettershulkerhud.compat.StorageClientNetwork;
import bettershulkerhud.core.MaterialMath.Stock;
import bettershulkerhud.gui.BundlePanelRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/** One read-only index for the tracker and projects. Do not recursively unpack nested storage. */
final class StockIndex {
    private final Map<Key, int[]> exact = new HashMap<>();
    private final Map<String, int[]> byItem = new HashMap<>();
    private final boolean enderKnown;
    private final long version;
    private final long enderRevision;
    private final long locks;

    private record Key(ItemStack item) {
        @Override public boolean equals(Object obj) {
            return obj instanceof Key k && ItemStack.isSameItemSameComponents(item, k.item);
        }
        @Override public int hashCode() { return ItemStack.hashItemAndComponents(item); }
    }

    private static StockIndex cache;

    static void clear() { cache = null; }

    static StockIndex snapshot() {
        var entries = BundlePanelRenderer.getAllShulkers();
        long epoch = BundlePanelRenderer.materialEpoch();
        long revision = StorageClientNetwork.getEnderRevision();
        boolean known = StorageClientNetwork.isEnderLoaded() && StorageClientNetwork.isEnderChestAvailable();
        long locked = 0;
        for (var entry : entries) {
            if (QuickShulkerExtractionController.isProtectedBox(entry.shulkerStack())) locked |= 1L << entry.inventorySlot();
        }
        if (cache == null || cache.version != epoch || revision != cache.enderRevision
                || known != cache.enderKnown || cache.locks != locked)
            cache = new StockIndex(epoch, revision, known, locked);
        return cache;
    }

    private StockIndex(long version, long enderRevision, boolean known, long locks) {
        this.version = version;
        this.enderRevision = enderRevision;
        this.enderKnown = known;
        this.locks = locks;
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        for (int i = 0; i < 36; i++) add(player.getInventory().getItem(i), 0);
        for (var box : BundlePanelRenderer.getAllShulkers()) {
            int channel = QuickShulkerExtractionController.isProtectedBox(box.shulkerStack()) ? 2 : 1;
            for (var item : box.contents()) add(item, channel);
        }
        for (var bundle : BundlePanelRenderer.materialBundles()) add(bundle.stack(), 3);
        if (known) for (var item : StorageClientNetwork.getEnderContents()) add(item, 4);
    }

    private void add(ItemStack item, int channel) {
        if (item.isEmpty()) return;
        exact.computeIfAbsent(new Key(item.copyWithCount(1)), k -> new int[5])[channel] += item.getCount();
        byItem.computeIfAbsent(MaterialProfile.id(item), k -> new int[5])[channel] += item.getCount();
    }

    Stock stock(MaterialProfile.Entry entry) {
        int[] n = entry.exact ? exact.get(new Key(entry.stack())) : byItem.get(entry.id);
        return n == null ? new Stock(0, 0, 0, 0, 0, enderKnown)
                : new Stock(n[0], n[1], n[2], n[3], n[4], enderKnown);
    }
}
