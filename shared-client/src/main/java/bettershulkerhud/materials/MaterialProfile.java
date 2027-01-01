package bettershulkerhud.materials;

import bettershulkerhud.BetterBundleMod;
import bettershulkerhud.core.MaterialMath;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/** Local only: never send names, plans or world identifiers over the network. */
final class MaterialProfile {
    static final int MAX_PINS = 36;
    static final int MAX_BYTES = 2 * 1024 * 1024;
    static final Gson JSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    static String id(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    static ItemStack fromId(String id) {
        Identifier key = id == null ? null : Identifier.tryParse(id);
        return key == null ? ItemStack.EMPTY : BuiltInRegistries.ITEM.getOptional(key)
                .map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    static class Entry {
        String id;
        boolean exact;
        JsonElement prototype;
        private transient ItemStack item;

        Entry() {}
        Entry(ItemStack stack, boolean exact) {
            if (stack.isEmpty()) throw new IllegalArgumentException();
            this.id = id(stack);
            this.exact = exact;
            this.item = exact ? stack.copyWithCount(1) : fromId(id);
            if (exact && !ItemStack.isSameItemSameComponents(item, fromId(id))) {
                var ops = Minecraft.getInstance().level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
                prototype = ItemStack.CODEC.encodeStart(ops, item).result().orElseThrow(IllegalArgumentException::new);
                if (prototype.toString().length() > 8192) throw new IllegalArgumentException();
            }
        }
        ItemStack stack() {
            if (item == null) {
                item = fromId(id);
                if (prototype != null) {
                    try {
                        var ops = Minecraft.getInstance().level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
                        item = ItemStack.CODEC.parse(ops, prototype).result().orElse(ItemStack.EMPTY);
                        if (!item.isEmpty() && !id(item).equals(id)) item = ItemStack.EMPTY;
                    } catch (RuntimeException error) {
                        item = ItemStack.EMPTY;
                    }
                }
            }
            return item;
        }
        boolean matches(ItemStack other) {
            return !other.isEmpty() && (exact ? ItemStack.isSameItemSameComponents(stack(), other)
                    : id.equals(id(other)));
        }
        String name() { return stack().isEmpty() ? id : stack().getHoverName().getString(); }
    }

    static final class Pin extends Entry {
        int threshold = -1;
        MaterialMath.Scope scope = MaterialMath.Scope.AVAILABLE;
        transient MaterialMath.Alert alert = new MaterialMath.Alert();
        Pin() {}
        Pin(ItemStack stack) { super(stack, true); }
    }

    enum Format { COUNT, STACKS, SPLIT }
    int schema = 1;
    boolean enabled = true;
    boolean sound;
    boolean gesture = true;
    boolean horizontal;
    int scale = 100;
    int opacity = 60;
    int rows = 6;
    int left = 10;
    int top = 320;
    Format format = Format.COUNT;
    List<Pin> pins = new ArrayList<>();
    List<Project> projects = new ArrayList<>();
    MaterialSources.Settings sources = new MaterialSources.Settings();
    private transient Path path;
    private transient boolean locked;

    private static Path path(Minecraft client) {
        if (client.player == null) return null;
        var server = client.getSingleplayerServer();
        var remote = client.getCurrentServer();
        String key;
        if (server != null) key = "world:" + server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        else if (remote != null) key = "server:" + remote.ip;
        else return null;
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest((client.player.getUUID() + "|" + key).getBytes(StandardCharsets.UTF_8));
            return FabricLoader.getInstance().getConfigDir().resolve("better-shulker-hud-materials")
                    .resolve(HexFormat.of().formatHex(hash, 0, 16) + ".json");
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    static MaterialProfile load(Minecraft client) {
        Path file = path(client);
        MaterialProfile profile = new MaterialProfile();
        if (file != null && Files.exists(file)) {
            try {
                if (Files.size(file) > MAX_BYTES) throw new IOException("File too large");
                profile = JSON.fromJson(Files.readString(file), MaterialProfile.class);
                if (profile.schema != 1 || profile.pins == null || profile.pins.size() > MAX_PINS
                        || profile.format == null) throw new IOException("Profile schema");
                if (profile.projects == null || profile.projects.size() > Project.MAX_PROJECTS)
                    throw new IOException("Invalid projects");
                if (profile.sources == null || profile.sources.general == null || profile.sources.overrides == null
                        || profile.sources.overrides.containsValue(null))
                    throw new IOException("Invalid selection rules");
                for (var project : profile.projects) project.validate();
                for (Pin pin : profile.pins) {
                    if (pin == null || pin.id == null || pin.scope == null)
                        throw new IOException("Invalid monitor");
                }
                profile.rows = Math.clamp(profile.rows, 1, 12);
                profile.scale = Math.clamp(profile.scale, 50, 200);
                profile.opacity = Math.clamp(profile.opacity, 0, 100);
                profile.left = Math.clamp(profile.left, 0, 1000);
                profile.top = Math.clamp(profile.top, 0, 1000);
            } catch (IOException | RuntimeException | StackOverflowError error) {
                BetterBundleMod.LOGGER.warn("Cannot read materials file; original will not be overwritten", error);
                profile = new MaterialProfile();
                profile.locked = true;
            }
        }
        profile.path = file;
        return profile;
    }

    boolean temporary() { return locked || path == null; }
    boolean save() {
        if (temporary()) return false;
        Path temp = null;
        try {
            byte[] data = JSON.toJson(this).getBytes(StandardCharsets.UTF_8);
            if (data.length > MAX_BYTES) throw new IOException("Profile size limit");
            Files.createDirectories(path.getParent());
            temp = Files.createTempFile(path.getParent(), ".hud-", ".tmp");
            Files.write(temp, data);
            try {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException | RuntimeException e) {
            BetterBundleMod.LOGGER.warn("Cannot save materials profile", e);
            return false;
        } finally {
            if (temp != null) try { Files.deleteIfExists(temp); } catch (IOException ignored) {}
        }
    }
}
