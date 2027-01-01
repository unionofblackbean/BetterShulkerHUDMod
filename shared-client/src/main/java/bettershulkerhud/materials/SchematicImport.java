package bettershulkerhud.materials;

import bettershulkerhud.BetterBundleMod;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;
import java.util.List;

import static bettershulkerhud.materials.MaterialTools.t;
import static bettershulkerhud.materials.MaterialsScreen.*;

/** Optional, explicit, read-only snapshot. No placement, cache refresh or inventory API is invoked. */
final class SchematicImport implements MaterialsScreen.Page {
    private final Project target;
    private final MaterialsScreen.Page previous;

    SchematicImport(Project target, MaterialsScreen.Page previous) {
        this.target = target;
        this.previous = previous;
    }

    enum Mode { TOTAL, REMAINING, VISIBLE }
    private static final String PREFIX = "fi.dy.masa.litematica.";
    static boolean installed() { return FabricLoader.getInstance().isModLoaded("litematica"); }

    @Override public void build(MaterialsScreen screen) {
        screen.header(t("schematic"), () -> screen.go(previous));
        screen.label(0, 21, screen.w, t("schematic_hint"), GOLD);
        screen.label(0, 39, screen.w, t("schematic_snap"), MUTED);
        screen.button(0, 61, screen.w, t("schem_total"), () -> read(screen, Mode.TOTAL));
        screen.button(0, 83, screen.w, t("schem_remaining"), () -> read(screen, Mode.REMAINING));
        screen.button(0, 105, screen.w, t("schem_visible"), () -> read(screen, Mode.VISIBLE));
        screen.label(0, 127, screen.w, t("schem_scale"), MUTED);
    }

    private void read(MaterialsScreen screen, Mode mode) {
        try {
            Object source = Class.forName(PREFIX + "data.DataManager").getMethod("getMaterialList").invoke(null);
            if (source == null) {
                screen.warn(t("schem_none"));
                return;
            }
            boolean placement = Class.forName(PREFIX + "materials.MaterialListPlacement").isInstance(source);
            if (mode == Mode.REMAINING && !placement) {
                screen.warn(t("schem_placement"));
                return;
            }
            Project incoming = readList(source, mode, placement);
            if (incoming.lines.isEmpty()) {
                screen.warn(t("schem_empty"));
                return;
            }
            incoming.validate();
            screen.go(new ProjectPage.Preview(incoming, target));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            BetterBundleMod.LOGGER.warn("Litematica material snapshot could not be imported", unavailable);
            screen.warn(t("schem_error"));
        }
    }

    static Project readList(Object source, Mode mode, boolean placement) throws ReflectiveOperationException {
        var type = source.getClass();
        var name = type.getMethod("getName").invoke(source);
        int multiplier = (int) type.getMethod("getMultiplier").invoke(source);
        var entries = List.copyOf((List<?>) (mode == Mode.VISIBLE
                ? type.getMethod("getMaterialsFiltered", boolean.class).invoke(source, false)
                : type.getMethod("getMaterialsAll").invoke(source)));
        var result = new Project();
        result.name = name instanceof String s && !s.isBlank() ? Project.clean(s) : "Litematica";
        result.source = "Litematica · " + mode.name();
        result.imported = System.currentTimeMillis();
        // A remaining snapshot describes the active placement once. Do not scale it
        // with the list's total multiplier or subtract inventory availability twice.
        result.modules = mode == Mode.REMAINING ? 1 : multiplier;
        if (entries.isEmpty()) return result;
        Class<?> line = entries.getFirst().getClass();
        Method stack = line.getMethod("getStack");
        boolean remaining = mode == Mode.REMAINING || mode == Mode.VISIBLE && placement && multiplier == 1;
        Method count = line.getMethod(remaining ? "getCountMissing" : "getCountTotal");
        for (Object item : entries) {
            int n = (int) count.invoke(item);
            if (n == 0) continue;
            result.addOrSum((ItemStack) stack.invoke(item), n, true);
        }
        return result;
    }
}
