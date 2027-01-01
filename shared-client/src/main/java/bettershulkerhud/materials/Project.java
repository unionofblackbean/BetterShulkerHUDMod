package bettershulkerhud.materials;

import bettershulkerhud.core.MaterialMath;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import static bettershulkerhud.materials.MaterialTools.*;

final class Project {
    static final int MAX_PROJECTS = 24;
    static final int MAX_LINES = 512;
    static final int MAX_TRANSFER = 131072;
    String name = "";
    String source = "";
    long imported;
    int modules = 1;
    int margin;
    List<Line> lines = new ArrayList<>();

    static final class Line extends MaterialProfile.Entry {
        int units;
        Line() {}
        Line(ItemStack stack, int units, boolean exact) {
            super(stack, exact);
            this.units = units;
        }
    }

    void validate() {
        name = clean(name);
        source = source == null ? "" : source.strip();
        if (name.isBlank() || modules < 1 || modules > MaterialMath.MAX_MODULES
                || margin < 0 || margin > 100 || lines == null || lines.size() > MAX_LINES)
            throw new IllegalArgumentException();
        for (var line : lines) {
            if (line.id == null || line.units < 1 || line.units > MaterialMath.MAX_QUANTITY)
                throw new IllegalArgumentException();
        }
    }

    static String clean(String name) {
        String value = name.strip().replaceAll("[\\p{Cntrl}§]", "");
        return value.codePoints().limit(48).collect(StringBuilder::new,
                StringBuilder::appendCodePoint, StringBuilder::append).toString();
    }

    void addOrSum(ItemStack stack, int amount, boolean exact) {
        if (stack.isEmpty() || amount < 1 || amount > MaterialMath.MAX_QUANTITY)
            throw new IllegalArgumentException();
        for (Line line : lines) {
            if (!line.id.equals(MaterialProfile.id(stack))) continue;
            if (line.exact != exact) throw new IllegalArgumentException();
            if (line.matches(stack)) {
                if (line.units > MaterialMath.MAX_QUANTITY - amount) throw new IllegalArgumentException();
                line.units += amount;
                return;
            }
        }
        if (lines.size() >= MAX_LINES) throw new IllegalArgumentException();
        lines.add(new Line(stack, amount, exact));
    }

    record Row(Line line, int loose, int boxes, int protectedCount, long goal) {
        long missing() { return Math.max(0L, goal - loose - boxes); }
        int complete(int margin) { return MaterialMath.completeModules(loose + boxes, line.units, margin); }
    }

    Row row(Line line, StockIndex snapshot, int moduleCount) {
        var n = snapshot.stock(line);
        return new Row(line, n.loose(), n.boxes(), n.protectedBoxes(),
                MaterialMath.required(line.units, moduleCount, margin));
    }

    List<Row> rows(StockIndex snapshot, boolean missingOnly, boolean sorted) {
        var result = new ArrayList<Row>();
        for (var line : lines) {
            Row r = row(line, snapshot, modules);
            if (!missingOnly || r.missing() > 0) result.add(r);
        }
        if (sorted) result.sort(Comparator.comparingLong(Row::missing).reversed());
        return result;
    }

    int capacity(StockIndex snapshot) {
        int result = Integer.MAX_VALUE;
        for (var line : lines) result = Math.min(result, row(line, snapshot, modules).complete(margin));
        return lines.isEmpty() ? 0 : result;
    }

    // Clipboard interchange contains only explicit project fields. Never serialize a profile,
    // arbitrary stack components, edited book contents, world path or server address here.
    String exportJson() {
        JsonObject data = new JsonObject();
        data.addProperty("format", "bsh-project-1");
        data.addProperty("name", name);
        data.addProperty("modules", modules);
        data.addProperty("margin", margin);
        JsonArray entries = new JsonArray();
        for (var line : lines) {
            if (line.stack().isEmpty() || line.prototype != null) throw new IllegalArgumentException();
            JsonObject obj = new JsonObject();
            obj.addProperty("id", line.id);
            obj.addProperty("units", line.units);
            obj.addProperty("exact", line.exact);
            entries.add(obj);
        }
        data.add("items", entries);
        String text = MaterialProfile.JSON.toJson(data);
        if (text.length() > MAX_TRANSFER) throw new IllegalArgumentException();
        return text;
    }

    String copyShortage(StockIndex snapshot) {
        StringBuilder out = new StringBuilder();
        for (var row : rows(snapshot, true, true)) {
            if (row.line.prototype != null || row.missing() > MaterialMath.MAX_QUANTITY)
                throw new IllegalArgumentException();
            out.append(row.line.id).append(' ').append(row.missing()).append('\n');
        }
        return out.toString();
    }

    private static int integer(JsonObject data, String key) {
        return data.getAsJsonPrimitive(key).getAsBigDecimal().intValueExact();
    }

    static Project parse(String text) {
        if (text.length() > MAX_TRANSFER || text.isBlank()) throw new IllegalArgumentException();
        Project result = new Project();
        if (text.stripLeading().startsWith("{")) {
            JsonObject data = JsonParser.parseString(text).getAsJsonObject();
            if (!"bsh-project-1".equals(data.get("format").getAsString())) throw new IllegalArgumentException();
            result.name = data.get("name").getAsString();
            result.modules = integer(data, "modules");
            result.margin = integer(data, "margin");
            JsonArray items = data.getAsJsonArray("items");
            if (items.size() > MAX_LINES) throw new IllegalArgumentException();
            for (var element : items) {
                var line = element.getAsJsonObject();
                if (!line.getAsJsonPrimitive("exact").isBoolean()) throw new IllegalArgumentException();
                result.addOrSum(MaterialProfile.fromId(line.get("id").getAsString()),
                        integer(line, "units"), line.get("exact").getAsBoolean());
            }
        } else {
            result.name = t("imported");
            int count = 0;
            for (String input : text.split("\\R")) {
                String line = input.strip();
                if (line.isEmpty() || line.startsWith("#")) continue;
                if (++count > MAX_LINES) throw new IllegalArgumentException();
                String[] pair = line.split("[,\\s=]+", 2);
                ItemStack stack = MaterialProfile.fromId(pair[0].toLowerCase(Locale.ROOT));
                result.addOrSum(stack, MaterialMath.quantity(pair[1], stack.getMaxStackSize()), true);
            }
        }
        if (result.lines.isEmpty()) throw new IllegalArgumentException();
        result.validate();
        return result;
    }
}
