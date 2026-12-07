package com.cobbletowers.definition;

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
 * Loads rental sets (P33) from {@code data/<namespace>/cobbletowers/rental_sets/*.json}; malformed files are skipped
 * by name.
 */
public final class RentalSetRegistry
        extends SimplePreparableReloadListener<Map<ResourceLocation, RentalSetDefinition>>
        implements IdentifiableResourceReloadListener {

    public static final ResourceLocation ID = CobbleTowers.id("rental_sets");
    private static final String FOLDER = "cobbletowers/rental_sets";

    private static volatile Map<ResourceLocation, RentalSetDefinition> LOADED = Map.of();

    /** Every set, in a stable (id) order, which is what makes a seeded draw the same everywhere. */
    public static List<RentalSetDefinition> all() {
        return List.copyOf(LOADED.values());
    }

    public static Optional<RentalSetDefinition> get(ResourceLocation id) {
        return Optional.ofNullable(LOADED.get(id));
    }

    @Override
    public ResourceLocation getFabricId() {
        return ID;
    }

    @Override
    protected Map<ResourceLocation, RentalSetDefinition> prepare(ResourceManager manager, ProfilerFiller profiler) {
        return JsonFolderLoader.load(manager, FOLDER, "rental set", RentalSetDefinition::fromJson);
    }

    @Override
    protected void apply(Map<ResourceLocation, RentalSetDefinition> prepared, ResourceManager manager, ProfilerFiller profiler) {
        LOADED = new LinkedHashMap<>(prepared);
        TowerLog.info("Loaded {} rental set(s).", prepared.size());
    }
}
