package com.cobbletowers.definition;

import com.cobbletowers.TowerLog;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Reads every {@code .json} under a data folder into a map by id (the file's path under the folder, without the
 * extension), sorted by id. A file that does not parse is logged and skipped, and the skipped ids are listed once at
 * the end; the rest still load.
 */
public final class JsonFolderLoader {

    /** Turns one file into its definition; anything it throws rejects that file. */
    @FunctionalInterface
    public interface Parser<T> {
        T parse(ResourceLocation id, JsonObject json) throws Exception;
    }

    private JsonFolderLoader() {}

    /** {@code what} names one file in the logs, such as {@code armor set}. */
    public static <T> Map<ResourceLocation, T> load(ResourceManager manager, String folder, String what, Parser<T> parser) {
        Map<ResourceLocation, T> loaded = new TreeMap<>();
        List<ResourceLocation> rejected = new ArrayList<>();
        manager.listResources(folder, path -> path.getPath().endsWith(".json")).forEach((path, resource) -> {
            String relative = path.getPath().substring(folder.length() + 1, path.getPath().length() - ".json".length());
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(path.getNamespace(), relative);
            try (Reader reader = resource.openAsReader()) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                loaded.put(id, parser.parse(id, json));
            } catch (Exception ex) {
                rejected.add(id);
                TowerLog.error("Skipping malformed " + what + " {}: {}", id, ex.toString());
            }
        });
        if (!rejected.isEmpty()) TowerLog.error("{} " + what + " file(s) were skipped as malformed: {}", rejected.size(), rejected);
        return loaded;
    }
}
