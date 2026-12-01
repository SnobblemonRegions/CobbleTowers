package com.cobbletowers.armor;

import com.cobbletowers.CobbleTowers;
import com.cobbletowers.TowerLog;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Loads armor sets from {@code data/<namespace>/cobbletowers/armor_sets/*.json} on every reload (P24). A malformed
 * file is skipped with a message naming it, never thrown, so the server can still start.
 */
public final class ArmorSetRegistry
        extends SimplePreparableReloadListener<Map<ResourceLocation, ArmorSetDefinition>>
        implements IdentifiableResourceReloadListener {

    public static final ResourceLocation ID = CobbleTowers.id("armor_sets");
    private static final String FOLDER = "cobbletowers/armor_sets";

    private static volatile Map<ResourceLocation, ArmorSetDefinition> SETS = Map.of();

    /** The sets of the last completed reload, in a stable (id) order. */
    public static List<ArmorSetDefinition> sets() {
        return List.copyOf(SETS.values());
    }

    public static Optional<ArmorSetDefinition> get(ResourceLocation id) {
        return Optional.ofNullable(SETS.get(id));
    }

    @Override
    public ResourceLocation getFabricId() {
        return ID;
    }

    @Override
    protected Map<ResourceLocation, ArmorSetDefinition> prepare(ResourceManager manager, ProfilerFiller profiler) {
        return com.cobbletowers.definition.JsonFolderLoader.load(manager, FOLDER, "armor set", ArmorSetDefinition::fromJson);
    }

    @Override
    protected void apply(Map<ResourceLocation, ArmorSetDefinition> prepared, ResourceManager manager, ProfilerFiller profiler) {
        SETS = new LinkedHashMap<>(prepared);
        TowerLog.info("Loaded {} armor set(s).", prepared.size());
        // Players already wearing something keep their cached bonuses until the next periodic check, which is within
        // half a second; nothing needs to be pushed from here.
    }
}
