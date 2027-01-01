package bettershulkerhud.materials;

import bettershulkerhud.compat.ProjectBatch;
import bettershulkerhud.config.Configs;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.ItemContainerContents;
import java.util.List;

public final class MaterialRegression {
    static int checks;
    static void check(boolean ok) { checks++; if (!ok) throw new AssertionError("regression "+checks); }

    static ItemStack box(ItemStack... items) {
        var box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(items)));
        return box;
    }
    public static final class TestEntry {
        public ItemStack getStack() { return new ItemStack(Items.STONE); }
        public int getCountTotal() { return 64; }
        public int getCountMissing() { return 27; }
        public int getCountAvailable() { throw new AssertionError("inventory already counted"); }
    }
    public static final class TestList {
        int multiplier = 1;
        public String getName() { return "abc"; }
        public List<TestEntry> getMaterialsAll() { return List.of(new TestEntry(), new TestEntry()); }
        public List<TestEntry> getMaterialsFiltered(boolean mutate) {
            check(!mutate);
            return List.of(new TestEntry());
        }
        public int getMultiplier() { return multiplier; }
    }
    public static void verify() {
        checks = 0;
        var rules = Configs.General.ORGANIZE_BLACKLIST;
        var initial = List.copyOf(rules.getStrings());
        try {
            rules.setStrings(List.of());
            verifyFixtures();
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        } finally {
            rules.setStrings(initial);
        }
    }

    private static void verifyFixtures() throws ReflectiveOperationException {
        var snapshot = new TestList();
        var remaining = SchematicImport.readList(snapshot,SchematicImport.Mode.REMAINING,true);
        check(remaining.modules == 1 && remaining.lines.getFirst().units == 54 && remaining.lines.size() == 1);
        check(SchematicImport.readList(snapshot,SchematicImport.Mode.VISIBLE,true).lines.getFirst().units == 27);
        snapshot.multiplier = 2;
        var shown = SchematicImport.readList(snapshot,SchematicImport.Mode.VISIBLE,true);
        check(shown.modules == 2 && shown.lines.getFirst().units == 64);
        var full = SchematicImport.readList(snapshot,SchematicImport.Mode.TOTAL,true);
        check(full.lines.getFirst().units == 128 && full.modules == 2);
        var restored = Project.parse(full.exportJson());
        check(restored.modules == 2 && restored.lines.getFirst().units == 128);
        var pasted = Project.parse("minecraft:stone 1b+2s+4\nstone 1\nender_pearl 2s\n# comment\n");
        check(pasted.lines.size() == 2 && pasted.lines.getFirst().units == 1861 && pasted.lines.getLast().units==32);
        for (String input : List.of("stone,0","stone -1","not_an_item 5","air 1","stone 9\ninvalid", "stone 3.5", "{}", "[]")) {
            try { Project.parse(input); throw new AssertionError("accepted "+input); }
            catch(RuntimeException e){ checks++; }
        }
        var config = new MaterialProfile();
        config.pins.add(new MaterialProfile.Pin(new ItemStack(Items.STONE)));
        config.projects.add(pasted);
        var roundtrip = MaterialProfile.JSON.fromJson(MaterialProfile.JSON.toJson(config),MaterialProfile.class);
        check(roundtrip.pins.getFirst().stack().is(Items.STONE));
        check(roundtrip.pins.getFirst().alert != null && roundtrip.projects.size()==1);
        check(roundtrip.projects.getFirst().lines.getLast().stack().is(Items.ENDER_PEARL));
        var inv=new Inventory(null,new EntityEquipment());
        var stack = new ItemStack(Items.STONE,32);
        inv.setItem(0, new ItemStack(Items.DIRT,8));
        inv.setItem(9,box(stack,stack.copy(),new ItemStack(Items.DIRT,32)));
        inv.setItem(10,new ItemStack(Items.STONE,40));
        var request = List.of(new ProjectBatch.Need(stack, 100),new ProjectBatch.Need(new ItemStack(Items.DIRT),24));
        var plan = new ProjectBatch(request,inv);
        check(plan.total()==76 && !plan.partial());
        check(plan.steps()==4 && plan.lines().getFirst().need()==60);
        check(plan.lines().getLast().take()==16);
        check(inv.getItem(10).getCount()==40 && inv.getItem(11).isEmpty());
        check(bettershulkerhud.util.ShulkerContentsHelper.getStacks(inv.getItem(9)).getFirst().getCount()==32);
        for(int slot=11;slot<36;slot++) inv.setItem(slot,new ItemStack(Items.BREAD,64));
        var limited = new ProjectBatch(request,inv);
        check(limited.partial() && limited.total()==24);
        check(limited.lines().getLast().take()==0);
        System.out.println("MATERIAL REGRESSION "+checks+" passed");
    }
}
